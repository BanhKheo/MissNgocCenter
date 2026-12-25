import type { HTMLAttributes, KeyboardEvent } from 'react';

/**
 * Thuộc tính cho phần tử không phải <button> nhưng bấm được (thẻ, ô, liên kết không có href):
 * có role="button", Tab tới được và Enter / Space kích hoạt như bấm chuột.
 */
export function pressable(onActivate: () => void, enabled = true): HTMLAttributes<HTMLElement> {
  if (!enabled) return {};
  return {
    role: 'button',
    tabIndex: 0,
    onClick: onActivate,
    onKeyDown: (e: KeyboardEvent<HTMLElement>) => {
      if (e.target !== e.currentTarget) return;
      if (e.key === 'Enter' || e.key === ' ') {
        e.preventDefault();
        onActivate();
      }
    },
  };
}

/**
 * Thuộc tính cho dòng bảng bấm được (dùng với `onRow`): bấm chuột hoặc Tab tới rồi Enter / Space đều mở.
 * Phím chỉ có tác dụng khi dòng đang được focus, nên Enter trên nút nhỏ trong dòng không mở nhầm dòng.
 */
export function clickableRow(onOpen: () => void, enabled = true): HTMLAttributes<HTMLElement> {
  if (!enabled) return {};
  return {
    onClick: onOpen,
    onKeyDown: (e: KeyboardEvent<HTMLElement>) => {
      if (e.target !== e.currentTarget) return;
      if (e.key === 'Enter' || e.key === ' ') {
        e.preventDefault();
        onOpen();
      }
    },
    tabIndex: 0,
    className: 'row-link',
  };
}
