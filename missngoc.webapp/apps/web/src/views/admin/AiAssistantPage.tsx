import { AppstoreOutlined, TeamOutlined } from '@ant-design/icons';
import { useQueryClient } from '@tanstack/react-query';
import { Alert, App, Button, Card, Col, Flex, InputNumber, Row, Segmented, Switch, Table, Tabs, Tag } from 'antd';
import { useEffect, useState } from 'react';
import { errorMessage, post, put } from '../../api/client';
import { qk, useAiSettings, useAiUsage } from '../../api/queries';
import type { AiSettings, AiTestResult } from '../../api/types';
import { LOAD_FAILED_TEXT, QueryError } from '../../components/LoadError';
import { PageHeader } from '../../components/PageHeader';

/** 2,39 $ theo cách viết Việt Nam; số rất nhỏ ghi "< 0,01 $" */
export function formatUsd(n: number): string {
  if (n > 0 && n < 0.01) return '< 0,01 $';
  return `${n.toLocaleString('vi-VN', { minimumFractionDigits: 2, maximumFractionDigits: 2 })} $`;
}

/** Tháng hiện tại theo giờ Việt Nam, dạng "YYYY-MM", lùi `back` tháng */
function monthKey(back: number): string {
  const now = new Date(Date.now() + 7 * 3600 * 1000);
  const d = new Date(Date.UTC(now.getUTCFullYear(), now.getUTCMonth() - back, 1));
  return `${d.getUTCFullYear()}-${String(d.getUTCMonth() + 1).padStart(2, '0')}`;
}

const dmShort = (iso: string) => iso.slice(5).split('-').reverse().join('/');

