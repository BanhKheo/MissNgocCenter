import { CalendarOutlined, CameraOutlined, EditOutlined, FileExcelOutlined } from '@ant-design/icons';
import { useState, type ReactNode } from 'react';
import { greetingOf, TYPE_STEP } from '../utils/greeting';
import { TypedText } from './TypedText';

// Nhãn ngắn để xếp quanh quả cầu; câu hỏi đầy đủ mới là thứ gửi cho trợ lý
const SUGGESTIONS: { label: string; question: string; icon: ReactNode }[] = [
  { label: 'Tạo buổi học', question: 'Cách tạo các buổi học theo lịch của lớp?', icon: <CalendarOutlined aria-hidden /> },
  { label: 'Chấm bài', question: 'Chấm bài bằng ảnh làm từng bước thế nào?', icon: <CameraOutlined aria-hidden /> },
  { label: 'Câu điền từ', question: 'Câu điền từ có nhiều cách viết đúng thì nhập ra sao?', icon: <EditOutlined aria-hidden /> },
  { label: 'Xuất điểm', question: 'Cách xuất bảng điểm ra Excel?', icon: <FileExcelOutlined aria-hidden /> },
];

/** Quả cầu màu của Trợ lý AI. `small`: dùng cạnh chữ "Đang trả lời" */
export function AssistantOrb({ small }: { small?: boolean }) {
  return (
    <span className={small ? 'orb small' : 'orb'} aria-hidden>
      <span className="orb-ball">
        <span className="orb-cyan" />
        <span className="orb-blue" />
        <span className="orb-pink" />
        <span className="orb-light" />
      </span>
    </span>
  );
}

// Chữ bắt đầu chạy khi quả cầu và các viên gợi ý gần vào chỗ (animation ở .orb-stage, styles.css)
const TYPE_AT = 1100;

/** Màn hình chào khi chưa có câu hỏi nào: quả cầu nở ra, gợi ý bay ra xung quanh, rồi lời chào theo giờ chạy chữ */
export function AssistantWelcome({ fullName, disabled, onAsk }: { fullName?: string; disabled: boolean; onAsk: (question: string) => void }) {
  const [greeting] = useState(() => greetingOf(new Date().getHours(), fullName));
  return (
    <div className="chat-welcome">
      <div className="orb-stage">
        <AssistantOrb />
        {SUGGESTIONS.map((s, i) => (
          <button key={s.label} type="button" className={`orb-pill p${i}`} title={s.question} disabled={disabled} onClick={() => onAsk(s.question)}>
            {s.icon} {s.label}
          </button>
        ))}
      </div>
      <p className="chat-greeting">
        <TypedText text={greeting} delay={TYPE_AT} />
      </p>
      <h2 className="chat-question">
        <TypedText text="Mình giúp gì được cho bạn?" delay={TYPE_AT + (greeting.length + 4) * TYPE_STEP} />
      </h2>
    </div>
  );
}
