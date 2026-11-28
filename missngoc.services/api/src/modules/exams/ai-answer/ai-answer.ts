/**
 * Đáp án do AI (Gemini, ChatGPT) soạn theo file Excel mẫu: ba bảng THÔNG TIN, CẤU TRÚC, ĐÁP ÁN.
 * File này chỉ chứa hàm thuần: đọc bảng từ chữ dán vào, kiểm tra, rồi dựng cấu trúc đề và đáp án để lưu.
 * Cột và quy ước lấy theo prompt mẫu (promptAIGenrerateTopic.docx) và file Mau dap an AI.xlsx.
 */
import { MAX_TEXT_ANSWER, splitTextAnswers, type QuestionKind } from '@missngoc/core';
import { foldVietnamese } from '../../../common/text';

export type Matrix = string[][];

/** Ba bảng thô: dòng đầu mỗi bảng là tiêu đề cột */
export interface AiTables {
  info?: Matrix;
  structure?: Matrix;
  answers?: Matrix;
}

/** Một phần của đề, theo thứ tự trên đề. `from`/`to` là số câu IN TRÊN GIẤY (mỗi phần có thể đánh số lại từ 1). */
export interface ExamPart {
  name: string;
  kind: QuestionKind;
  from: number;
  to: number;
  /** Điểm cả phần */
  points: number;
  /** Chỉ ghi khi đề bắt học sinh ghi đáp án ở chỗ khác câu hỏi (bảng ô, khung cuối trang) */
  readAt: string;
  /** Chấp nhận tiếng Việt viết không dấu */
  ignoreAccents: boolean;
  /** Học sinh vừa khoanh vừa chép vào bảng ô: lấy bảng ô làm chuẩn */
  boxWins: boolean;
  /** Số câu hệ thống đánh liên tục toàn bài: câu đầu và câu cuối của phần */
  firstQ: number;
  lastQ: number;
}

export interface AiInfo {
  title: string | null;
  maxScore: number;
  pages: number;
  sheetType: 'Viết tay' | 'Khoanh trên đề';
  options: string;
}

export interface AiKey {
  versionCode: string;
  items: { q: number; kind: QuestionKind; correct: string[]; points: number }[];
}

export interface AiAnswerResult {
  info: AiInfo;
  parts: ExamPart[];
  questionCount: number;
  keys: AiKey[];
  layoutHint: string;
  errors: string[];
  warnings: string[];
}

const SEP = /^[\s|:\-–—+]+$/;

/** Khoá so sánh: bỏ dấu, chữ thường, chỉ giữ chữ và số */
const key = (s: string) => foldVietnamese(s).replace(/[^a-z0-9]+/g, ' ').trim();

type TableKind = 'info' | 'structure' | 'answers';

function tableKind(header: string[]): TableKind | null {
  const h = header.map(key);
  if (h.includes('muc') && h.includes('gia tri')) return 'info';
  if (h.includes('phan') && h.includes('loai') && h.includes('cau tu')) return 'structure';
  if (h.includes('phan') && h.includes('cau') && h.includes('dap an dung')) return 'answers';
  return null;
}

function splitLine(rawLine: string): string[] | null {
  // AI hay lặp nhãn ngay đầu dòng tiêu đề: "Bảng THÔNG TIN: | Mục | Giá trị |" → bỏ phần nhãn trước dấu hai chấm
  const line = rawLine.replace(/^\s*(?:bảng|bang|table)[^|:]*:\s*(?=\|)/i, '');
  if (line.includes('\t')) return line.split('\t').map((c) => c.trim());
  if (line.includes('|')) {
    const t = line.trim().replace(/^\|/, '').replace(/\|$/, '');
    return t.split('|').map((c) => c.trim());
  }
  return null;
}

