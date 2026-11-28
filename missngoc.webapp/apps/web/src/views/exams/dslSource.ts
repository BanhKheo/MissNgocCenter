import type { AnswerKeyGrid, ExamRow } from '../../api/types';

const quote = (s: string) => `"${s.replace(/\\/g, '\\\\').replace(/"/g, '\\"')}"`;

/** [5, 6, 7, 8, 18] → "5-8, 18" */
function ranges(qs: number[]): string {
  const sorted = [...new Set(qs)].sort((a, b) => a - b);
  const parts: string[] = [];
  for (let i = 0; i < sorted.length; i++) {
    const start = sorted[i];
    while (i + 1 < sorted.length && sorted[i + 1] === sorted[i] + 1) i++;
    parts.push(start === sorted[i] ? String(start) : `${start}-${sorted[i]}`);
  }
  return parts.join(', ');
}

/** Các dòng đáp án: câu trắc nghiệm liền nhau gộp thành một dòng tối đa 10 câu, câu điền từ mỗi câu một dòng */
function keyLines(items: AnswerKeyGrid['items']): string[] {
  const lines: string[] = [];
  const sorted = [...items].sort((a, b) => a.q - b.q);
  let run: typeof sorted = [];
  const flush = () => {
    if (!run.length) return;
    const head = run.length === 1 ? `${run[0].q}` : `${run[0].q}-${run[run.length - 1].q}`;
    lines.push(`    ${head.padEnd(6)} ${run.map((it) => it.correct.join('/')).join(' ')}`);
    run = [];
  };
  for (const it of sorted) {
    if (it.kind === 'text') {
      flush();
      lines.push(`    ${String(it.q).padEnd(6)} ${it.correct.map(quote).join(' / ')}`);
    } else {
      if (run.length && (run[run.length - 1].q !== it.q - 1 || run.length === 10)) flush();
      run.push(it);
    }
  }
  flush();
  return lines;
}

/**
 * Prompt mẫu gửi Gemini / ChatGPT kèm file Word đề (có phần ĐÁP ÁN), để AI viết sẵn file .exam.
 * Cùng cách làm với "Soạn đáp án bằng AI" qua Excel: dán kết quả AI trả về vào ô mã nguồn, trình biên dịch dò lỗi ngay.
 */
export function buildDslPrompt(title: string, maxScore: number): string {
  return `Bạn là trợ lý soạn đáp án cho phần mềm chấm bài kiểm tra bằng ảnh của trung tâm tiếng Anh.
Tôi gửi kèm đề kiểm tra "${title}" (file Word, phần ĐÁP ÁN ở cuối đề).

Hãy viết MỘT file ExamDSL (.exam) mô tả đề này. Chỉ trả về mã nguồn trong một khối \`\`\`, không giải thích.

CÚ PHÁP (đúng thứ tự, đúng từ khoá, chữ thường):
exam "${title}" {
  questions <tổng số câu, đánh số liền 1..N>
  options   A B C D              // chữ cái của câu trắc nghiệm (A B C D hoặc A B C D E)
  max       ${maxScore}
  layout    "<mô tả ngắn bằng tiếng Anh: số trang ảnh, phần nào ứng với câu nào, chỗ học sinh ghi đáp án>"
  section "<tên phần>" <câu từ>-<câu đến> <choice|text> score <điểm phần>
  ...
  key {
    <câu từ>-<câu đến>  <đáp án trắc nghiệm cách nhau bằng dấu cách>     // VD 1-8  B A C D A B D C
    <câu>  "<đáp án>" / "<cách viết đúng khác>" / ...                    // câu viết, mỗi câu một dòng
  }
}
review {
  flag "AI không chắc"  when answer.status in [unclear, multiple]
  flag "Tên không khớp" when submission.nameMismatch
  flag "Không rõ mã đề" when not submission.versionKnown
}

QUY TẮC:
- Đánh số câu LIỀN từ 1 đến N cho cả đề, kể cả khi trên giấy mỗi phần đánh lại từ 1. Ghi chú thích // ở đầu file:
  "Part 2 câu 1-10 trên giấy = câu 21-30 trong app".
- section: "choice" là trắc nghiệm chọn A/B/C/D; "text" là câu viết (điền từ, chính tả, dịch, chia dạng từ...).
  Một phần trên đề có cả câu trắc nghiệm và câu viết thì tách 2 section. Tên phần luôn đặt trong dấu ngoặc kép.
- score: điểm của cả phần theo đề. Phần bị tách thì chia điểm theo số câu. Tổng score các section phải bằng ${maxScore}.
  Đề không ghi điểm từng phần thì bỏ "score", máy chia đều.
- key trắc nghiệm: mỗi câu MỘT chữ cái; câu có nhiều đáp án đúng ghi B/D. Mỗi dòng tối đa 10 câu.
- key câu viết: mỗi câu một dòng, mọi cách viết đúng đặt trong "..." và ngăn cách bằng " / ". Hãy TỰ TẠO đủ cách viết đúng:
  + hoa / thường, gạch nối, khoảng trắng (VD "T-shirt" / "t-shirt" / "tshirt" / "T shirt");
  + viết tắt và viết đầy đủ (VD "mustn't litter" / "must not litter");
  + tiếng Việt có dấu và không dấu, cách nói tương đương (VD "phong cảnh" / "cảnh quan" / "phong canh");
  + từ đồng nghĩa đúng nghĩa trong ngữ cảnh (VD "fridge" / "refrigerator"). Không thêm từ khác nghĩa hay sai từ loại.
- Phần nghe / chính tả: đáp án theo đúng thứ tự danh sách đọc cho học sinh nghe. Phần dịch: đáp án theo chiều đề yêu cầu.
- Đề có nhiều mã đề: thêm dòng "versions 101 102" sau options và viết mỗi mã một khối "key 101 { ... }".
- Trong chuỗi không dùng dấu " (thay bằng ') và không xuống dòng.
Kiểm tra lại trước khi trả: số câu trong key = questions; không câu nào thiếu hoặc lặp; tổng score = ${maxScore}.`;
}

