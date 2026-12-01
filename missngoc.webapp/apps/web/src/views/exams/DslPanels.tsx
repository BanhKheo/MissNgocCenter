import { PlayCircleOutlined } from '@ant-design/icons';
import { useQuery } from '@tanstack/react-query';
import { Alert, Button, Card, Empty, Flex, Segmented, Select, Statistic, Table, Tag } from 'antd';
import { useMemo, useState } from 'react';
import { get } from '../../api/client';
import { dslSimulate, type DslCompileResult, type DslDiagnostic, type DslOutputs, type DslSimulateResult } from '../../api/dsl';
import { pressable } from '../../utils/rowProps';

/** Các bảng kết quả bên cạnh ô mã nguồn ExamDSL: lỗi, tổng quan, đáp án, mô phỏng duyệt, JSON */

const PHASE: Record<string, string> = { lexical: 'từ vựng', syntax: 'cú pháp', semantic: 'ngữ nghĩa', optimize: 'tối ưu' };
const fmt = (x: number) => (Number.isInteger(x) ? String(x) : String(+x.toFixed(3)).replace('.', ','));

export function Problems({ diagnostics, onPick }: { diagnostics: DslDiagnostic[]; onPick: (d: DslDiagnostic) => void }) {
  if (diagnostics.length === 0) return <div className="text-success mt-8">Không có lỗi</div>;
  return (
    <div style={{ marginTop: 8, maxHeight: 180, overflow: 'auto' }}>
      {diagnostics.map((d, i) => (
        <div key={i} className="dsl-problem" {...pressable(() => onPick(d))}>
          <Tag color={d.severity === 'error' ? 'error' : 'warning'}>{d.code}</Tag>
          <span className="pos">
            {d.line}:{d.column}
          </span>
          <span>
            {d.message} <span className="muted">· pha {PHASE[d.phase] ?? d.phase}</span>
          </span>
        </div>
      ))}
    </div>
  );
}

const NeedValid = () => <Empty image={Empty.PRESENTED_IMAGE_SIMPLE} description="Sửa hết lỗi để xem phần này" />;

export function Overview({ result }: { result: DslCompileResult | null }) {
  const p = result?.preview;
  if (!p) return <NeedValid />;
  return (
    <div>
      <h2 className="panel-title">{p.title}</h2>
      <div className="muted">
        Bộ lựa chọn {p.options.split('').join(' ')} · {p.versions.map((v) => v || 'một mã đề chung').join(', ')}
      </div>
      <Flex gap={24} wrap style={{ margin: '12px 0' }}>
        <Statistic title="Số câu" value={p.questions} />
        <Statistic title="Mã đề" value={p.versions.length} />
        <Statistic title="Thang điểm" value={p.max} />
        <Statistic title="Luật duyệt" value={p.rules.length} />
      </Flex>
      {p.sections.length > 0 ? (
        <div className="scroll-x" role="region" aria-label="Các phần của đề" tabIndex={0}>
          <Table
            size="small"
            pagination={false}
            rowKey="name"
            dataSource={p.sections}
            columns={[
              { title: 'Phần', dataIndex: 'name' },
              { title: 'Loại câu', dataIndex: 'kind', render: (k: string) => (k === 'text' ? 'Điền từ' : 'Trắc nghiệm') },
              { title: 'Số câu', dataIndex: 'questions', align: 'right' },
              { title: 'Điểm/câu', dataIndex: 'perQuestion', align: 'right', render: fmt },
              { title: 'Tổng', dataIndex: 'points', align: 'right', render: fmt },
            ]}
            summary={() => (
              <Table.Summary.Row>
                <Table.Summary.Cell index={0}>
                  <b>Cộng</b>
                </Table.Summary.Cell>
                <Table.Summary.Cell index={1} />
                <Table.Summary.Cell index={2} align="right">
                  <b>{p.questions}</b>
                </Table.Summary.Cell>
                <Table.Summary.Cell index={3} />
                <Table.Summary.Cell index={4} align="right">
                  <b>{fmt(p.totalPoints)}</b>
                </Table.Summary.Cell>
              </Table.Summary.Row>
            )}
          />
        </div>
      ) : (
        <div className="muted">Không khai báo phần: chia đều thang điểm cho mọi câu.</div>
      )}
      <h3 className="panel-sub">Xếp loại trên bảng điểm (thang 10)</h3>
      <Flex gap={8} wrap>
        {p.bands.map((b, i) => (
          // Màu lấy từ file đề (dữ liệu), không phải màu giao diện
          <Tag key={b.label} style={{ background: b.fill, color: b.font, border: 0, fontWeight: 700, padding: '2px 10px' }}>
            {b.label} {i === p.bands.length - 1 ? '· còn lại' : `≥ ${fmt(b.min)}`}
          </Tag>
        ))}
      </Flex>
      <h3 className="panel-sub">Luật duyệt{p.defaultReview ? ' (mặc định, giống app hiện nay)' : ''}</h3>
      {p.rules.map((r, i) => (
        <Card key={i} size="small" className="dsl-rule" style={{ marginBottom: 6 }}>
          <b>{r.message ?? 'Cần duyệt'}</b> <Tag>{r.scope === 'answer' ? 'theo từng câu' : 'theo cả bài'}</Tag>
          <code>{r.when}</code>
        </Card>
      ))}
    </div>
  );
}