/**
 * Đọc các bảng từ chữ AI trả lời hoặc chữ copy từ Excel / Google Sheets.
 * Nhận bảng markdown (| a | b |) và bảng ngăn bằng Tab. Dòng có nhiều ô hơn tiêu đề thì ô thừa gộp vào ô cuối
 * (đáp án viết khác ngăn bằng dấu | nằm ở cột cuối).
 */
export function parseTablesFromText(text: string): AiTables {
  const out: AiTables = {};
  const lines = text.replace(/\r/g, '').split('\n');
  let cur: { kind: TableKind; rows: Matrix } | null = null;
  const flush = () => {
    if (cur && !out[cur.kind]) out[cur.kind] = cur.rows;
    cur = null;
  };
  for (const raw of lines) {
    const cells = splitLine(raw);
    if (!cells) {
      // Dòng không phải dòng bảng: kết thúc bảng đang đọc (nhãn như "Bảng THÔNG TIN:" cũng rơi vào đây)
      flush();
      continue;
    }
    if (cells.every((c) => c === '' || SEP.test(c))) continue; // dòng kẻ |---|---|
    const kind = tableKind(cells);
    if (kind) {
      flush();
      cur = { kind, rows: [cells] };
      continue;
    }
    if (!cur) continue;
    const width = cur.rows[0].length;
    const row = cells.length > width ? [...cells.slice(0, width - 1), cells.slice(width - 1).filter((c) => c !== '').join('|')] : cells;
    while (row.length < width) row.push('');
    cur.rows.push(row);
  }
  flush();
  return out;
}

function columnIndex(header: string[], ...names: string[]): number {
  const h = header.map(key);
  for (const n of names) {
    const at = h.indexOf(key(n));
    if (at >= 0) return at;
  }
  return -1;
}

const num = (s: string): number | null => {
  const t = s.replace(',', '.').replace(/[^\d.\-]/g, '');
  if (t === '' || t === '-' || t === '.') return null;
  const n = Number(t);
  return Number.isFinite(n) ? n : null;
};

/** "Có", "x", "yes" → true */
const yes = (s: string) => ['co', 'x', 'yes', 'true', '1', 'y'].includes(key(s));

/** Bỏ dấu tiếng Việt nhưng giữ nguyên chữ hoa/thường và dấu câu */
function stripAccents(s: string): string {
  return s.normalize('NFD').replace(/[̀-ͯ]/g, '').replace(/đ/g, 'd').replace(/Đ/g, 'D');
}

/** Điểm từng câu của một phần: chia đều theo mili điểm, phần dư dồn cho các câu đầu để tổng đúng bằng điểm phần */
function splitPoints(total: number, count: number): number[] {
  const milli = Math.round(total * 1000);
  const base = Math.floor(milli / count);
  const extra = milli - base * count;
  return Array.from({ length: count }, (_, i) => (base + (i < extra ? 1 : 0)) / 1000);
}

