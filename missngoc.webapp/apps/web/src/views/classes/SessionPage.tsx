import { SaveOutlined, SearchOutlined } from '@ant-design/icons';
import { useQueryClient } from '@tanstack/react-query';
import { App, Button, Card, Checkbox, Flex, Input, Select, Table, Tabs, Tag } from 'antd';
import type { ColumnsType } from 'antd/es/table';
import dayjs from 'dayjs';
import { useMemo, useState } from 'react';
import { Link, useBeforeUnload, useParams } from 'react-router-dom';
import { PMS, RoutePaths, WEEKDAY_LABEL } from '@missngoc/core';
import { errorMessage, put } from '../../api/client';
import { qk, useGradebookTemplate, useSession } from '../../api/queries';
import type { SessionDetail } from '../../api/types';
import { QueryError } from '../../components/LoadError';
import { PageHeader } from '../../components/PageHeader';
import { useIsMobile } from '../../hooks/useIsMobile';
import { useCan } from '../../store';

type Student = SessionDetail['students'][number];
type Edit = { status?: string | null; homework?: string | null };

type Code = { code: string; label: string; fill?: string; font?: string };

const ymd = (iso: string) => iso.slice(0, 10);
const fmtScore = (x: number) => (Number.isInteger(x) ? String(x) : String(+x.toFixed(2)));

/**
 * Nút chọn một chạm cho điện thoại (thay cho ô chọn xổ xuống hay bị che và bấm nhầm trên iPhone).
 * Bấm lại nút đang chọn là bỏ chọn.
 */
function CodePicker({ label, codes, value, disabled, onChange }: { label: string; codes: Code[]; value: string | null; disabled: boolean; onChange: (v: string | null) => void }) {
  return (
    <div className="att-picker" role="group" aria-label={label}>
      {codes.map((c) => {
        const on = value === c.code;
        return (
          <button
            key={c.code}
            type="button"
            className={on ? 'att-chip on' : 'att-chip'}
            aria-pressed={on}
            title={c.label}
            disabled={disabled}
            style={on && c.fill ? { background: c.fill, color: c.font ?? undefined, borderColor: c.font ?? c.fill } : undefined}
            onClick={() => onChange(on ? null : c.code)}
          >
            <b>{c.code}</b>
            <span>{c.label}</span>
          </button>
        );
      })}
    </div>
  );
}

/** Điểm của học sinh trong một bài: số điểm, "Vắng", hoặc "—" khi chưa chấm */
function ScoreText({ cell, maxScore }: { cell?: { status: string; score: number | null }; maxScore: number }) {
  if (!cell || cell.status === 'NO_IMAGE') return <span className="muted">—</span>;
  if (cell.status === 'ABSENT') return <Tag>Vắng</Tag>;
  if (cell.score === null) return <span className="muted">Đang chấm</span>;
  return (
    <b>
      {fmtScore(cell.score)}
      <span className="muted">/{fmtScore(maxScore)}</span>
    </b>
  );
}

/** Bỏ dấu và chữ hoa để tìm tên không cần gõ dấu */
const fold = (s: string) =>
  s
    .normalize('NFD')
    .replace(/\p{M}/gu, '')
    .replace(/đ/g, 'd')
    .toLowerCase();