function UsageTab() {
  const [which, setWhich] = useState<'this' | 'prev'>('this');
  const usage = useAiUsage(which === 'this' ? undefined : monthKey(1));
  const u = usage.data;
  const maxDay = Math.max(1, ...(u?.byDay ?? []).map((d) => d.costUsd));

  const state = !u ? null : !u.enabled ? <Tag>AI đang tắt</Tag> : u.paused ? <Tag color="red">Đã tạm dừng (chạm ngân sách)</Tag> : <Tag color="green">AI đang bật</Tag>;

  return (
    <div>
      <Flex justify="space-between" align="center" wrap gap={8} className="mb-16">
        <Segmented
          value={which}
          onChange={(v) => setWhich(v as 'this' | 'prev')}
          options={[
            { label: 'Tháng này', value: 'this' },
            { label: 'Tháng trước', value: 'prev' },
          ]}
        />
        {state}
      </Flex>

      <QueryError query={usage} what="số liệu dùng AI" />
      <Card loading={!u} styles={{ body: { padding: '16px 24px' } }} className={usage.isLoadingError ? 'hidden' : 'mb-16'}>
        {u && (
          <>
            <Flex justify="space-between" align="flex-end" gap={12}>
              <div>
                <div className="muted">{which === 'this' ? 'Đã dùng tháng này' : `Đã dùng tháng ${u.month}`}</div>
                <div className="ai-spent">
                  {formatUsd(u.spentUsd)} <span className="muted ai-budget">/ {u.budgetUsd > 0 ? formatUsd(u.budgetUsd) : 'không giới hạn'}</span>
                </div>
              </div>
              {u.percent !== null && <div className={`ai-percent${u.percent >= 100 ? ' over' : ''}`}>{u.percent}%</div>}
            </Flex>
            {u.percent !== null && (
              <div className="ai-bar" role="progressbar" aria-label="Ngân sách AI đã dùng" aria-valuenow={u.percent} aria-valuemin={0} aria-valuemax={100}>
                <div className="ai-bar-fill" style={{ width: `${u.percent}%` }} />
              </div>
            )}
            <div className="muted mt-8">
              Chạm ngân sách → AI tự tạm dừng đến ngày 1 tháng sau. Đặt thêm giới hạn chi tiêu ở trang quản lý của nhà cung cấp AI để chắc chắn không vượt. Chi phí là ước tính theo bảng giá.
            </div>
          </>
        )}
      </Card>

      <Row gutter={[16, 16]} className="mb-16">
        {[
          { label: 'Câu hỏi trợ lý AI', value: u?.chatQuestions },
          { label: 'Người đã dùng', value: u?.activeUsers },
          { label: 'Lỗi', value: u?.errors, danger: true },
        ].map((t) => (
          <Col key={t.label} xs={24} md={8}>
            <div className="ai-tile">
              <div className={`ai-tile-value${t.danger && (t.value ?? 0) > 0 ? ' danger' : ''}`}>{t.value ?? '—'}</div>
              <div className="muted">{t.label}</div>
            </div>
          </Col>
        ))}
      </Row>

      <Row gutter={[16, 16]}>
        <Col xs={24} lg={12}>
          <Card title={<><TeamOutlined /> Theo nhân sự</>} styles={{ body: { padding: 8 } }}>
            <Table
              size="small"
              rowKey={(r) => r.userId ?? 'system'}
              loading={usage.isLoading}
              pagination={false}
              dataSource={u?.byUser ?? []}
              locale={{ emptyText: usage.isLoadingError ? LOAD_FAILED_TEXT : 'Chưa có lượt dùng' }}
              columns={[
                { title: 'Nhân sự', dataIndex: 'fullName', render: (v: string) => <b>{v}</b> },
                { title: 'Câu hỏi', dataIndex: 'questions', align: 'right', width: 90 },
                { title: 'Chi phí', dataIndex: 'costUsd', align: 'right', width: 110, render: (v: number) => formatUsd(v) },
              ]}
            />
          </Card>
        </Col>
        <Col xs={24} lg={12}>
          <Card title={<><AppstoreOutlined /> Theo tính năng</>} styles={{ body: { padding: 8 } }}>
            <Table
              size="small"
              rowKey="feature"
              loading={usage.isLoading}
              pagination={false}
              dataSource={u?.byFeature ?? []}
              locale={{ emptyText: usage.isLoadingError ? LOAD_FAILED_TEXT : 'Chưa có lượt dùng' }}
              columns={[
                { title: 'Tính năng', dataIndex: 'label', render: (v: string) => <b>{v}</b> },
                { title: 'Lượt', dataIndex: 'calls', align: 'right', width: 70 },
                { title: 'Lỗi', dataIndex: 'errors', align: 'right', width: 60, render: (v: number) => (v > 0 ? <span className="text-danger">{v}</span> : '—') },
                { title: 'Chi phí', dataIndex: 'costUsd', align: 'right', width: 110, render: (v: number) => formatUsd(v) },
              ]}
            />
            <div className="ai-days">
              <b>Theo ngày</b>
              {(u?.byDay ?? []).length === 0 && <div className="muted">{usage.isLoadingError ? LOAD_FAILED_TEXT : 'Chưa có lượt dùng'}</div>}
              {(u?.byDay ?? []).map((d) => (
                <div key={d.date} className="ai-day">
                  <span className="muted ai-day-date">{dmShort(d.date)}</span>
                  <span className="ai-day-bar">
                    <span style={{ width: `${Math.max(2, (d.costUsd / maxDay) * 100)}%` }} />
                  </span>
                  <span className="muted ai-day-val">
                    {d.calls} lượt · {formatUsd(d.costUsd)}
                  </span>
                </div>
              ))}
            </div>
          </Card>
        </Col>
      </Row>
    </div>
  );
}

const ENGINE_LABEL: Record<string, string> = { claude: 'Claude (Anthropic)', gemini: 'Gemini (Google)', mock: 'Chế độ thử (chưa nối AI thật)' };

