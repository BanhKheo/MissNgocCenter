import { useCallback, useEffect, useRef, type FocusEvent, type KeyboardEvent } from 'react';

const CELL = 'button[data-gb]';

/** Cột cố định bên trái che mất ô vừa nhận focus thì cuộn bảng sang phải cho ô hiện ra */
function reveal(cell: HTMLElement) {
  const td = cell.closest('td');
  const scroller = cell.closest<HTMLElement>('.ant-table-body, .ant-table-content');
  if (!td || !scroller) return;
  const left = td.getBoundingClientRect().left;
  let covered = scroller.getBoundingClientRect().left;
  for (const c of Array.from(td.parentElement!.children)) {
    if (c !== td && getComputedStyle(c).position === 'sticky') covered = Math.max(covered, c.getBoundingClientRect().right);
  }
  if (left < covered) scroller.scrollLeft -= covered - left;
}

function nextCell(from: HTMLElement, key: string): HTMLElement | null {
  const td = from.closest('td')!;
  const step = (el: Element | null): Element | null => {
    if (!el) return null;
    if (key === 'ArrowLeft') return el.previousElementSibling;
    if (key === 'ArrowRight') return el.nextElementSibling;
    const row = key === 'ArrowUp' ? el.parentElement!.previousElementSibling : el.parentElement!.nextElementSibling;
    return row?.children[(el as HTMLTableCellElement).cellIndex] ?? null;
  };
  for (let el = step(td); el; el = step(el)) {
    const cell = el.querySelector<HTMLElement>(CELL);
    if (cell) return cell;
  }
  return null;
}

/**
 * Đi trong sổ điểm bằng bàn phím: Tab vào bảng một lần, phím mũi tên sang ô khác, Enter mở ô.
 * Chỉ một ô nằm trong thứ tự Tab. Đổi tabIndex thẳng trên DOM để không vẽ lại cả bảng sau mỗi phím.
 */
export function useGridKeys() {
  const ref = useRef<HTMLDivElement>(null);

  // Chạy sau mỗi lần vẽ: ô đang giữ thứ tự Tab có thể vừa bị dựng lại hoặc biến mất
  useEffect(() => {
    const root = ref.current;
    if (!root || root.querySelector(`${CELL}[tabindex="0"]`)) return;
    const first = root.querySelector<HTMLElement>(CELL);
    if (first) first.tabIndex = 0;
  });

  const onFocus = useCallback((e: FocusEvent) => {
    const el = e.target as HTMLElement;
    if (!el.matches(CELL)) return;
    ref.current?.querySelectorAll<HTMLElement>(`${CELL}[tabindex="0"]`).forEach((c) => (c.tabIndex = -1));
    el.tabIndex = 0;
  }, []);

  const onKeyDown = useCallback((e: KeyboardEvent) => {
    const el = e.target as HTMLElement;
    if (!el.matches(CELL) || !e.key.startsWith('Arrow') || e.altKey || e.ctrlKey || e.metaKey || e.shiftKey) return;
    e.preventDefault();
    const next = nextCell(el, e.key);
    next?.focus();
    if (next) reveal(next);
  }, []);

  const focusCell = useCallback((row: string, col: string) => {
    const cells = Array.from(ref.current?.querySelectorAll<HTMLElement>(CELL) ?? []);
    cells.find((c) => c.dataset.row === row && c.dataset.col === col)?.focus({ preventScroll: true });
  }, []);

  return { gridProps: { ref, onFocus, onKeyDown }, focusCell };
}