export function buildAiAnswer(tables: AiTables): AiAnswerResult {
  const errors: string[] = [];
  const warnings: string[] = [];

  // ───── THÔNG TIN
  const info: AiInfo = { title: null, maxScore: 10, pages: 1, sheetType: 'Viết tay', options: 'ABCD' };
  if (!tables.info) {
    warnings.push('Không thấy bảng THÔNG TIN, dùng mặc định: điểm tối đa 10, 1 trang, viết tay, ABCD');
  } else {
    const [h, ...rows] = tables.info;
    const ki = columnIndex(h, 'Mục');
    const vi = columnIndex(h, 'Giá trị');
    for (const r of rows) {
      const k = key(r[ki] ?? '');
      const v = (r[vi] ?? '').trim();
      if (!v) continue;
      if (k === 'ten bai') info.title = v;
      else if (k === 'diem toi da') {
        const n = num(v);
        if (n === null || n <= 0 || n > 1000) errors.push(`Điểm tối đa "${v}" không hợp lệ`);
        else info.maxScore = n;
      } else if (k === 'so trang anh moi hoc sinh') {
        const n = num(v);
        if (n === null || !Number.isInteger(n) || n < 1 || n > 10) errors.push(`Số trang ảnh mỗi học sinh "${v}" không hợp lệ (1–10)`);
        else info.pages = n;
      } else if (k === 'kieu phieu') {
        if (key(v) === 'viet tay') info.sheetType = 'Viết tay';
        else if (key(v) === 'khoanh tren de') info.sheetType = 'Khoanh trên đề';
        else errors.push(`Kiểu phiếu "${v}" không hợp lệ. Chọn "Viết tay" hoặc "Khoanh trên đề"`);
      } else if (k === 'chu cai lua chon') {
        const letters = [...new Set(v.toUpperCase().replace(/[^A-E]/g, '').split(''))].sort().join('');
        if (letters.length < 2) errors.push(`Chữ cái lựa chọn "${v}" không hợp lệ. Ví dụ ABCD`);
        else info.options = letters;
      }
    }
  }

  // ───── CẤU TRÚC
  const parts: ExamPart[] = [];
  if (!tables.structure) {
    errors.push('Thiếu bảng CẤU TRÚC (các cột: Phần, Loại, Câu từ, Câu đến, Điểm phần, …)');
  } else {
    const [h, ...rows] = tables.structure;
    const c = {
      name: columnIndex(h, 'Phần'),
      kind: columnIndex(h, 'Loại'),
      from: columnIndex(h, 'Câu từ'),
      to: columnIndex(h, 'Câu đến'),
      points: columnIndex(h, 'Điểm phần'),
      readAt: columnIndex(h, 'Đọc đáp án ở đâu'),
      accents: columnIndex(h, 'Không phân biệt dấu'),
      box: columnIndex(h, 'Hai chỗ ghi đáp án'),
    };
    let next = 1;
    rows.forEach((r, i) => {
      const line = `Cấu trúc dòng ${i + 1}`;
      const name = (r[c.name] ?? '').trim();
      if (!name && r.every((x) => !x.trim())) return;
      const kindKey = key(r[c.kind] ?? '');
      const kind: QuestionKind | null = kindKey === 'trac nghiem' ? 'choice' : kindKey === 'dien tu' ? 'text' : null;
      const from = num(r[c.from] ?? '');
      const to = num(r[c.to] ?? '');
      const pts = num(r[c.points] ?? '');
      const bad: string[] = [];
      if (!name) bad.push('thiếu tên phần');
      if (!kind) bad.push(`Loại "${r[c.kind] ?? ''}" phải là "Trắc nghiệm" hoặc "Điền từ"`);
      if (from === null || to === null || !Number.isInteger(from) || !Number.isInteger(to) || from < 1 || to < from) bad.push('Câu từ / Câu đến không hợp lệ');
      if (pts === null || pts < 0) bad.push('Điểm phần không hợp lệ');
      if (bad.length || !kind || from === null || to === null || pts === null) {
        errors.push(`${line}: ${bad.join('; ')}`);
        return;
      }
      const count = to - from + 1;
      parts.push({
        name,
        kind,
        from,
        to,
        points: pts,
        readAt: (r[c.readAt] ?? '').trim(),
        ignoreAccents: yes(r[c.accents] ?? ''),
        boxWins: key(r[c.box] ?? '') === 'lay o',
        firstQ: next,
        lastQ: next + count - 1,
      });
      next += count;
    });
    if (parts.length === 0 && errors.length === 0) errors.push('Bảng CẤU TRÚC chưa có dòng nào');
  }
  const questionCount = parts.length ? parts[parts.length - 1].lastQ : 0;
  if (questionCount > 200) errors.push(`Đề có ${questionCount} câu, tối đa 200`);

  // Hai dòng cùng tên phần phải không chồng khoảng câu
  for (let i = 0; i < parts.length; i++) {
    for (let j = i + 1; j < parts.length; j++) {
      const a = parts[i];
      const b = parts[j];
      if (key(a.name) === key(b.name) && a.from <= b.to && b.from <= a.to) {
        errors.push(`Phần "${a.name}": hai dòng chồng khoảng câu (${a.from}–${a.to} và ${b.from}–${b.to})`);
      }
    }
  }

  const sum = Math.round(parts.reduce((s, p) => s + p.points, 0) * 1000) / 1000;
  if (parts.length && Math.abs(sum - info.maxScore) > 0.01) {
    warnings.push(`Tổng điểm các phần là ${sum}, khác điểm tối đa ${info.maxScore}. Kiểm tra lại cột "Điểm phần"`);
  }

  // ───── ĐÁP ÁN
  const keys: AiKey[] = [];
  if (!tables.answers) {
    errors.push('Thiếu bảng ĐÁP ÁN (các cột: Mã đề, Phần, Câu, Đáp án đúng, Cách viết đúng khác 1…12)');
  } else if (parts.length > 0) {
    const [h, ...rows] = tables.answers;
    const ver = columnIndex(h, 'Mã đề');
    const pn = columnIndex(h, 'Phần');
    const qn = columnIndex(h, 'Câu');
    const main = columnIndex(h, 'Đáp án đúng');
    const alts = h.map((x, idx) => (key(x).startsWith('cach viet dung khac') ? idx : -1)).filter((x) => x >= 0);

    const byVersion = new Map<string, Map<number, AiKey['items'][number]>>();
    const problems: string[] = [];
    rows.forEach((r, i) => {
      if (r.every((x) => !x.trim())) return;
      const where = `Đáp án dòng ${i + 1}`;
      const partName = (r[pn] ?? '').trim();
      const q = num(r[qn] ?? '');
      if (q === null || !Number.isInteger(q)) {
        problems.push(`${where}: số câu "${r[qn] ?? ''}" không hợp lệ`);
        return;
      }
      const part = parts.find((p) => key(p.name) === key(partName) && q >= p.from && q <= p.to);
      if (!part) {
        problems.push(`${where}: không có phần "${partName}" chứa câu ${q}`);
        return;
      }
      const globalQ = part.firstQ + (q - part.from);
      const mainText = (r[main] ?? '').trim();
      let correct: string[];
      if (part.kind === 'choice') {
        correct = [...new Set(mainText.toUpperCase().replace(/[^A-E]/g, '').split('').filter(Boolean))].sort();
        const badLetters = correct.filter((l) => !info.options.includes(l));
        if (correct.length === 0) {
          problems.push(`${where} (${part.name} câu ${q}): chưa có chữ cái đáp án`);
          return;
        }
        if (badLetters.length) {
          problems.push(`${where} (${part.name} câu ${q}): "${badLetters.join(', ')}" không thuộc ${info.options}`);
          return;
        }
      } else {
        const variants = [mainText, ...alts.map((a) => r[a] ?? '')].flatMap((v) => splitTextAnswers(v));
        // Không phân biệt dấu: thêm bản không dấu của mọi đáp án có dấu
        if (part.ignoreAccents) for (const v of [...variants]) variants.push(stripAccents(v));
        const seen = new Set<string>();
        correct = variants.filter((v) => {
          const k = v.toLowerCase();
          if (seen.has(k)) return false;
          seen.add(k);
          return true;
        });
        if (splitTextAnswers(mainText).length === 0) {
          problems.push(`${where} (${part.name} câu ${q}): chưa có đáp án đúng`);
          return;
        }
        const tooLong = correct.find((v) => v.length > MAX_TEXT_ANSWER);
        if (tooLong) {
          problems.push(`${where} (${part.name} câu ${q}): đáp án dài quá ${MAX_TEXT_ANSWER} ký tự`);
          return;
        }
      }
      const versionCode = (r[ver] ?? '').trim().toUpperCase();
      if (versionCode !== '' && !/^[A-Z0-9-]{1,10}$/.test(versionCode)) {
        problems.push(`${where}: mã đề "${versionCode}" không hợp lệ (chữ, số, tối đa 10 ký tự)`);
        return;
      }
      const items = byVersion.get(versionCode) ?? new Map();
      if (items.has(globalQ)) {
        problems.push(`${where}: câu ${q} của ${part.name} bị trùng${versionCode ? ` ở mã đề ${versionCode}` : ''}`);
        return;
      }
      items.set(globalQ, { q: globalQ, kind: part.kind, correct, points: 0 });
      byVersion.set(versionCode, items);
    });
    errors.push(...problems.slice(0, 12));
    if (problems.length > 12) errors.push(`… và ${problems.length - 12} lỗi nữa ở bảng ĐÁP ÁN`);

    // Điểm từng câu theo điểm phần, rồi kiểm tra đủ câu cho từng mã đề
    const pointOf = new Map<number, number>();
    for (const p of parts) splitPoints(p.points, p.to - p.from + 1).forEach((v, i) => pointOf.set(p.firstQ + i, v));
    const codes = [...byVersion.keys()];
    if (codes.length > 1 && codes.includes('')) errors.push('Một số dòng có Mã đề, một số để trống. Hoặc đề chỉ có một mã đề (để trống hết), hoặc ghi mã đề cho mọi dòng');
    for (const code of codes.sort()) {
      const items = byVersion.get(code)!;
      const missing: number[] = [];
      for (let q = 1; q <= questionCount; q++) if (!items.has(q)) missing.push(q);
      if (missing.length) {
        const paper = missing.slice(0, 12).map((q) => {
          const p = parts.find((x) => q >= x.firstQ && q <= x.lastQ)!;
          return `${p.name} câu ${p.from + (q - p.firstQ)}`;
        });
        errors.push(`${code ? `Mã đề ${code}` : 'Bảng ĐÁP ÁN'} thiếu ${missing.length} câu: ${paper.join(', ')}${missing.length > 12 ? '…' : ''}`);
      }
      keys.push({
        versionCode: code,
        items: [...items.values()].sort((a, b) => a.q - b.q).map((it) => ({ ...it, points: pointOf.get(it.q) ?? 0 })),
      });
    }
    if (rows.filter((r) => r.some((x) => x.trim())).length === 0) errors.push('Bảng ĐÁP ÁN chưa có dòng nào');
  }

  return { info, parts, questionCount, keys, layoutHint: buildLayoutHint(info, parts), errors, warnings };
}

