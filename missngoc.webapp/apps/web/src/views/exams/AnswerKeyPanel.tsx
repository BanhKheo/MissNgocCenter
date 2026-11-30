import { CloseOutlined, DeleteOutlined, SaveOutlined } from '@ant-design/icons';
import { App, Button, Flex, Input, Select, Space } from 'antd';
import { useEffect, useMemo, useRef, useState, type ReactNode } from 'react';
import { DEFAULT_VERSION_URL_PARAM, parseKeyAnswer, splitTextAnswers, type KeyAnswer, type QuestionKind } from '@missngoc/core';
import { del, errorMessage, put } from '../../api/client';
import type { AnswerKeyGrid, ExamRow } from '../../api/types';
import { RowAction } from '../../components/buttons';
import { pressable } from '../../utils/rowProps';

/** Số câu mỗi phần khi chia đáp án thành các phần "Part 1 · câu 1–20" */
const PART_SIZE = 20;

/** Một câu trong lưới: trắc nghiệm giữ các chữ đúng, điền từ giữ nguyên chuỗi đang gõ */
interface Cell {
  kind: QuestionKind;
  correct: string[];
  text: string;
}

const emptyCell = (kind: QuestionKind): Cell => ({ kind, correct: [], text: '' });

const fromAnswer = (a: KeyAnswer): Cell =>
  a.kind === 'text' ? { kind: 'text', correct: [], text: a.correct.join(' / ') } : { kind: 'choice', correct: a.correct, text: '' };

/** Câu điền từ: mỗi cách viết đúng một ô, lưu chung một chuỗi ngăn bằng " / " */
const partsOf = (text: string) => (text === '' ? [''] : text.split(' / '));
const joinParts = (parts: string[]) => parts.join(' / ');

const isFilled = (c: Cell) => (c.kind === 'text' ? splitTextAnswers(c.text).length > 0 : c.correct.length > 0);

/** Dạng gọn của lưới để so sánh "đã sửa chưa lưu" */
const fingerprint = (grid: Cell[]) => JSON.stringify(grid.map((c) => (c.kind === 'text' ? ['t', splitTextAnswers(c.text)] : ['c', c.correct])));

/** Đọc chuỗi đáp án dán vào: "1.C 2.D 5. twice 8. eight hours", "1A 2B 3C" hoặc "ABCDA..." */
export function parseKeyString(text: string, count: number, options: string): (KeyAnswer | null)[] {
  const out: (KeyAnswer | null)[] = Array.from({ length: count }, () => null);
  // Số câu có dấu . : ) phía sau thì cắt theo số câu, đọc được cả câu điền từ. Câu ngoài số câu của bài thì bỏ qua.
  const numbered = [...text.matchAll(/(?:^|[\s,;])(\d+)\s*[.:)]/g)];
  if (numbered.length > 0) {
    numbered.forEach((m, i) => {
      const q = Number(m[1]);
      const end = i + 1 < numbered.length ? numbered[i + 1].index : text.length;
      // Đáp án không xuống dòng: cắt ở cuối dòng để không dính chữ của phần sau
      const raw = text.slice(m.index + m[0].length, end).split(/\r?\n/)[0].replace(/[,;]\s*$/, '');
      const parsed = parseKeyAnswer(raw, options);
      if (q >= 1 && q <= count && !('error' in parsed)) out[q - 1] = parsed;
    });
    return out;
  }
  const t = text.toUpperCase();
  const pairs = [...t.matchAll(/(\d+)\s*[.:)\-]?\s*([A-E](?:\s*[,/]\s*[A-E])*)/g)];
  if (pairs.length > 0) {
    for (const m of pairs) {
      const q = Number(m[1]);
      const letters = m[2].split(/[,/\s]+/).filter((l) => options.includes(l));
      if (q >= 1 && q <= count && letters.length) out[q - 1] = { kind: 'choice', correct: letters };
    }
    return out;
  }
  const letters = t.replace(/[^A-E]/g, '').split('');
  letters.slice(0, count).forEach((l, i) => {
    if (options.includes(l)) out[i] = { kind: 'choice', correct: [l] };
  });
  return out;
}

