import { SendOutlined } from '@ant-design/icons';
import { useQueryClient } from '@tanstack/react-query';
import { Alert, Button, Drawer, Flex, Input, Spin } from 'antd';
import { useEffect, useRef, useState } from 'react';
import { errorMessage, post } from '../api/client';
import { qk, useAiStatus } from '../api/queries';
import { useIsMobile } from '../hooks/useIsMobile';
import { SparkIcon } from './SparkIcon';

interface Msg {
  role: 'user' | 'assistant';
  content: string;
}

const SUGGESTIONS = ['Cách tạo các buổi học theo lịch của lớp?', 'Chấm bài bằng ảnh làm từng bước thế nào?', 'Câu điền từ có nhiều cách viết đúng thì nhập ra sao?'];

/** Nút "Trợ lý AI" nổi ở góc dưới phải; bấm mở khung hỏi đáp về cách dùng hệ thống */
export function AssistantFab() {
  const status = useAiStatus();
  const queryClient = useQueryClient();
  const isMobile = useIsMobile();
  const [open, setOpen] = useState(false);
  const [messages, setMessages] = useState<Msg[]>([]);
  const [text, setText] = useState('');
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const endRef = useRef<HTMLDivElement>(null);

  useEffect(() => {
    endRef.current?.scrollIntoView({ block: 'end' });
  }, [messages, busy, open]);

  if (!status.data?.enabled) return null;
  const paused = status.data.paused;

  const send = async (question: string) => {
    const q = question.trim();
    if (!q || busy) return;
    const next: Msg[] = [...messages, { role: 'user', content: q }];
    setMessages(next);
    setText('');
    setError(null);
    setBusy(true);
    try {
      const res = await post<{ reply: string }>('/assistant/chat', { messages: next.slice(-20) });
      setMessages([...next, { role: 'assistant', content: res.reply }]);
    } catch (err) {
      setError(errorMessage(err));
      // Có thể vừa chạm ngân sách: lấy lại trạng thái
      void queryClient.invalidateQueries({ queryKey: qk.aiStatus });
    } finally {
      setBusy(false);
    }
  };

  return (
    <>
      <button type="button" className={`ai-fab${isMobile ? ' mobile' : ''}`} onClick={() => setOpen(true)} aria-label="Mở Trợ lý AI">
        <SparkIcon /> <span className="ai-fab-label">Trợ lý AI</span>
      </button>
      <Drawer
        open={open}
        onClose={() => setOpen(false)}
        size={isMobile ? '100%' : 440}
        title={
          <span>
            <SparkIcon /> Trợ lý AI
          </span>
        }
        styles={{ body: { display: 'flex', flexDirection: 'column', padding: 0 } }}
      >
        <div className="chat-scroll">
          {messages.length === 0 && (
            <div className="chat-empty">
              <p>Mình là trợ lý của Ms Ngoc. Hỏi mình cách dùng hệ thống nhé.</p>
              {SUGGESTIONS.map((s) => (
                <Button key={s} block className="chat-suggest" disabled={paused} onClick={() => send(s)}>
                  {s}
                </Button>
              ))}
            </div>
          )}
          {messages.map((m, i) => (
            <div key={i} className={`chat-msg ${m.role}`}>
              {m.content}
            </div>
          ))}
          {busy && (
            <div className="chat-msg assistant">
              <Spin size="small" /> Đang trả lời…
            </div>
          )}
          {error && <Alert type="error" showIcon title={error} />}
          <div ref={endRef} />
        </div>
        <div className="chat-input">
          {paused && <Alert type="warning" showIcon title="Trợ lý đã chạm ngân sách tháng này, tạm dừng đến đầu tháng sau." style={{ marginBottom: 8 }} />}
          <Flex gap={8} align="flex-end">
            <Input.TextArea
              autoSize={{ minRows: 1, maxRows: 4 }}
              maxLength={2000}
              placeholder="Nhập câu hỏi (Enter để gửi)"
              value={text}
              disabled={paused}
              onChange={(e) => setText(e.target.value)}
              onPressEnter={(e) => {
                if (!e.shiftKey) {
                  e.preventDefault();
                  void send(text);
                }
              }}
            />
            <Button type="primary" icon={<SendOutlined />} loading={busy} disabled={paused || !text.trim()} onClick={() => send(text)} aria-label="Gửi" />
          </Flex>
          {messages.length > 0 && (
            <Button type="link" size="small" style={{ padding: 0, marginTop: 4 }} onClick={() => { setMessages([]); setError(null); }}>
              Cuộc trò chuyện mới
            </Button>
          )}
        </div>
      </Drawer>
    </>
  );
}
