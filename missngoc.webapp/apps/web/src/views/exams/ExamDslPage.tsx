import { CodeOutlined, CopyOutlined, DownloadOutlined, SaveOutlined } from '@ant-design/icons';
import { useQuery, useQueryClient } from '@tanstack/react-query';
import { Alert, App, Button, Card, Checkbox, Col, Collapse, Empty, Flex, Input, Row, Space, Tabs, Tag } from 'antd';
import { useEffect, useRef, useState } from 'react';
import { useParams } from 'react-router-dom';
import { DEFAULT_VERSION_URL_PARAM, PMS, RoutePaths } from '@missngoc/core';
import { del, errorMessage, get, patch, put } from '../../api/client';
import { dslCompile, type DslCompileResult, type DslOutputs } from '../../api/dsl';
import { qk, useAnswerKeys, useExam } from '../../api/queries';
import { DslEditor, type DslEditorHandle } from '../../components/DslEditor';
import { PageHeader } from '../../components/PageHeader';
import { useUnsavedGuard } from '../../hooks/useUnsavedGuard';
import { useCan } from '../../store';
import { copyText } from '../../utils/clipboard';
import { JsonView, KeyGrid, Overview, Problems, Simulate } from './DslPanels';
import { buildDslPrompt, emptyExamSource, sourceFromApp } from './dslSource';

const dslKey = (examId: string) => ['exams', examId, 'dsl'] as const;

/**
 * Soạn đề và đáp án bằng ExamDSL: gõ là kiểm tra, xem trước, mô phỏng luật duyệt, rồi lưu vào bài kiểm tra.
 * Bài kiểm tra tạo ở trang lớp (tên, ngày, điểm tối đa, buổi học, loại bài); trang này chỉ soạn đề và đáp án cho bài đã có.
 */