/** Điểm danh và bài tập về nhà của một buổi học */
export function SessionPage() {
  const { id = '', sessionId = '' } = useParams();
  const { message } = App.useApp();
  const queryClient = useQueryClient();
  const isMobile = useIsMobile();
  const canEdit = useCan(PMS.ATT_USER, PMS.GRD_USER);
  const session = useSession(sessionId);
  const template = useGradebookTemplate();
  const [edits, setEdits] = useState<Record<string, Edit>>({});
  const [restPresent, setRestPresent] = useState(false);
  const [restHomework, setRestHomework] = useState(false);
  const [keyword, setKeyword] = useState('');
  const [saving, setSaving] = useState(false);

  const s = session.data;
  const attCodes = template.data?.attendanceCodes ?? [];
  const exams = s?.exams ?? [];
  const hwCodes = template.data?.homeworkCodes ?? [];
  const presentCode = attCodes.find((c) => c.present)?.code;
  const doneCode = hwCodes[0]?.code;

  const statusOf = (st: Student) => (edits[st.studentId]?.status !== undefined ? edits[st.studentId].status! : st.status);
  const homeworkOf = (st: Student) => (edits[st.studentId]?.homework !== undefined ? edits[st.studentId].homework! : st.homework);
  const setEdit = (studentId: string, patch: Edit) => setEdits((e) => ({ ...e, [studentId]: { ...e[studentId], ...patch } }));

  const counts = useMemo(() => {
    const list = s?.students ?? [];
    const present = new Set(attCodes.filter((c) => c.present).map((c) => c.code));
    let here = 0;
    let away = 0;
    let none = 0;
    for (const st of list) {
      const v = edits[st.studentId]?.status !== undefined ? edits[st.studentId].status : st.status;
      if (!v) none += 1;
      else if (present.has(v)) here += 1;
      else away += 1;
    }
    return { total: list.length, here, away, none };
  }, [s, edits, attCodes]);

  const q = fold(keyword.trim());
  const shown = (s?.students ?? []).filter((st) => !q || fold(st.fullName).includes(q) || fold(st.studentCode).includes(q));

  // Các học sinh có thay đổi so với dữ liệu đã lưu (tính cả "Còn lại: ...")
  const changes = (s?.students ?? [])
    .map((st) => {
      const status = statusOf(st) ?? (restPresent && presentCode ? presentCode : null);
      const homework = homeworkOf(st) ?? (restHomework && doneCode ? doneCode : null);
      return { studentId: st.studentId, status, homework, changed: status !== st.status || homework !== st.homework };
    })
    .filter((i) => i.changed)
    .map(({ studentId, status, homework }) => ({ studentId, status, homework }));

  // Đóng tab hay tải lại khi còn thay đổi chưa lưu thì trình duyệt hỏi lại
  useBeforeUnload((e) => {
    if (changes.length > 0) e.preventDefault();
  });

  const save = async () => {
    if (!s) return;
    const items = changes;
    if (items.length === 0) {
      message.info('Không có thay đổi để lưu');
      return;
    }
    setSaving(true);
    try {
      await put(`/class-sessions/${s.id}/attendance`, { items });
      message.success(`Đã lưu ${items.length} học sinh`);
      setEdits({});
      setRestPresent(false);
      setRestHomework(false);
      void queryClient.invalidateQueries({ queryKey: qk.session(s.id) });
      void queryClient.invalidateQueries({ queryKey: qk.sessions(id) });
      void queryClient.invalidateQueries({ queryKey: ['classes', id, 'gradebook'] });
    } catch (err) {
      message.error(errorMessage(err));
    } finally {
      setSaving(false);
    }
  };

  const today = dayjs().format('YYYY-MM-DD');
  const dateText = s ? ymd(s.date).split('-').reverse().join('/') : '';
  const weekday = s ? WEEKDAY_LABEL[dayjs(ymd(s.date)).day() || 7] : '';

  if (session.isLoadingError) return <QueryError query={[session, template]} what="buổi học" />;

  return (
    <div>
      <PageHeader
        parents={[{ label: 'Quản lý lớp học', to: RoutePaths.classes }]}
        back={{ label: s?.className ?? 'Lớp', to: RoutePaths.classDetail(id) }}
        title={s ? `Buổi ${s.number} — ${dateText}` : ''}
        tags={s && (ymd(s.date) > today ? <Tag>Dự kiến</Tag> : <Tag color="green">Đã học</Tag>)}
        subtitle={s ? [weekday, s.className, s.note].filter(Boolean).join(' · ') : undefined}
      />
      <QueryError query={[session, template]} what="buổi học" />
      <Card loading={session.isLoading || template.isLoading}>
        <Tabs items={[{ key: 'att', label: 'Chuyên cần' }]} />
        {exams.length > 0 && (
          <Flex gap={8} wrap align="center" className="mb-12">
            <span className="muted">Bài kiểm tra buổi này:</span>
            {exams.map((e) => (
              <Link key={e.id} to={RoutePaths.examDetail(e.id)}>
                <Tag color="blue">{e.title}</Tag>
              </Link>
            ))}
          </Flex>
        )}
        <Flex gap={24} wrap align="baseline" className="session-summary">
          <span>
            Sĩ số <b>{counts.total}</b>
          </span>
          <span>
            Có mặt <b className="text-success">{counts.here}</b>
          </span>
          <span>
            Vắng <b className="text-danger">{counts.away}</b>
          </span>
          <span className="muted">
            Chưa ghi nhận <b>{counts.none}</b>
          </span>
        </Flex>
        <Flex gap={12} wrap align="center" style={{ margin: '16px 0' }}>
          <Input
            allowClear
            prefix={<SearchOutlined />}
            aria-label="Tìm tên hoặc mã học sinh trong lớp"
            placeholder="Tìm tên hoặc mã học sinh trong lớp"
            style={{ width: 340, maxWidth: '100%' }}
            value={keyword}
            onChange={(e) => setKeyword(e.target.value)}
          />
          {canEdit && (
            <>
              <Checkbox checked={restPresent} onChange={(e) => setRestPresent(e.target.checked)} disabled={!presentCode}>
                Còn lại: Có mặt
              </Checkbox>
              <Checkbox checked={restHomework} onChange={(e) => setRestHomework(e.target.checked)} disabled={!doneCode}>
                Còn lại: {hwCodes[0]?.label ?? 'Đã làm bài tập'}
              </Checkbox>
            </>
          )}
        </Flex>
        {isMobile ? (
          <ul className="att-list" aria-label="Điểm danh học sinh">
            {shown.map((st) => (
              <li key={st.studentId} className={`att-row${edits[st.studentId] ? ' edited' : ''}`}>
                <div className="att-name">
                  <b>{st.fullName}</b>
                  <span className="cell-sub">{st.studentCode}</span>
                </div>
                <CodePicker
                  label={`Điểm danh ${st.fullName}`}
                  codes={attCodes}
                  value={statusOf(st)}
                  disabled={!canEdit}
                  onChange={(v) => setEdit(st.studentId, { status: v })}
                />
                <CodePicker
                  label={`Bài tập về nhà ${st.fullName}`}
                  codes={hwCodes}
                  value={homeworkOf(st)}
                  disabled={!canEdit}
                  onChange={(v) => setEdit(st.studentId, { homework: v })}
                />
                {exams.map((e) => (
                  <div key={e.id} className="att-score">
                    <span className="muted">{e.title}</span>
                    <ScoreText cell={st.scores[e.id]} maxScore={e.maxScore} />
                  </div>
                ))}
              </li>
            ))}
            {shown.length === 0 && <li className="muted">Không có học sinh nào khớp từ khoá</li>}
          </ul>
        ) : (
        <Table<Student>
          rowKey="studentId"
          dataSource={shown}
          pagination={false}
          scroll={{ x: true }}
          columns={[
            ...([
            {
              title: 'Học sinh',
              key: 'name',
              render: (_: unknown, st: Student) => (
                <>
                  <b>{st.fullName}</b>
                  <div className="cell-sub">{st.studentCode}</div>
                </>
              ),
            },
            {
              title: 'Điểm danh',
              key: 'status',
              width: 240,
              render: (_: unknown, st: Student) => (
                <Select
                  allowClear
                  disabled={!canEdit}
                  placeholder="Chưa ghi nhận"
                  className="w-full"
                  value={statusOf(st) ?? undefined}
                  onChange={(v) => setEdit(st.studentId, { status: v ?? null })}
                  options={attCodes.map((c) => ({ value: c.code, label: `${c.code} · ${c.label}` }))}
                />
              ),
            },
            {
              title: 'Bài tập về nhà',
              key: 'homework',
              width: 240,
              render: (_: unknown, st: Student) => (
                <Select
                  allowClear
                  disabled={!canEdit}
                  placeholder="Chưa ghi nhận"
                  className="w-full"
                  value={homeworkOf(st) ?? undefined}
                  onChange={(v) => setEdit(st.studentId, { homework: v ?? null })}
                  options={hwCodes.map((c) => ({ value: c.code, label: `${c.code} · ${c.label}` }))}
                />
              ),
            },
            ] as ColumnsType<Student>),
            ...exams.map((e) => ({
              title: <Link to={RoutePaths.examDetail(e.id)}>{e.title}</Link>,
              key: `exam-${e.id}`,
              width: 150,
              render: (_: unknown, st: Student) => <ScoreText cell={st.scores[e.id]} maxScore={e.maxScore} />,
            })),
          ]}
        />
        )}
      </Card>

      {canEdit && (
        <div className="save-bar" role="region" aria-label="Lưu điểm danh">
          <span className={changes.length ? 'save-bar-count dirty' : 'save-bar-count'} aria-live="polite">
            {changes.length ? `${changes.length} học sinh có thay đổi chưa lưu` : 'Chưa có thay đổi'}
          </span>
          <Flex gap={8}>
            {changes.length > 0 && (
              <Button
                onClick={() => {
                  setEdits({});
                  setRestPresent(false);
                  setRestHomework(false);
                }}
              >
                Bỏ thay đổi
              </Button>
            )}
            <Button type="primary" icon={<SaveOutlined />} loading={saving} disabled={changes.length === 0} onClick={save}>
              Lưu
            </Button>
          </Flex>
        </div>
      )}
    </div>
  );
}