export function KeyGrid({ result }: { result: DslCompileResult | null }) {
  const keys = result?.outputs?.keys;
  const codes = useMemo(() => Object.keys(keys ?? {}), [keys]);
  const [code, setCode] = useState<string>('');
  if (!keys) return <NeedValid />;
  const current = codes.includes(code) ? code : codes[0];
  return (
    <div>
      {codes.length > 1 && (
        <Segmented
          className="mb-12"
          value={current}
          onChange={(v) => setCode(String(v))}
          options={codes.map((c) => ({ value: c, label: `Mã đề ${c}` }))}
        />
      )}
      <div className="dsl-qgrid">
        {keys[current].items.map((it) => (
          <div key={it.q} className={`dsl-q ${it.kind}`}>
            <div className="n">
              <span>Câu {it.q}</span>
              <span>{fmt(it.points)}đ</span>
            </div>
            <div className="a" title={it.correct.join(' / ')}>
              {it.correct.join(it.kind === 'text' ? ' / ' : ' hoặc ')}
            </div>
          </div>
        ))}
      </div>
      <div className="muted mt-8">
        Ô vàng là câu điền từ. Điểm từng câu do trình biên dịch tính từ các phần.
      </div>
    </div>
  );
}

export function Simulate({ examId, source, ok }: { examId: string; source: string | null; ok: boolean }) {
  const sheets = useQuery({
    queryKey: ['exams', examId, 'dsl', 'sheets'],
    queryFn: () => get<{ submissions: { studentName: string; raw: unknown }[] }>(`/exams/${examId}/dsl/sheets`),
  });
  const [res, setRes] = useState<DslSimulateResult | null>(null);
  const [busy, setBusy] = useState(false);
  const [err, setErr] = useState<string | null>(null);
  const count = sheets.data?.submissions.length ?? 0;

  const run = async () => {
    if (!source || !sheets.data) return;
    setBusy(true);
    setErr(null);
    try {
      setRes(await dslSimulate(source, sheets.data));
    } catch {
      setErr('Không chạy được mô phỏng. Kiểm tra trình biên dịch ExamDSL đang chạy.');
    } finally {
      setBusy(false);
    }
  };

  if (!ok) return <NeedValid />;
  if (count === 0) {
    return <Empty image={Empty.PRESENTED_IMAGE_SIMPLE} description="Bài này chưa có bài nào được AI đọc. Chụp và chấm vài bài rồi chạy mô phỏng." />;
  }
  const s = res?.summary;
  return (
    <div>
      <Flex gap={12} align="center" wrap className="mb-12">
        <Button type="primary" icon={<PlayCircleOutlined />} loading={busy} onClick={() => void run()}>
          Chạy trên {count} bài đã chấm
        </Button>
        <span className="muted">Chấm lại và chạy luật duyệt trong file, không ghi gì vào app.</span>
      </Flex>
      {err && <Alert type="error" showIcon title={err} />}
      {s && res && (
        <>
          <Flex gap={24} wrap className="mb-12">
            <Statistic title="Bài cần duyệt" value={`${s.needsReview}/${s.submissions}`} />
            <Statistic title="Tỉ lệ phải duyệt" value={s.needsReviewPercent} suffix="%" />
            <Statistic title="Điểm trung bình" value={s.averageScore ?? '—'} />
            <Statistic title="Câu không chắc lọt qua" value={s.uncertainNotFlagged} />
          </Flex>
          <Table
            size="small"
            pagination={false}
            rowKey="student"
            dataSource={res.results}
            columns={[
              {
                title: 'Học sinh',
                dataIndex: 'student',
                render: (name: string, r) => {
                  const why = new Map<string, number[]>();
                  for (const f of r.flags) why.set(f.rule, [...(why.get(f.rule) ?? []), ...(f.q ? [f.q] : [])]);
                  return (
                    <>
                      {name}
                      {why.size > 0 && (
                        <div className="muted" style={{ fontSize: 12 }}>
                          {[...why].map(([k, qs]) => k + (qs.length ? ` (câu ${qs.join(', ')})` : '')).join('; ')}
                        </div>
                      )}
                    </>
                  );
                },
              },
              { title: 'Điểm', dataIndex: 'score', align: 'right', render: (v: number | null) => (v === null ? '—' : fmt(v)) },
              { title: 'Xếp loại', dataIndex: 'band', render: (v: string | null) => v ?? '—' },
              {
                title: 'Trạng thái',
                dataIndex: 'status',
                render: (v: string) => (v === 'GRADED' ? <Tag color="success">Đã chấm</Tag> : <Tag color="warning">Cần duyệt</Tag>),
              },
            ]}
          />
        </>
      )}
    </div>
  );
}

export function JsonView({ outputs }: { outputs?: DslOutputs }) {
  const [target, setTarget] = useState<keyof DslOutputs>('keys');
  if (!outputs) return <NeedValid />;
  return (
    <div>
      <Select
        aria-label="Chọn phần JSON"
        style={{ width: '100%', marginBottom: 8 }}
        value={target}
        onChange={setTarget}
        options={[
          { value: 'exam', label: 'Thông tin bài · PATCH /exams/{id}' },
          { value: 'keys', label: 'Đáp án · PUT /exams/{id}/answer-keys/{mã}' },
          { value: 'report', label: 'Mẫu bảng điểm · PUT /report-templates/default' },
          { value: 'review', label: 'Luật duyệt (cây biểu thức)' },
        ]}
      />
      <pre className="dsl-json">{JSON.stringify(outputs[target], null, 2)}</pre>
    </div>
  );
}