export function ExamDslPage() {
  const { id = '' } = useParams();
  const { message, modal } = App.useApp();
  const queryClient = useQueryClient();
  const canTemplate = useCan(PMS.SYS_AD);
  const exam = useExam(id);
  const keys = useAnswerKeys(id, true);
  const saved = useQuery({
    queryKey: dslKey(id),
    queryFn: () => get<{ source: string | null }>(`/exams/${id}/dsl`),
  });
  const editor = useRef<DslEditorHandle>(null);

  const [source, setSource] = useState<string | null>(null);
  const [savedSource, setSavedSource] = useState<string | null>(null);
  // Nội dung lúc mở hoặc lúc lưu. Khác savedSource: mã dựng sẵn từ đáp án chưa lưu nhưng người dùng chưa sửa gì
  const [baseline, setBaseline] = useState<string | null>(null);
  useUnsavedGuard(source !== baseline);
  const [result, setResult] = useState<DslCompileResult | null>(null);
  const [serviceDown, setServiceDown] = useState(false);
  const [saving, setSaving] = useState(false);
  const [withReport, setWithReport] = useState(false);

  // Mở trang: lấy mã nguồn đã lưu; bài chưa từng soạn bằng ExamDSL thì dựng từ đáp án đang có
  useEffect(() => {
    if (source !== null) return;
    if (!saved.data || !exam.data || !keys.data) return;
    // Chưa có đáp án: file khởi đầu gọn để dán mã AI viết theo prompt
    const initial = saved.data.source ?? (keys.data.length ? sourceFromApp(exam.data, keys.data) : emptyExamSource(exam.data.title, exam.data.maxScore));
    setSource(initial);
    setBaseline(initial);
    setSavedSource(saved.data.source);
  }, [saved.data, exam.data, keys.data, source]);

  const prompt = exam.data ? buildDslPrompt(exam.data.title, exam.data.maxScore) : '';
  const copyPrompt = async () => {
    if (await copyText(prompt)) message.success('Đã sao chép prompt. Dán vào Gemini hoặc ChatGPT, gửi kèm file Word đề');
    else message.info('Không sao chép được, hãy chọn chữ trong ô rồi bấm Ctrl+C');
  };

  // Biên dịch lại sau mỗi lần ngừng gõ 300 ms
  useEffect(() => {
    if (source === null) return;
    const timer = setTimeout(() => {
      dslCompile(source)
        .then((r) => {
          setResult(r);
          setServiceDown(false);
        })
        .catch(() => setServiceDown(true));
    }, 300);
    return () => clearTimeout(timer);
  }, [source]);

  const diagnostics = result?.diagnostics ?? [];
  const errors = diagnostics.filter((d) => d.severity === 'error').length;
  const dirty = source !== null && source !== (savedSource ?? '');

  const save = async () => {
    if (source === null) return;
    const fresh = await dslCompile(source).catch(() => null);
    if (!fresh?.ok || !fresh.outputs) {
      message.error('Còn lỗi trong file đề, sửa xong mới lưu được');
      return;
    }
    const out = fresh.outputs;
    if (!exam.data) return;
    const newCodes = Object.keys(out.keys).map((c) => (c === DEFAULT_VERSION_URL_PARAM ? '' : c));
    const removed = (keys.data ?? []).map((k) => k.versionCode).filter((c) => !newCodes.includes(c));
    const graded = exam.data.counts.GRADED + exam.data.counts.NEEDS_REVIEW;
    const notes = [
      graded > 0 && `${graded} bài đã chấm sẽ được tính lại điểm theo đáp án mới (không gọi lại AI).`,
      removed.length > 0 && `Xoá đáp án các mã đề không còn trong file: ${removed.map((c) => c || 'mã chung').join(', ')}.`,
      withReport && 'Mẫu bảng điểm dùng chung của cả trung tâm sẽ đổi theo khối report.',
    ].filter(Boolean) as string[];
    const run = () => apply(out, removed);
    if (notes.length === 0) return run();
    modal.confirm({
      title: 'Lưu đề vào bài kiểm tra?',
      content: (
        <ul style={{ paddingLeft: 18, margin: 0 }}>
          {notes.map((n) => (
            <li key={n}>{n}</li>
          ))}
        </ul>
      ),
      okText: 'Lưu',
      onOk: run,
    });
  };

  const apply = async (out: DslOutputs, removed: string[]) => {
    setSaving(true);
    try {
      const { title, questionCount, options, maxScore, layoutHint } = out.exam;
      await patch(`/exams/${id}`, { title, questionCount, options, maxScore, layoutHint: layoutHint ?? null });
      for (const [code, body] of Object.entries(out.keys)) await put(`/exams/${id}/answer-keys/${code}`, body);
      for (const code of removed) await del(`/exams/${id}/answer-keys/${code || DEFAULT_VERSION_URL_PARAM}`);
      if (withReport) await put('/report-templates/default', { config: out.report });
      await put(`/exams/${id}/dsl`, { source });
      setSavedSource(source);
      setBaseline(source);
      await Promise.all(
        [qk.exam(id), qk.answerKeys(id), qk.submissions(id), qk.report(id), qk.reportTemplate, dslKey(id)].map((k) =>
          queryClient.invalidateQueries({ queryKey: k }),
        ),
      );
      message.success(`Đã lưu đề: ${questionCount} câu, ${Object.keys(out.keys).length} mã đề`);
    } catch (err) {
      message.error(errorMessage(err));
    } finally {
      setSaving(false);
    }
  };

  const download = () => {
    if (source === null) return;
    const a = document.createElement('a');
    a.href = URL.createObjectURL(new Blob([source], { type: 'text/plain;charset=utf-8' }));
    a.download = `${(exam.data?.title ?? result?.preview?.title ?? 'de-thi').replace(/[\\/:*?"<>|]+/g, '-')}.exam`;
    a.click();
    URL.revokeObjectURL(a.href);
  };

  if (exam.data?.gradingMode === 'MANUAL') {
    return <Alert type="info" showIcon title="Bài nhập điểm tay không có đáp án, không soạn bằng ExamDSL." />;
  }

  const status = !result ? (
    <Tag>Đang kiểm tra…</Tag>
  ) : errors ? (
    <Tag color="error">{errors} lỗi</Tag>
  ) : diagnostics.length ? (
    <Tag color="warning">Hợp lệ · {diagnostics.length} cảnh báo</Tag>
  ) : (
    <Tag color="success">Hợp lệ</Tag>
  );

  return (
    <div>
      <PageHeader
        back={{ label: exam.data?.title ?? 'Bài kiểm tra', to: RoutePaths.examDetail(id) }}
        title="Soạn đề bằng ExamDSL"
        tags={
          <>
            {status}
            {dirty && <Tag color="processing">Chưa lưu</Tag>}
          </>
        }
        subtitle={exam.data && `${exam.data.class.name} · số câu, các phần, đáp án, xếp loại và luật duyệt trong một file`}
        actions={
          <>
            {canTemplate && (
              <Checkbox checked={withReport} onChange={(e) => setWithReport(e.target.checked)}>
                Cập nhật cả mẫu bảng điểm
              </Checkbox>
            )}
            <Button icon={<DownloadOutlined />} onClick={download} disabled={source === null}>
              Tải file .exam
            </Button>
            <Button
              type="primary"
              icon={<SaveOutlined />}
              loading={saving}
              disabled={!result?.ok || serviceDown}
              onClick={() => void save()}
            >
              Lưu vào bài kiểm tra
            </Button>
          </>
        }
      />
      {serviceDown && (
        <Alert
          type="warning"
          showIcon
          className="mb-12"
          title="Chưa gọi được trình biên dịch ExamDSL"
          description="Máy dev: chạy npm run dev (hoặc npm run dsl:dev). Máy trung tâm: kiểm tra container dsl trong Docker Compose."
        />
      )}
      <Collapse
        size="small"
        className="mb-12"
        defaultActiveKey={keys.data && keys.data.length === 0 ? ['ai'] : []}
        items={[
          {
            key: 'ai',
            label: 'Soạn bằng AI (Gemini, ChatGPT): sao chép prompt, gửi kèm file Word đề, dán mã AI trả về vào ô Mã nguồn',
            children: (
              <>
                <Flex gap={8} wrap align="center" className="mb-8">
                  <Button icon={<CopyOutlined />} disabled={!prompt} onClick={() => void copyPrompt()}>
                    Sao chép prompt
                  </Button>
                  <span className="muted">Trình biên dịch dò lỗi ngay khi dán; sửa hết lỗi rồi bấm "Lưu vào bài kiểm tra".</span>
                </Flex>
                <Input.TextArea className="ai-prompt" readOnly rows={6} value={prompt} aria-label="Prompt mẫu ExamDSL" />
              </>
            ),
          },
        ]}
      />
      <Row gutter={[16, 16]}>
        <Col xs={24} xl={13}>
          <Card size="small" title={<Space><CodeOutlined />Mã nguồn</Space>}>
            {source === null ? (
              <Empty description="Đang tải…" />
            ) : (
              <DslEditor ref={editor} value={source} onChange={setSource} diagnostics={diagnostics} height="calc(100vh - 360px)" />
            )}
            <Problems diagnostics={diagnostics} onPick={(d) => editor.current?.goTo(d)} />
          </Card>
        </Col>
        <Col xs={24} xl={11}>
          <Card size="small">
            <Tabs
              items={[
                { key: 'overview', label: 'Tổng quan', children: <Overview result={result} /> },
                { key: 'keys', label: 'Đáp án', children: <KeyGrid result={result} /> },
                {
                  key: 'simulate',
                  label: 'Mô phỏng duyệt',
                  children: <Simulate examId={id} source={source} ok={!!result?.ok} />,
                },
                { key: 'json', label: 'JSON gửi app', children: <JsonView outputs={result?.outputs} /> },
              ]}
            />
          </Card>
        </Col>
      </Row>
    </div>
  );
}