/** File khởi đầu cho bài chưa có đáp án: AI viết sẵn theo prompt, hoặc tự gõ */
export function emptyExamSource(title: string, maxScore: number): string {
  return [
    '// Chưa có đáp án. Bấm "Sao chép prompt" gửi AI kèm file Word đề, rồi dán mã AI trả về vào đây; hoặc tự gõ.',
    `exam ${quote(title || 'Bài kiểm tra')} {`,
    '  questions 20',
    '  options   A B C D',
    `  max       ${maxScore}`,
    '',
    '  key {',
    '    // Ví dụ:  1-10  B A C D A B D C A B',
    '  }',
    '}',
    '',
  ].join('\n');
}

const num = (x: number) => String(+x.toFixed(3));

/**
 * Các phần để giữ đúng loại câu và điểm từng câu đang có trong app: gom câu cùng loại, cùng điểm.
 * Tổng điểm bằng thang điểm thì ghi `score` (tái tạo đúng từng câu), không thì ghi `weight` theo tỉ lệ.
 */
function sectionLines(items: AnswerKeyGrid['items'], maxScore: number): string[] {
  const groups = new Map<string, { kind: 'choice' | 'text'; points: number; qs: number[] }>();
  for (const it of items) {
    const key = `${it.kind}|${it.points}`;
    const g = groups.get(key) ?? { kind: it.kind, points: it.points, qs: [] };
    g.qs.push(it.q);
    groups.set(key, g);
  }
  const list = [...groups.values()].sort((a, b) => Math.min(...a.qs) - Math.min(...b.qs));
  const samePoints = new Set(list.map((g) => g.points)).size === 1;
  if (samePoints && list.every((g) => g.kind === 'choice')) return []; // đều trắc nghiệm, chia đều: không cần phần
  const total = list.reduce((s, g) => s + g.points * g.qs.length, 0);
  const useScore = !samePoints && Math.abs(total - maxScore) < 1e-6;
  const minPoints = Math.min(...list.map((g) => g.points)) || 1;
  const perKind = { choice: 0, text: 0 };
  const lines = list.map((g) => {
    const base = g.kind === 'text' ? 'Điền từ' : 'Trắc nghiệm';
    const count = list.filter((x) => x.kind === g.kind).length;
    const name = count > 1 ? `${base} ${++perKind[g.kind]}` : base;
    const mod = samePoints ? '' : useScore ? `  score ${num(g.points * g.qs.length)}` : `  weight ${num(g.points / minPoints)}`;
    return `  section ${quote(name).padEnd(16)} ${ranges(g.qs).padEnd(14)} ${g.kind.padEnd(6)}${mod}`;
  });
  return ['', ...lines];
}

/**
 * Dựng file .exam từ thông tin bài và đáp án đang có trong app, cho bài chưa từng soạn bằng ExamDSL.
 * Các phần dựng sao cho lưu lại không làm đổi loại câu và điểm từng câu.
 */
export function sourceFromApp(exam: ExamRow, keys: AnswerKeyGrid[]): string {
  const out: string[] = ['// Tạo từ thông tin và đáp án đang có trong app. Sửa xong bấm "Lưu vào bài kiểm tra".'];
  const versions = keys.map((k) => k.versionCode).filter(Boolean);
  const first = keys[0]?.items ?? [];

  out.push(`exam ${quote(exam.title)} {`);
  out.push(`  questions ${exam.questionCount}`);
  out.push(`  options   ${exam.options.split('').join(' ')}`);
  out.push(`  max       ${exam.maxScore}`);
  if (versions.length) out.push(`  versions  ${versions.join(' ')}`);
  if (exam.layoutHint) out.push(`  layout    ${quote(exam.layoutHint)}`);
  out.push(...sectionLines(first, exam.maxScore));
  if (keys.length === 0) {
    out.push('', '  key {', `    // Ghi đáp án câu 1 đến ${exam.questionCount}, ví dụ: 1-10  B A C D A B D C A B`, '  }');
  }
  for (const k of keys) {
    out.push('', `  key${k.versionCode ? ' ' + k.versionCode : ''} {`, ...keyLines(k.items), '  }');
  }
  out.push('}', '');
  out.push(
    'review {',
    '  flag "AI không chắc"  when answer.status in [unclear, multiple]',
    '  flag "Tên không khớp" when submission.nameMismatch',
    '  flag "Không rõ mã đề" when not submission.versionKnown',
    '}',
    '',
  );
  return out.join('\n');
}
