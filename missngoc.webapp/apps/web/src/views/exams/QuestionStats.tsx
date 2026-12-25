import { Progress, Table } from 'antd';
import { useStats } from '../../api/queries';

/** Thống kê câu sai: câu nhiều học sinh sai nhất xếp trước. Chỉ tính bài đã chấm. */
export function QuestionStats({ examId, enabled }: { examId: string; enabled: boolean }) {
  const stats = useStats(examId, enabled);
  const versions = stats.data ?? [];
  return (
    <>
      {versions.map((v) => (
        <div key={v.versionCode} className="mb-16">
          {versions.length > 1 && (
            <h2 className="panel-title">
              {v.versionCode ? `Mã đề ${v.versionCode}` : 'Mã đề chung'} · {v.submissions} bài
            </h2>
          )}
          <Table
            rowKey="q"
            loading={stats.isLoading}
            pagination={{ pageSize: 20, hideOnSinglePage: true, showSizeChanger: false }}
            scroll={{ x: true }}
            dataSource={[...v.questions].sort((a, b) => (a.correctRate ?? 1) - (b.correctRate ?? 1))}
            columns={[
              { title: 'Câu', dataIndex: 'q', width: 70, render: (q: number) => <b>{q}</b> },
              { title: 'Đáp án', dataIndex: 'correct', width: 200, render: (c: string[]) => c.slice(0, 3).join(' / ') + (c.length > 3 ? ' …' : '') },
              {
                title: 'Đúng / đã làm',
                key: 'ratio',
                width: 130,
                render: (_: unknown, r: (typeof v.questions)[number]) => (r.correctRate === null ? '—' : `${Math.round(r.correctRate * r.answered)}/${r.answered}`),
              },
              {
                title: '% đúng',
                dataIndex: 'correctRate',
                width: 260,
                render: (r: number | null) =>
                  r === null ? '—' : <Progress percent={Math.round(r * 100)} size="small" status={r < 0.5 ? 'exception' : 'normal'} />,
              },
              {
                title: 'Sai nhiều nhất',
                dataIndex: 'topWrong',
                render: (t: { choice: string; count: number } | null) => (t ? `${t.choice} (${t.count} bài)` : ''),
              },
            ]}
          />
        </div>
      ))}
      {!stats.isLoading && versions.length === 0 && <p className="muted">Chưa có bài nào được chấm.</p>}
      <p className="muted">Sắp xếp từ câu nhiều học sinh sai nhất. Chỉ tính bài đã chấm.</p>
    </>
  );
}
