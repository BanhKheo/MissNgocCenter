import { Flex } from 'antd';
import { SUBMISSION_STATUS_LABEL } from '@missngoc/core';
import type { ExamRow, SubmissionRow } from '../../api/types';

function StatTile({ label, value, tone }: { label: string; value: React.ReactNode; tone?: 'good' | 'warn' }) {
  return (
    <div className="stat-tile">
      <div className="label">{label}</div>
      <div className={`value${tone ? ` ${tone}` : ''}`}>{value}</div>
    </div>
  );
}

/** Các ô thống kê đầu trang chấm bài: số bài theo trạng thái, điểm trung bình, cao nhất / thấp nhất */
function statTiles(e: ExamRow, rows: SubmissionRow[], manual: boolean) {
  const c = e.counts;
  if (manual) {
    return [
      <StatTile key="none" label="Chưa có điểm" value={c.NO_IMAGE} />,
      <StatTile key="graded" label={SUBMISSION_STATUS_LABEL.GRADED} value={c.GRADED} tone="good" />,
      <StatTile key="absent" label={SUBMISSION_STATUS_LABEL.ABSENT} value={c.ABSENT} />,
    ];
  }
  const scores = rows.map((r) => r.score).filter((s): s is number => s !== null);
  const avg = scores.length ? (scores.reduce((a, b) => a + b, 0) / scores.length).toFixed(2) : '—';
  const range = scores.length ? `${Math.max(...scores)} / ${Math.min(...scores)}` : '—';
  const withImage = c.total - c.NO_IMAGE - c.ABSENT;
  return [
    <StatTile key="img" label="Có ảnh" value={`${withImage}/${c.total}`} />,
    <StatTile key="wait" label="Chờ chấm" value={c.UPLOADED + c.QUEUED} />,
    <StatTile key="run" label="Đang chấm" value={c.PROCESSING} />,
    <StatTile key="review" label={SUBMISSION_STATUS_LABEL.NEEDS_REVIEW} value={c.NEEDS_REVIEW} tone={c.NEEDS_REVIEW > 0 ? 'warn' : undefined} />,
    <StatTile key="graded" label={SUBMISSION_STATUS_LABEL.GRADED} value={c.GRADED} tone="good" />,
    ...(c.FAILED > 0 ? [<StatTile key="failed" label={SUBMISSION_STATUS_LABEL.FAILED} value={c.FAILED} tone="warn" />] : []),
    <StatTile key="absent" label={SUBMISSION_STATUS_LABEL.ABSENT} value={c.ABSENT} />,
    <StatTile key="avg" label="Điểm TB" value={avg} />,
    <StatTile key="range" label="Cao / thấp" value={range} />,
  ];
}

export function SubmissionStats({ exam, rows }: { exam: ExamRow; rows: SubmissionRow[] }) {
  return (
    <Flex wrap gap={12} className="mb-16">
      {statTiles(exam, rows, exam.gradingMode === 'MANUAL')}
    </Flex>
  );
}
