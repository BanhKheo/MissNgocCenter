import { useRef, type PointerEvent } from 'react';
import type { CropRect } from '../utils/image';

type Mode = 'move' | 'nw' | 'ne' | 'sw' | 'se';

const MIN_SIZE = 0.1;
const clamp = (v: number, lo: number, hi: number) => Math.min(hi, Math.max(lo, v));

/** Kéo cả khung hoặc một góc; dx, dy tính theo tỉ lệ ảnh. Khung không ra ngoài ảnh, không nhỏ hơn 10% */
export function applyDrag(mode: Mode, s: CropRect, dx: number, dy: number): CropRect {
  if (mode === 'move') return { ...s, x: clamp(s.x + dx, 0, 1 - s.w), y: clamp(s.y + dy, 0, 1 - s.h) };
  let left = s.x;
  let top = s.y;
  let right = s.x + s.w;
  let bottom = s.y + s.h;
  if (mode.includes('w')) left = clamp(left + dx, 0, right - MIN_SIZE);
  if (mode.includes('e')) right = clamp(right + dx, left + MIN_SIZE, 1);
  if (mode.includes('n')) top = clamp(top + dy, 0, bottom - MIN_SIZE);
  if (mode.includes('s')) bottom = clamp(bottom + dy, top + MIN_SIZE, 1);
  return { x: left, y: top, w: right - left, h: bottom - top };
}

/** Khung cắt ảnh: kéo 4 góc để chỉ giữ phần phiếu trả lời, kéo giữa khung để di chuyển */
export function CropBox({ src, value, onChange }: { src: string; value: CropRect; onChange: (r: CropRect) => void }) {
  const wrap = useRef<HTMLDivElement>(null);
  const drag = useRef<{ mode: Mode; x: number; y: number; start: CropRect } | null>(null);

  const onDown = (mode: Mode) => (e: PointerEvent<HTMLElement>) => {
    e.preventDefault();
    e.stopPropagation();
    e.currentTarget.setPointerCapture(e.pointerId);
    drag.current = { mode, x: e.clientX, y: e.clientY, start: value };
  };

  const onMove = (e: PointerEvent<HTMLDivElement>) => {
    const d = drag.current;
    const box = wrap.current?.getBoundingClientRect();
    if (!d || !box) return;
    onChange(applyDrag(d.mode, d.start, (e.clientX - d.x) / box.width, (e.clientY - d.y) / box.height));
  };

  const onUp = () => {
    drag.current = null;
  };

  return (
    <div ref={wrap} className="crop-wrap" onPointerMove={onMove} onPointerUp={onUp} onPointerCancel={onUp}>
      <img src={src} alt="Xem trước" draggable={false} />
      <div
        className="crop-box"
        style={{ left: `${value.x * 100}%`, top: `${value.y * 100}%`, width: `${value.w * 100}%`, height: `${value.h * 100}%` }}
        onPointerDown={onDown('move')}
      >
        {(['nw', 'ne', 'sw', 'se'] as const).map((h) => (
          <span key={h} className={`crop-handle ${h}`} onPointerDown={onDown(h)} />
        ))}
      </div>
    </div>
  );
}