/**
 * Tab Đáp án: sửa thẳng trên trang, chia theo phần 20 câu, 3 cột. Câu điền từ có nhiều ô cho các cách viết đúng.
 * Người không có quyền sửa đề chỉ xem.
 */
export function AnswerKeyPanel({
  exam,
  keys,
  canEdit,
  actions,
  onSaved,
}: {
  exam: ExamRow;
  keys: AnswerKeyGrid[];
  canEdit: boolean;
  /** Nút thêm cạnh nút Lưu (nhập Excel, soạn bằng ExamDSL) */
  actions?: ReactNode;
  onSaved: () => void;
}) {
  const { message } = App.useApp();
  const options = exam.options.split('');
  const existingCodes = keys.map((k) => k.versionCode);
  const [version, setVersion] = useState<string>(existingCodes[0] ?? '');
  const [newCode, setNewCode] = useState('');
  const [grid, setGrid] = useState<Cell[]>([]);
  const [saved, setSaved] = useState('');
  const [paste, setPaste] = useState('');
  const [showPaste, setShowPaste] = useState(false);
  const [saving, setSaving] = useState(false);
  const [multi, setMulti] = useState(false);
  // Điểm từng câu đã lưu (đề nhập bằng AI chia điểm theo phần): gửi lại khi lưu để không bị chia đều
  const pointsRef = useRef<Map<number, number>>(new Map());

  const code = version === '__new__' ? newCode.trim().toUpperCase() : version;

  // Mã đề đang chọn bị xoá hoặc chưa có thì quay về mã đề đầu tiên
  useEffect(() => {
    if (version !== '__new__' && keys.length > 0 && !existingCodes.includes(version)) setVersion(existingCodes[0]);
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [keys]);

  useEffect(() => {
    const key = keys.find((k) => k.versionCode === code);
    // Mã đề mới lấy loại câu theo mã đề đã có, vì các mã đề phải cùng loại câu
    const kindOf = (q: number) => keys[0]?.items.find((it) => it.q === q)?.kind ?? 'choice';
    const g = Array.from({ length: exam.questionCount }, (_, i) => {
      const item = key?.items.find((it) => it.q === i + 1);
      return item ? fromAnswer(item) : emptyCell(kindOf(i + 1));
    });
    setGrid(g);
    pointsRef.current = new Map((key ?? keys[0])?.items.map((it) => [it.q, it.points]) ?? []);
    setSaved(fingerprint(g));
  }, [code, keys, exam.questionCount]);

  const filled = useMemo(() => grid.filter(isFilled).length, [grid]);
  const dirty = fingerprint(grid) !== saved;

  const update = (qi: number, fn: (cur: Cell) => Cell) => setGrid((g) => g.map((cur, i) => (i === qi ? fn(cur) : cur)));

  const toggle = (qi: number, letter: string) =>
    update(qi, (cur) => {
      if (cur.correct.includes(letter)) return { ...cur, correct: cur.correct.filter((l) => l !== letter) };
      // Bình thường bấm chữ khác thì thay chữ cũ; bật "nhiều đáp án đúng" thì cộng thêm (đề lỗi)
      return { ...cur, correct: multi ? [...cur.correct, letter].sort() : [letter] };
    });

  const switchKind = (qi: number) => update(qi, (cur) => emptyCell(cur.kind === 'choice' ? 'text' : 'choice'));

  const applyPaste = () => {
    const parsed = parseKeyString(paste, exam.questionCount, exam.options);
    const n = parsed.filter(Boolean).length;
    if (n === 0) {
      message.warning('Không đọc được đáp án nào. Ví dụ: 1.C 2.D 5. twice, hoặc ABCDABCD...');
      return;
    }
    setGrid((g) => g.map((cur, i) => (parsed[i] ? fromAnswer(parsed[i]) : cur)));
    setPaste('');
    message.success(`Đã điền ${n} câu`);
  };

  const save = async () => {
    const missing = grid.map((c, i) => (isFilled(c) ? 0 : i + 1)).filter(Boolean);
    if (missing.length) {
      message.error(`Còn thiếu câu: ${missing.slice(0, 15).join(', ')}${missing.length > 15 ? '…' : ''}`);
      return;
    }
    if (version === '__new__' && !/^[A-Z0-9-]{1,10}$/.test(code)) {
      message.error('Mã đề gồm chữ, số, tối đa 10 ký tự');
      return;
    }
    setSaving(true);
    try {
      const res = await put<{ rescored: number; needRegrade: number }>(`/exams/${exam.id}/answer-keys/${code || DEFAULT_VERSION_URL_PARAM}`, {
        items: grid.map((c, i) => ({ q: i + 1, kind: c.kind, correct: c.kind === 'text' ? splitTextAnswers(c.text) : c.correct, points: pointsRef.current.get(i + 1) })),
      });
      if (res.needRegrade) message.warning(`Đã lưu đáp án. Có câu đổi loại nên ${res.needRegrade} bài cần chấm lại: bấm Chấm bài mới`, 8);
      else message.success(res.rescored ? `Đã lưu đáp án và chấm lại ${res.rescored} bài` : 'Đã lưu đáp án');
      if (version === '__new__') setVersion(code);
      onSaved();
    } catch (err) {
      message.error(errorMessage(err));
    } finally {
      setSaving(false);
    }
  };

  const deleteVersion = async () => {
    try {
      await del(`/exams/${exam.id}/answer-keys/${code || DEFAULT_VERSION_URL_PARAM}`);
      message.success('Đã xoá đáp án');
      onSaved();
    } catch (err) {
      message.error(errorMessage(err));
    }
  };

  const renderCell = (cell: Cell, i: number, paperNo: number) => (
    <div key={i} className="key-cell">
      <span className={isFilled(cell) ? 'key-no' : 'key-no text-danger'}>{paperNo}.</span>
      <div className="key-body">
        {cell.kind === 'choice' ? (
          <Space size={4} wrap style={{ paddingTop: 6 }}>
            {options.map((l) => (
              <Button key={l} size="small" type={cell.correct.includes(l) ? 'primary' : 'default'} disabled={!canEdit} onClick={() => toggle(i, l)} style={{ width: 30 }}>
                {l}
              </Button>
            ))}
            {canEdit && (
              <Button size="small" type="link" onClick={() => switchKind(i)} style={{ padding: '0 4px' }}>
                Điền từ
              </Button>
            )}
          </Space>
        ) : (
          <>
            {partsOf(cell.text).map((part, pi, all) => (
              <Flex key={pi} gap={4} align="center" style={{ marginTop: pi === 0 ? 0 : 6 }}>
                <Input
                  size="large"
                  readOnly={!canEdit}
                  placeholder={pi === 0 ? 'đáp án đúng' : 'cách viết đúng khác'}
                  value={part}
                  onChange={(e) => update(i, (cur) => ({ ...cur, text: joinParts(all.map((p, k) => (k === pi ? e.target.value : p))) }))}
                />
                {pi > 0 && canEdit && (
                  <Button
                    type="text"
                    size="small"
                    aria-label="Xoá cách viết này"
                    icon={<CloseOutlined />}
                    onClick={() => update(i, (cur) => ({ ...cur, text: joinParts(all.filter((_, k) => k !== pi)) }))}
                  />
                )}
              </Flex>
            ))}
            {canEdit && (
              <div className="key-links">
                <a {...pressable(() => update(i, (cur) => ({ ...cur, text: joinParts([...partsOf(cur.text), '']) })))}>+ đáp án đúng khác</a>
                <a className="key-switch" {...pressable(() => switchKind(i))}>
                  đổi sang A–D
                </a>
              </div>
            )}
          </>
        )}
      </div>
    </div>
  );

  // Có cấu trúc đề (nhập bằng AI) thì chia theo phần thật của đề, số câu hiện theo giấy; không thì chia mỗi 20 câu
  const parts = exam.structure && exam.structure.length > 0 && exam.structure[exam.structure.length - 1].lastQ === grid.length ? exam.structure : null;
  const groups: { title: string; start: number; end: number; paperFrom: number }[] = parts
    ? parts.map((p) => ({
        title: `${p.name} · câu ${p.from}–${p.to} · ${p.kind === 'choice' ? 'Trắc nghiệm' : 'Điền từ'} · ${p.points} điểm`,
        start: p.firstQ - 1,
        end: p.lastQ,
        paperFrom: p.from,
      }))
    : Array.from({ length: Math.ceil(grid.length / PART_SIZE) }, (_, p) => {
        const start = p * PART_SIZE;
        const end = Math.min(grid.length, start + PART_SIZE);
        return { title: `Part ${p + 1} · câu ${start + 1}–${end}`, start, end, paperFrom: start + 1 };
      });

  return (
    <div>
      <Flex justify="space-between" align="flex-start" gap={12} wrap style={{ marginBottom: 4 }}>
        <div>
          <h3 className="key-heading">Đáp án</h3>
          <div className="muted">
            {exam.questionCount} câu · lựa chọn {options.join(', ')} · thang điểm {exam.maxScore}
            {canEdit && ` · đã điền ${filled}/${exam.questionCount}`}
          </div>
        </div>
        <Space wrap>
          {(canEdit || existingCodes.length > 1) && (
            <Select
              style={{ minWidth: 160 }}
              value={version}
              onChange={setVersion}
              options={[
                ...(existingCodes.includes('') || existingCodes.length === 0 ? [{ value: '', label: 'Mã đề chung' }] : []),
                ...existingCodes.filter(Boolean).map((c) => ({ value: c, label: `Mã đề ${c}` })),
                ...(canEdit ? [{ value: '__new__', label: '+ Thêm mã đề mới' }] : []),
              ]}
            />
          )}
          {version === '__new__' && <Input style={{ width: 130 }} placeholder="Ví dụ 101" value={newCode} onChange={(e) => setNewCode(e.target.value)} maxLength={10} />}
          {canEdit && existingCodes.includes(version) && (
            <RowAction
              danger
              icon={<DeleteOutlined />}
              label="Xoá đáp án mã đề này"
              confirm={{ title: 'Xoá đáp án mã đề này?', okText: 'Xoá' }}
              onClick={deleteVersion}
            />
          )}
          {canEdit && actions}
          {canEdit && (
            <Button type="primary" icon={<SaveOutlined />} loading={saving} disabled={!dirty && version !== '__new__'} onClick={save}>
              Lưu đáp án
            </Button>
          )}
        </Space>
      </Flex>

      {canEdit && (
        <div style={{ margin: '8px 0 4px' }}>
          <Flex gap={12} wrap align="center">
            <a aria-expanded={showPaste} {...pressable(() => setShowPaste((v) => !v))}>{showPaste ? 'Ẩn ô dán nhanh' : 'Dán nhanh đáp án'}</a>
            <Button size="small" type={multi ? 'primary' : 'default'} onClick={() => setMulti((m) => !m)}>
              {multi ? 'Đang cho phép nhiều đáp án đúng' : 'Cho phép nhiều đáp án đúng'}
            </Button>
            {dirty && <span className="muted">Có thay đổi chưa lưu</span>}
          </Flex>
          {showPaste && (
            <>
              <Flex gap={8} className="mt-8">
                <Input.TextArea
                  autoSize={{ minRows: 1, maxRows: 4 }}
                  placeholder="Dán nhanh: 1.C 2.D 5. twice 8. eight hours ... hoặc ABCDABCD..."
                  value={paste}
                  onChange={(e) => setPaste(e.target.value)}
                />
                <Button onClick={applyPaste}>Điền</Button>
              </Flex>
              <p className="muted" style={{ margin: '4px 0 0' }}>
                Chữ cái là câu trắc nghiệm, chữ khác là câu điền từ. Câu điền từ có nhiều cách viết đúng thì bấm "+ đáp án đúng khác". Khi chấm không
                phân biệt chữ hoa, chữ thường và dấu chấm cuối, nhưng sai chính tả là sai.
              </p>
            </>
          )}
        </div>
      )}

      {groups.map((g) => (
        <section key={`${g.start}-${g.end}`}>
          <div className="key-part-title">{g.title}</div>
          <div className="key-cols">{grid.slice(g.start, g.end).map((cell, k) => renderCell(cell, g.start + k, g.paperFrom + k))}</div>
        </section>
      ))}
    </div>
  );
}
