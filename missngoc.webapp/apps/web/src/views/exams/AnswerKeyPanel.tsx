import { CloseOutlined, DeleteOutlined, SaveOutlined } from '@ant-design/icons';
import { App, Button, Flex, Input, Select, Space } from 'antd';
import { useEffect, useMemo, useRef, useState, type ReactNode } from 'react';
import { DEFAULT_VERSION_URL_PARAM, splitTextAnswers } from '@missngoc/core';
import { del, errorMessage, put } from '../../api/client';
import type { AnswerKeyGrid, ExamRow } from '../../api/types';
import { RowAction } from '../../components/buttons';
import { UNSAVED_CONFIRM, useUnsavedGuard } from '../../hooks/useUnsavedGuard';
import { pressable } from '../../utils/rowProps';
import { emptyCell, fingerprint, fromAnswer, isFilled, joinParts, parseKeyString, partsOf, type Cell } from './answerKeyGrid';

/** Số câu mỗi phần khi chia đáp án thành các phần "Part 1 · câu 1–20" */
const PART_SIZE = 20;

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
  const { message, modal } = App.useApp();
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
    const key = version === '__new__' ? undefined : keys.find((k) => k.versionCode === version);
    // Vừa lưu mã đề mới, danh sách chưa tải lại: giữ lưới đang có
    if (version && version !== '__new__' && !key) return;
    // Mã đề mới lấy loại câu theo mã đề đã có, vì các mã đề phải cùng loại câu
    const kindOf = (q: number) => keys[0]?.items.find((it) => it.q === q)?.kind ?? 'choice';
    const g = Array.from({ length: exam.questionCount }, (_, i) => {
      const item = key?.items.find((it) => it.q === i + 1);
      return item ? fromAnswer(item) : emptyCell(kindOf(i + 1));
    });
    setGrid(g);
    pointsRef.current = new Map((key ?? keys[0])?.items.map((it) => [it.q, it.points]) ?? []);
    setSaved(fingerprint(g));
  }, [version, keys, exam.questionCount]);

  const filled = useMemo(() => grid.filter(isFilled).length, [grid]);
  const dirty = fingerprint(grid) !== saved;
  useUnsavedGuard(canEdit && dirty);

  // Đổi mã đề nạp lại lưới đáp án, nên đang sửa dở thì hỏi trước
  const changeVersion = (v: string) => {
    if (canEdit && dirty) modal.confirm({ ...UNSAVED_CONFIRM, content: 'Nếu đổi mã đề bây giờ, các đáp án đang sửa sẽ mất.', okText: 'Đổi mã đề', onOk: () => setVersion(v) });
    else setVersion(v);
  };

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
    // Trùng mã đã có thì sẽ ghi đè đáp án cũ của mã đó
    if (version === '__new__' && existingCodes.includes(code)) {
      message.error(`Mã đề ${code} đã có. Chọn mã đề này trong danh sách để sửa`);
      return;
    }
    setSaving(true);
    try {
      const res = await put<{ rescored: number; needRegrade: number }>(`/exams/${exam.id}/answer-keys/${code || DEFAULT_VERSION_URL_PARAM}`, {
        items: grid.map((c, i) => ({ q: i + 1, kind: c.kind, correct: c.kind === 'text' ? splitTextAnswers(c.text) : c.correct, points: pointsRef.current.get(i + 1) })),
      });
      if (res.needRegrade) message.warning(`Đã lưu đáp án. Có câu đổi loại nên ${res.needRegrade} bài cần chấm lại: bấm Chấm bài mới`, 8);
      else message.success(res.rescored ? `Đã lưu đáp án và chấm lại ${res.rescored} bài` : 'Đã lưu đáp án');
      setSaved(fingerprint(grid));
      if (version === '__new__') {
        setVersion(code);
        setNewCode('');
      }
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
      setVersion(existingCodes.find((c) => c !== version) ?? '');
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
              <Button key={l} size="small" className="key-bubble" aria-label={`Câu ${paperNo}, đáp án ${l}`} type={cell.correct.includes(l) ? 'primary' : 'default'} aria-pressed={cell.correct.includes(l)} disabled={!canEdit} onClick={() => toggle(i, l)}>
                {l}
              </Button>
            ))}
            {canEdit && (
              <Button size="small" type="link" className="key-kind" aria-label={`Câu ${paperNo}: Điền từ`} onClick={() => switchKind(i)}>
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
                  aria-label={`Câu ${paperNo}, ${pi === 0 ? 'đáp án đúng' : `cách viết đúng khác ${pi}`}`}
                  placeholder={pi === 0 ? 'đáp án đúng' : 'cách viết đúng khác'}
                  value={part}
                  onChange={(e) => update(i, (cur) => ({ ...cur, text: joinParts(all.map((p, k) => (k === pi ? e.target.value : p))) }))}
                />
                {pi > 0 && canEdit && (
                  <Button
                    type="text"
                    size="small"
                    aria-label={`Câu ${paperNo}: xoá cách viết ${pi}`}
                    icon={<CloseOutlined />}
                    onClick={() => update(i, (cur) => ({ ...cur, text: joinParts(all.filter((_, k) => k !== pi)) }))}
                  />
                )}
              </Flex>
            ))}
            {canEdit && (
              <div className="key-links">
                <a aria-label={`Câu ${paperNo}: + đáp án đúng khác`} {...pressable(() => update(i, (cur) => ({ ...cur, text: joinParts([...partsOf(cur.text), '']) })))}>+ đáp án đúng khác</a>
                <a className="key-switch" aria-label={`Câu ${paperNo}: đổi sang A–D`} {...pressable(() => switchKind(i))}>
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
          <h2 className="key-heading">Đáp án</h2>
          <div className="muted">
            {exam.questionCount} câu · lựa chọn {options.join(', ')} · thang điểm {exam.maxScore}
            {canEdit && ` · đã điền ${filled}/${exam.questionCount}`}
          </div>
        </div>
        <Space wrap>
          {(canEdit || existingCodes.length > 1) && (
            <Select
              aria-label="Mã đề"
              style={{ minWidth: 160 }}
              value={version}
              onChange={changeVersion}
              options={[
                ...(existingCodes.includes('') || existingCodes.length === 0 ? [{ value: '', label: 'Mã đề chung' }] : []),
                ...existingCodes.filter(Boolean).map((c) => ({ value: c, label: `Mã đề ${c}` })),
                ...(canEdit ? [{ value: '__new__', label: '+ Thêm mã đề mới' }] : []),
              ]}
            />
          )}
          {version === '__new__' && <Input aria-label="Mã đề mới" style={{ width: 130 }} placeholder="Ví dụ 101" value={newCode} onChange={(e) => setNewCode(e.target.value)} maxLength={10} />}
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
                  aria-label="Dán nhanh đáp án"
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
          <h3 className="key-part-title">{g.title}</h3>
          <div className="key-cols">{grid.slice(g.start, g.end).map((cell, k) => renderCell(cell, g.start + k, g.paperFrom + k))}</div>
        </section>
      ))}
    </div>
  );
}
