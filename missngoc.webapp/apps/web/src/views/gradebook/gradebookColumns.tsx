import { DeleteOutlined, DownOutlined, TeamOutlined } from '@ant-design/icons';
import { Dropdown, Popover, Tag, Tooltip } from 'antd';
import type { ColumnsType } from 'antd/es/table';
import { RoutePaths } from '@missngoc/core';
import type { GbCell, GbColumn, GbRow, Gradebook } from '../../api/types';
import { pressable } from '../../utils/rowProps';
import { CodePicker, EditorBox, ScoreEditor } from './CellEditor';

export type Active = { row: string; col: string } | null;

interface Options {
  g: Gradebook;
  canEdit: boolean;
  isMobile: boolean;
  active: Active;
  setActive: (a: Active) => void;
  close: () => void;
  navigate: (to: string) => void;
  onAttendance: (col: GbColumn, items: { studentId: string; value: string | null }[]) => void;
  onScore: (col: GbColumn, studentId: string, score: number | null, absent?: boolean) => void;
  onDeleteSession: (col: GbColumn) => void;
}

const LEFT_KINDS = new Set(['stt', 'studentCode', 'fullName', 'average', 'rank']);

const cellStyle = (c?: GbCell): React.CSSProperties | undefined =>
  c?.style ? { background: c.style.fill, color: c.style.font, fontWeight: c.style.bold ? 600 : undefined } : undefined;

const columnName = (c: GbColumn) => `${c.kind === 'homework' ? 'Bài tập' : c.title}${c.subtitle ? ` · ${c.subtitle}` : ''}`;

function header(c: GbColumn, { g, canEdit, navigate, onAttendance, onDeleteSession }: Options) {
  if (c.kind === 'attendance' && canEdit) {
    const presentCode = g.attendanceCodes.find((a) => a.present)?.code;
    return (
      <Dropdown
        trigger={['click']}
        menu={{
          items: [
            { key: 'all', icon: <TeamOutlined />, label: `Học sinh chưa điểm danh: ${presentCode ?? ''}`, disabled: !presentCode },
            { type: 'divider' },
            { key: 'delete', icon: <DeleteOutlined />, label: 'Xoá buổi học', danger: true },
          ],
          onClick: ({ key }) => {
            if (key === 'delete') onDeleteSession(c);
            if (key === 'all' && presentCode) {
              const empty = g.rows.filter((r) => r.inClass && !r.cells[c.key]?.value).map((r) => ({ studentId: r.studentId, value: presentCode }));
              if (empty.length) onAttendance(c, empty);
            }
          },
        }}
      >
        <button type="button" className="gb-plain-btn gb-head gb-head-action" aria-haspopup="menu">
          <div>
            {c.title} <DownOutlined className="gb-head-caret" />
          </div>
          <div className="gb-head-sub">{c.subtitle}</div>
        </button>
      </Dropdown>
    );
  }
  if (c.kind === 'score') {
    return (
      <Tooltip title={`Mở bài kiểm tra · thang ${c.maxScore} · hệ số ${c.weight}`}>
        <div className="gb-head gb-head-action" {...pressable(() => navigate(RoutePaths.examDetail(c.examId!)))}>
          <div className="gb-head-title">{c.title}</div>
          <div className="gb-head-sub">{c.subtitle}</div>
        </div>
      </Tooltip>
    );
  }
  return (
    <div className="gb-head">
      <div>{c.title}</div>
      {c.subtitle && <div className="gb-head-sub">{c.subtitle}</div>}
    </div>
  );
}

/** Các cột của bảng sổ điểm. Ô sửa được hoặc mở được là một nút, đi tới bằng phím mũi tên (useGridKeys) */
export function gradebookColumns(opt: Options): ColumnsType<GbRow> {
  const { g, canEdit, isMobile, active, setActive, close, navigate, onAttendance, onScore } = opt;

  return g.columns.map((c) => {
    const isEditable = (r: GbRow) =>
      canEdit && r.inClass && (c.kind === 'attendance' || c.kind === 'homework' || (c.kind === 'score' && c.gradingMode === 'MANUAL'));
    const opensReview = (cell?: GbCell) => c.kind === 'score' && c.gradingMode === 'AI' && !!cell?.submissionId && typeof cell.value === 'number';

    return {
      key: c.key,
      title: header(c, opt),
      width: Math.max(c.width * 9, c.kind === 'fullName' ? 180 : 56),
      fixed: LEFT_KINDS.has(c.kind) && (!isMobile || c.kind === 'fullName') ? ('left' as const) : undefined,
      align: c.kind === 'fullName' || c.kind === 'studentCode' ? undefined : ('center' as const),
      onHeaderCell: () => ({ style: { background: c.header.fill, color: c.header.font } }),
      onCell: (r: GbRow) => {
        const cell = r.cells[c.key];
        const editable = isEditable(r);
        const review = opensReview(cell);
        return {
          style: { ...cellStyle(cell), cursor: editable || review ? 'pointer' : undefined },
          onClick: (e: React.MouseEvent) => {
            // Hộp nhập điểm nằm ngoài bảng nhưng sự kiện React vẫn nổi lên ô: bỏ qua
            if (!e.currentTarget.contains(e.target as Node)) return;
            if (editable) setActive({ row: r.key, col: c.key });
            else if (review) navigate(RoutePaths.submissionReview(c.examId!, cell!.submissionId!));
          },
        };
      },
      render: (_: unknown, r: GbRow) => {
        const cell = r.cells[c.key];
        if (c.kind === 'fullName') {
          return (
            <>
              {cell?.value} {!r.inClass && <Tag>Đã rời lớp</Tag>}
            </>
          );
        }
        const content =
          c.kind === 'score' && cell?.pending ? <Tooltip title="Bài AI chấm còn chờ duyệt, điểm có thể còn đổi">{cell.value}*</Tooltip> : (cell?.value ?? '');
        const editable = isEditable(r);
        if (!editable && !opensReview(cell)) return content;

        const open = editable && active?.row === r.key && active.col === c.key;
        const name = `${r.cells.fullName?.value} · ${columnName(c)}`;
        const button = (
          <button
            type="button"
            className="gb-plain-btn gb-cell"
            tabIndex={-1}
            data-gb=""
            data-row={r.key}
            data-col={c.key}
            aria-label={`${name}: ${cell?.value ?? 'chưa có'}${cell?.pending ? ', chờ duyệt' : ''}`}
            aria-haspopup={editable ? 'dialog' : undefined}
            aria-expanded={editable ? open : undefined}
          >
            {content || ' '}
          </button>
        );
        if (!open) return button;

        return (
          <Popover
            open
            trigger="click"
            title={name}
            onOpenChange={(o) => !o && close()}
            content={
              <EditorBox label={name} onClose={close}>
                {c.kind === 'score' ? (
                  <ScoreEditor cell={cell ?? { value: null }} max={c.maxScore ?? 10} onSave={(score, absent) => onScore(c, r.studentId, score, absent)} />
                ) : (
                  <CodePicker
                    value={(cell?.value as string | null | undefined) ?? null}
                    codes={c.kind === 'attendance' ? g.attendanceCodes : g.homeworkCodes}
                    onPick={(value) => onAttendance(c, [{ studentId: r.studentId, value }])}
                  />
                )}
              </EditorBox>
            }
          >
            {button}
          </Popover>
        );
      },
    };
  });
}
