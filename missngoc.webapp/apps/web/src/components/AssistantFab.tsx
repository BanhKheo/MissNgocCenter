import { ArrowUpOutlined, PlusOutlined } from '@ant-design/icons';
import { useQueryClient } from '@tanstack/react-query';
import { Alert, Button, Drawer, Input } from 'antd';
import { useEffect, useRef, useState } from 'react';
import { errorMessage, post } from '../api/client';
import { qk, useAiStatus } from '../api/queries';
import { useIsMobile } from '../hooks/useIsMobile';
import { selectProfile, useAppSelector } from '../store';
import { AssistantOrb, AssistantWelcome } from './AssistantWelcome';
import { SparkIcon } from './SparkIcon';

interface Msg {
  role: 'user' | 'assistant';
  content: string;
}

/** Nút "Trợ lý AI" nổi ở góc dưới phải; bấm mở khung hỏi đáp về cách dùng hệ thống */
export function AssistantFab() {
  const status = useAiStatus();
  const profile = useAppSelector(selectProfile);
  const queryClient = useQueryClient();
  const isMobile = useIsMobile();
  const [open, setOpen] = useState(false);
  const [openings, setOpenings] = useState(0);
  const [messages, setMessages] = useState<Msg[]>([]);
  const [text, setText] = useState('');
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const endRef = useRef<HTMLDivElement>(null);

  useEffect(() => {
    if (messages.length > 0) endRef.current?.scrollIntoView({ block: 'end' });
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

  const show = () => {
    setOpenings((n) => n + 1);
    setOpen(true);
  };

  const reset = () => {
    setMessages([]);
    setError(null);
  };

  return (
    <>
      <button type="button" className={`ai-fab${isMobile ? ' mobile' : ''}`} onClick={show} aria-label="Mở Trợ lý AI">
        <SparkIcon /> <span className="ai-fab-label">Trợ lý AI</span>
      </button>
      <Drawer
        open={open}
        onClose={() => setOpen(false)}
        size={isMobile ? '100%' : 440}
        rootClassName="chat-drawer"
        title="Trợ lý AI"
        extra={
          messages.length > 0 && (
            <Button type="text" icon={<PlusOutlined />} disabled={busy} onClick={reset}>
              Trò chuyện mới
            </Button>
          )
        }
        styles={{ body: { display: 'flex', flexDirection: 'column', padding: 0 } }}
      >
        <div className="chat-scroll">
          {/* Đổi key mỗi lần mở để màn hình chào chạy lại từ đầu (Drawer giữ nội dung khi đóng) */}
          {messages.length === 0 && <AssistantWelcome key={openings} fullName={profile?.fullName} disabled={paused} onAsk={(q) => void send(q)} />}
          <div className="chat-log" role="log" aria-label="Cuộc trò chuyện với Trợ lý AI">
            {messages.map((m, i) => (
              <div key={i} className={`chat-msg ${m.role}`}>
                {m.content}
              </div>
            ))}
            {busy && (
              <div className="chat-msg assistant waiting">
                <AssistantOrb small /> Đang trả lời…
              </div>
            )}
          </div>
          {error && <Alert type="error" showIcon title={error} />}
          <div ref={endRef} />
        </div>
        <div className="chat-input">
          {paused && <Alert type="warning" showIcon title="Trợ lý đã chạm ngân sách tháng này, tạm dừng đến đầu tháng sau." className="mb-8" />}
          <div className="chat-box">
            <Input.TextArea
              variant="borderless"
              autoSize={{ minRows: 1, maxRows: 4 }}
              maxLength={2000}
              placeholder="Nhập câu hỏi"
              aria-label="Câu hỏi cho Trợ lý AI"
              value={text}
              disabled={paused}
              onChange={(e) => setText(e.target.value)}
              onPressEnter={(e) => {
                // Đang gõ dấu tiếng Việt (bộ gõ chưa chốt chữ) thì Enter chưa phải là gửi
                if (!e.shiftKey && !e.nativeEvent.isComposing) {
                  e.preventDefault();
                  void send(text);
                }
              }}
            />
            <Button type="primary" shape="circle" icon={<ArrowUpOutlined />} loading={busy} disabled={paused || !text.trim()} onClick={() => send(text)} aria-label="Gửi" />
          </div>
        </div>
      </Drawer>
    </>
  );
}