/** Mô tả cách đọc phiếu, đưa cho AI đọc ảnh bài làm (cột layoutHint của bài) */
export function buildLayoutHint(info: AiInfo, parts: ExamPart[]): string {
  if (parts.length === 0) return '';
  const lines = [
    `Kiểu phiếu: ${info.sheetType === 'Viết tay' ? 'Viết tay (học sinh viết chữ cái hoặc từ vào chỗ trống, ô, bảng)' : 'Khoanh trên đề (học sinh khoanh đáp án trên đề)'}. Số trang ảnh mỗi học sinh: ${info.pages}.`,
    'Các phần của đề (số câu in trên giấy; hệ thống đánh số liên tục các câu của cả bài, mỗi phần ghi kèm số câu hệ thống):',
  ];
  for (const p of parts) {
    const kind = p.kind === 'choice' ? 'trắc nghiệm' : 'điền từ';
    let line = `- ${p.name}: câu ${p.from}–${p.to} trên giấy (câu ${p.firstQ}–${p.lastQ} của hệ thống), ${kind}, ${p.points} điểm.`;
    if (p.readAt) line += ` Đọc đáp án ở: ${p.readAt}.`;
    if (p.boxWins) line += ' Học sinh vừa khoanh vừa chép vào bảng ô: lấy bảng ô làm chuẩn.';
    lines.push(line);
  }
  return lines.join('\n');
}
