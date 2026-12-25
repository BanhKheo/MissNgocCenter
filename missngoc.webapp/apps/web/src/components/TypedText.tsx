import { useEffect, useState } from 'react';
import { useReducedMotion } from '../hooks/useReducedMotion';
import { TYPE_STEP } from '../utils/greeting';

/**
 * Chữ chạy từng ký tự, bắt đầu sau `delay` ms. Phần chưa gõ vẫn chiếm chỗ nên dòng chữ không xê dịch.
 * Trình đọc màn hình đọc cả câu ngay; người tắt hiệu ứng chuyển động thấy cả câu ngay.
 */
export function TypedText({ text, delay = 0 }: { text: string; delay?: number }) {
  const reduced = useReducedMotion();
  const chars = Array.from(text.normalize('NFC')); // chữ có dấu là một ký tự, không gõ rời dấu
  const total = chars.length;
  const [count, setCount] = useState(0);

  useEffect(() => {
    if (reduced) return;
    setCount(0);
    let typing: number | undefined;
    const start = window.setTimeout(() => {
      let n = 0;
      typing = window.setInterval(() => {
        n += 1;
        setCount(n);
        if (n >= total) window.clearInterval(typing);
      }, TYPE_STEP);
    }, delay);
    return () => {
      window.clearTimeout(start);
      window.clearInterval(typing);
    };
  }, [text, total, delay, reduced]);

  const shown = reduced ? total : count;
  return (
    <>
      <span className="sr-only">{text}</span>
      <span aria-hidden>
        <span className="type-done">{chars.slice(0, shown).join('')}</span>
        {shown > 0 && shown < total && <span className="type-caret" />}
        <span className="type-rest">{chars.slice(shown).join('')}</span>
      </span>
    </>
  );
}