function SettingsTab() {
  const { message } = App.useApp();
  const queryClient = useQueryClient();
  const settings = useAiSettings();
  const [enabled, setEnabled] = useState(true);
  const [budget, setBudget] = useState<number | null>(5);
  const [saving, setSaving] = useState(false);
  const [testing, setTesting] = useState(false);
  const [result, setResult] = useState<AiTestResult | null>(null);
  const s = settings.data;

  useEffect(() => {
    if (!s) return;
    setEnabled(s.enabled);
    setBudget(s.monthlyBudgetUsd);
  }, [s]);

  const dirty = !!s && (enabled !== s.enabled || (budget ?? 0) !== s.monthlyBudgetUsd);

  const save = async () => {
    setSaving(true);
    try {
      await put<AiSettings>('/ai/settings', { enabled, monthlyBudgetUsd: budget ?? 0 });
      message.success('Đã lưu cài đặt');
      void queryClient.invalidateQueries({ queryKey: ['ai'] });
    } catch (err) {
      message.error(errorMessage(err));
    } finally {
      setSaving(false);
    }
  };

  const test = async () => {
    setTesting(true);
    setResult(null);
    try {
      setResult(await post<AiTestResult>('/ai/test'));
      void queryClient.invalidateQueries({ queryKey: qk.aiUsage() });
    } catch (err) {
      setResult({ ok: false, engine: s?.assistantEngine ?? '', model: null, mock: false, error: errorMessage(err) });
    } finally {
      setTesting(false);
    }
  };

  return (
    <div style={{ maxWidth: 720 }}>
      <QueryError query={settings} what="cài đặt AI" />
      <Card loading={!s} styles={{ body: { padding: 24 } }} className={settings.isLoadingError ? 'hidden' : undefined}>
        <Flex justify="space-between" align="center" gap={16} className="mb-20">
          <div>
            <b>Bật trợ lý AI</b>
            <div className="muted">Tắt thì nút Trợ lý AI ẩn khỏi mọi trang và chấm bài bằng ảnh dừng lại.</div>
          </div>
          <Switch checked={enabled} onChange={setEnabled} aria-label="Bật trợ lý AI" />
        </Flex>
        <div className="mb-20">
          <b>Ngân sách mỗi tháng (USD)</b>
          <div className="muted mb-8">
            Chạm ngân sách thì AI tự tạm dừng đến ngày 1 tháng sau. Nhập 0 nếu không giới hạn.
          </div>
          <InputNumber aria-label="Ngân sách mỗi tháng (USD)" min={0} max={10000} step={1} precision={2} value={budget} onChange={setBudget} suffix="$" style={{ width: 180 }} />
        </div>
        <Button type="primary" loading={saving} disabled={!dirty} onClick={save}>
          Lưu cài đặt
        </Button>
      </Card>

      <Card title="Kết nối AI" loading={!s} className="mt-16" styles={{ body: { padding: 24 } }}>
        <p style={{ marginTop: 0 }}>
          Chấm bài bằng ảnh dùng: <b>{ENGINE_LABEL[s?.gradingEngine ?? ''] ?? s?.gradingEngine}</b>
          <br />
          Trợ lý hỏi đáp dùng: <b>{ENGINE_LABEL[s?.assistantEngine ?? ''] ?? s?.assistantEngine}</b>
        </p>
        <p className="muted">Khoá API và engine cấu hình trong file .env của máy chủ (ANTHROPIC_API_KEY, GEMINI_API_KEY, GRADING_ENGINE), không nhập trên web để không lộ khoá.</p>
        <Button loading={testing} onClick={test}>
          Kiểm tra kết nối
        </Button>
        {result && (
          <Alert
            className="mt-12"
            showIcon
            type={result.ok ? (result.mock ? 'warning' : 'success') : 'error'}
            title={
              result.ok
                ? result.mock
                  ? 'Đang ở chế độ thử, chưa có khoá API nên chưa gọi AI thật'
                  : `Kết nối tốt (${result.model})`
                : `Không kết nối được: ${result.error ?? 'lỗi không rõ'}`
            }
          />
        )}
      </Card>
    </div>
  );
}

/** Quản trị Trợ lý AI: theo dõi lượt dùng, chi phí so với ngân sách, và cài đặt */
export function AiAssistantPage() {
  return (
    <div>
      <PageHeader title="Trợ lý AI" subtitle="Theo dõi lượt dùng AI và chi phí của trung tâm, đặt ngân sách mỗi tháng." />
      <Card styles={{ body: { padding: '0 24px 24px' } }}>
        <Tabs
          items={[
            { key: 'usage', label: 'Sử dụng & chi phí', children: <UsageTab /> },
            { key: 'settings', label: 'Cài đặt', children: <SettingsTab /> },
          ]}
        />
      </Card>
    </div>
  );
}
