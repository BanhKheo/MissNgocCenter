import { CheckOutlined, CopyOutlined, FileExcelOutlined, UploadOutlined } from '@ant-design/icons';
import { App, Alert, Button, Collapse, Flex, Input, Modal, Popconfirm, Space, Table, Tag, Upload } from 'antd';
import { useEffect, useRef, useState } from 'react';
import { downloadBlob, errorMessage, get, post, saveBlob, upload } from '../../api/client';
import type { AiAnswerPreview, ExamPart, ExamRow } from '../../api/types';
import { useIsMobile } from '../../hooks/useIsMobile';

const KIND_LABEL = { choice: 'Trắc nghiệm', text: 'Điền từ' } as const;

/** Xem trước kết quả AI trả về: lỗi, cảnh báo, cấu trúc đề và đáp án để dò lại trước khi lưu */
function Preview({ exam, preview }: { exam: ExamRow; preview: AiAnswerPreview }) {
  const r = preview.result;
  const first = r.keys[0];
  const notes = (p: ExamPart) =>
    [p.readAt && `Đọc đáp án ở: ${p.readAt}`, p.ignoreAccents && 'Chấp nhận không dấu', p.boxWins && 'Lấy bảng ô làm chuẩn'].filter(Boolean).join(' · ');
  return (
    <div className="ai-preview">
      {r.errors.length > 0 && (
        <Alert
          type="error"
          showIcon
          style={{ marginBottom: 12 }}
          title="Chưa lưu được, cần sửa trong file / bảng rồi đọc lại"
          description={
            <ul style={{ margin: 0, paddingLeft: 18 }}>
              {r.errors.map((e) => (
                <li key={e}>{e}</li>
              ))}
            </ul>
          }
        />
      )}
      {r.warnings.length > 0 && (
        <Alert
          type="warning"
          showIcon
          style={{ marginBottom: 12 }}
          title="Lưu ý"
          description={
            <ul style={{ margin: 0, paddingLeft: 18 }}>
              {r.warnings.map((e) => (
                <li key={e}>{e}</li>
              ))}
            </ul>
          }
        />
      )}
      {r.parts.length > 0 && (
        <>
          <Space wrap size={[8, 8]} style={{ marginBottom: 12 }}>
            <Tag>Điểm tối đa {r.info.maxScore}</Tag>
            <Tag>{r.info.pages} trang ảnh / học sinh</Tag>
            <Tag>{r.info.sheetType}</Tag>
            <Tag>Lựa chọn {r.info.options}</Tag>
            <Tag color="blue">{r.questionCount} câu</Tag>
            <Tag color="blue">{r.keys.length > 1 ? `${r.keys.length} mã đề` : 'Mã đề chung'}</Tag>
            {exam.questionCount !== r.questionCount && <Tag color="gold">Số câu đổi từ {exam.questionCount} thành {r.questionCount}</Tag>}
          </Space>
          <Table<ExamPart>
            size="small"
            rowKey={(p) => `${p.name}-${p.from}`}
            pagination={false}
            scroll={{ x: true }}
            dataSource={r.parts}
            columns={[
              { title: 'Phần', dataIndex: 'name', render: (v: string) => <b className="nowrap">{v}</b> },
              { title: 'Loại', dataIndex: 'kind', render: (v: ExamPart['kind']) => <span className="nowrap">{KIND_LABEL[v]}</span> },
              { title: 'Câu trên giấy', key: 'paper', render: (_: unknown, p: ExamPart) => `${p.from}–${p.to}` },
              { title: 'Câu hệ thống', key: 'sys', render: (_: unknown, p: ExamPart) => `${p.firstQ}–${p.lastQ}` },
              { title: 'Điểm phần', dataIndex: 'points' },
              { title: 'Ghi chú', key: 'notes', render: (_: unknown, p: ExamPart) => notes(p) || <span className="muted">—</span> },
            ]}
          />
        </>
      )}
      {first && (
        <Collapse
          style={{ marginTop: 12 }}
          items={r.keys.map((k) => ({
            key: k.versionCode || '_',
            label: `Đáp án ${k.versionCode ? `mã đề ${k.versionCode}` : 'mã đề chung'} (${k.items.length} câu) — dò lại với đáp án giấy`,
            children: (
              <div className="key-preview">
                {k.items.map((it) => (
                  <span key={it.q}>
                    {it.q}-{it.kind === 'text' ? `[${it.correct.slice(0, 3).join('/')}${it.correct.length > 3 ? '…' : ''}]` : it.correct.join('/')}
                  </span>
                ))}
              </div>
            ),
          }))}
        />
      )}
    </div>
  );
}

