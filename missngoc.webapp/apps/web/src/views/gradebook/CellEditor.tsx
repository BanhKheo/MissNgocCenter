import { Button, Flex, InputNumber, Space, Tooltip } from 'antd';
import { useEffect, useRef, useState, type KeyboardEvent, type ReactNode } from 'react';
import type { GbCell } from '../../api/types';

/** Khung trong hộp nổi của một ô: nhận focus khi mở, Tab xoay vòng bên trong, Esc đóng */
export function EditorBox({ label, onClose, children }: { label: string; onClose: () => void; children: ReactNode }) {
  const ref = useRef<HTMLDivElement>(null);

  // antd gắn hộp nổi vào trang sau khi vẽ xong: chờ một khung hình mới focus được
  useEffect(() => {
    const frame = requestAnimationFrame(() => {
      const box = ref.current;
      (box?.querySelector<HTMLElement>('input, [aria-pressed="true"]') ?? box?.querySelector<HTMLElement>('button'))?.focus({ preventScroll: true });
    });
    return () => cancelAnimationFrame(frame);
  }, []);

  const onKeyDown = (e: KeyboardEvent) => {
    if (e.key === 'Escape') {
      e.stopPropagation();
      onClose();
    }
    if (e.key !== 'Tab') return;
    const items = Array.from(ref.current?.querySelectorAll<HTMLElement>('input, button:not([tabindex="-1"])') ?? []);
    const edge = e.shiftKey ? items[0] : items[items.length - 1];
    if (document.activeElement !== edge) return;
    e.preventDefault();
    (e.shiftKey ? items[items.length - 1] : items[0])?.focus();
  };

  return (
    <div ref={ref} className="gb-editor" role="dialog" aria-label={label} onKeyDown={onKeyDown}>
      {children}
    </div>
  );
}

/** Chọn mã điểm danh hoặc bài tập */
export function CodePicker({
  value,
  codes,
  onPick,
}: {
  value: string | null;
  codes: { code: string; label: string }[];
  onPick: (code: string | null) => void;
}) {
  return (
    <Space orientation="vertical" size={8}>
      <Space size={6} wrap>
        {codes.map((c) => (
          <Tooltip key={c.code} title={c.label}>
            <Button size="large" type={c.code === value ? 'primary' : 'default'} aria-pressed={c.code === value} aria-label={`${c.code}: ${c.label}`} onClick={() => onPick(c.code)}>
              {c.code}
            </Button>
          </Tooltip>
        ))}
      </Space>
      {value && (
        <Button size="small" danger onClick={() => onPick(null)}>
          Xoá
        </Button>
      )}
    </Space>
  );
}

/** Ô nhập điểm tay: số, Vắng, Xoá */
export function ScoreEditor({ cell, max, onSave }: { cell: GbCell; max: number; onSave: (score: number | null, absent?: boolean) => void }) {
  const [v, setV] = useState<number | null>(typeof cell.value === 'number' ? cell.value : null);
  return (
    <Space orientation="vertical" size={8} style={{ width: 200 }}>
      <Space.Compact className="w-full">
        <InputNumber aria-label={`Điểm, từ 0 đến ${max}`} min={0} max={max} step={0.25} value={v} onChange={setV} onPressEnter={() => onSave(v)} placeholder={`0–${max}`} className="w-full" />
        <Button type="primary" onClick={() => onSave(v)}>
          Lưu
        </Button>
      </Space.Compact>
      <Flex gap={8}>
        <Button size="small" onClick={() => onSave(null, true)}>
          Vắng
        </Button>
        <Button size="small" danger onClick={() => onSave(null)}>
          Xoá điểm
        </Button>
      </Flex>
    </Space>
  );
}
