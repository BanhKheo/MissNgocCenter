import type { CSSProperties } from 'react';
import { filledBubbles } from '../utils/bubbles';

/** Tiến độ dạng hàng ô tròn như phiếu trả lời. Luôn đi kèm số bằng chữ nên ẩn với trình đọc màn hình */
export function BubbleMeter({ value, total, count = 10 }: { value: number; total: number; count?: number }) {
  const on = filledBubbles(value, total, count);
  return (
    <span className="bubbles" aria-hidden>
      {Array.from({ length: count }, (_, i) => (
        <span key={i} className={i < on ? 'bubble on' : 'bubble'} style={{ '--i': i } as CSSProperties} />
      ))}
    </span>
  );
}