/**
 * Soạn đáp án bằng AI (Gemini, ChatGPT): tải Excel mẫu, gửi AI kèm prompt và đề, rồi nhập kết quả AI trả về
 * (file Excel hoặc các bảng dán vào). Luôn xem trước và dò lại trước khi lưu.
 */
export function AiAnswerModal({ open, exam, onClose, onSaved }: { open: boolean; exam: ExamRow; onClose: () => void; onSaved: () => void }) {
  const { message } = App.useApp();
  const isMobile = useIsMobile();
  const promptRef = useRef<{ resizableTextArea?: { textArea: HTMLTextAreaElement } } | null>(null);
  const [prompt, setPrompt] = useState('');
  const [text, setText] = useState('');
  const [preview, setPreview] = useState<AiAnswerPreview | null>(null);
  const [busy, setBusy] = useState<'template' | 'parse' | 'apply' | null>(null);
  const base = `/exams/${exam.id}/ai-answer`;

  useEffect(() => {
    if (!open) return;
    setPreview(null);
    setText('');
    get<{ prompt: string }>(`${base}/prompt`)
      .then((r) => setPrompt(r.prompt))
      .catch((err) => message.error(errorMessage(err)));
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [open, exam.id]);

  const downloadTemplate = async () => {
    setBusy('template');
    try {
      const { blob, fileName } = await downloadBlob(`${base}/template`);
      saveBlob(blob, fileName ?? 'Mau dap an AI.xlsx');
    } catch (err) {
      message.error(errorMessage(err));
    } finally {
      setBusy(null);
    }
  };

  const copyPrompt = async () => {
    try {
      await navigator.clipboard.writeText(prompt);
      message.success('Đã sao chép prompt. Dán vào Gemini hoặc ChatGPT');
    } catch {
      // Trình duyệt chặn clipboard (http, không có quyền): chọn sẵn chữ để người dùng bấm Ctrl+C
      promptRef.current?.resizableTextArea?.textArea.select();
      message.info('Đã chọn sẵn prompt, bấm Ctrl+C để sao chép');
    }
  };

  const readFile = async (file: File) => {
    setBusy('parse');
    try {
      setPreview(await upload<AiAnswerPreview>(`${base}/parse`, file, file.name));
    } catch (err) {
      setPreview(null);
      message.error(errorMessage(err));
    } finally {
      setBusy(null);
    }
  };

  const readText = async () => {
    setBusy('parse');
    try {
      setPreview(await post<AiAnswerPreview>(`${base}/parse`, { text }));
    } catch (err) {
      setPreview(null);
      message.error(errorMessage(err));
    } finally {
      setBusy(null);
    }
  };

  const apply = async () => {
    if (!preview) return;
    setBusy('apply');
    try {
      const res = await post<{ rescored: number; needRegrade: number; warnings: string[] }>(`${base}/apply`, { tables: preview.tables });
      if (res.needRegrade) message.warning(`Đã lưu đáp án. Có câu đổi loại nên ${res.needRegrade} bài cần chấm lại: bấm Chấm bài mới`, 8);
      else message.success(res.rescored ? `Đã lưu đáp án và chấm lại ${res.rescored} bài` : 'Đã lưu đáp án');
      onSaved();
      onClose();
    } catch (err) {
      message.error(errorMessage(err));
    } finally {
      setBusy(null);
    }
  };

  const graded = exam.counts.GRADED + exam.counts.NEEDS_REVIEW;
  const canApply = !!preview && preview.result.errors.length === 0;

  return (
    <Modal
      open={open}
      onCancel={onClose}
      width={isMobile ? '100%' : 900}
      title="Soạn đáp án bằng AI (Gemini, ChatGPT)"
      destroyOnHidden
      styles={{ body: { maxHeight: '72vh', overflowY: 'auto', paddingRight: 8 } }}
      footer={
        <Button type="link" onClick={onClose}>
          Đóng
        </Button>
      }
    >
      <ol className="ai-steps">
        <li>
          <Flex gap={12} wrap align="center">
            <span>
              <b>Tải Excel mẫu</b> — có sẵn sheet Thông tin (tên bài, thang điểm), Cấu trúc, Đáp án.
            </span>
            <Button icon={<FileExcelOutlined />} loading={busy === 'template'} onClick={downloadTemplate}>
              Tải Excel mẫu
            </Button>
          </Flex>
        </li>
        <li>
          <Flex gap={12} wrap align="center">
            <span>
              <b>Sao chép prompt mẫu</b>, mở Gemini hoặc ChatGPT, dán prompt và gửi kèm <b>Excel mẫu + file Word đề kiểm tra</b> (có phần đáp án).
            </span>
            <Button icon={<CopyOutlined />} disabled={!prompt} onClick={copyPrompt}>
              Sao chép prompt
            </Button>
          </Flex>
          <Input.TextArea ref={promptRef as never} className="ai-prompt" readOnly rows={6} value={prompt} aria-label="Prompt mẫu" style={{ marginTop: 10 }} />
        </li>
        <li>
          <span>
            <b>Nhập kết quả AI trả về</b> — file Excel AI tạo, hoặc copy các bảng trong câu trả lời của AI (hay từ Excel / Google Sheets) rồi dán vào ô dưới.
          </span>
          <div style={{ margin: '10px 0' }}>
            <Upload
              accept=".xlsx"
              maxCount={1}
              showUploadList={false}
              beforeUpload={(file) => {
                void readFile(file);
                return false;
              }}
            >
              <Button type="primary" icon={<UploadOutlined />} loading={busy === 'parse'}>
                Chọn file Excel AI trả về
              </Button>
            </Upload>
          </div>
          <Input.TextArea
            rows={6}
            className="ai-prompt"
            value={text}
            onChange={(e) => setText(e.target.value)}
            aria-label="Dán các bảng AI trả về"
            placeholder="Dán bảng Cấu trúc và bảng Đáp án vào đây (dạng | Phần | Loại | … | hoặc copy từ Excel)"
          />
          <Button style={{ marginTop: 10 }} icon={<CheckOutlined />} disabled={!text.trim()} loading={busy === 'parse'} onClick={readText}>
            Đọc bảng đã dán
          </Button>
        </li>
      </ol>

      {preview && (
        <div className="ai-result">
          <h4 style={{ margin: '4px 0 12px' }}>Kết quả đọc được</h4>
          <Preview exam={exam} preview={preview} />
          <Flex gap={8} justify="flex-end" wrap style={{ marginTop: 16 }}>
            <Button onClick={() => setPreview(null)}>Bỏ kết quả này</Button>
            <Popconfirm
              disabled={!canApply || graded === 0}
              title={`Thay đáp án hiện tại và chấm lại ${graded} bài đã chấm?`}
              description="Điểm tính lại ngay, không gọi AI. Câu đổi loại (trắc nghiệm ↔ điền từ) thì phải bấm Chấm bài mới."
              okText="Lưu đáp án"
              cancelText="Huỷ"
              onConfirm={apply}
            >
              <Button type="primary" disabled={!canApply} loading={busy === 'apply'} onClick={graded === 0 ? apply : undefined}>
                Lưu đáp án
              </Button>
            </Popconfirm>
          </Flex>
        </div>
      )}
    </Modal>
  );
}
