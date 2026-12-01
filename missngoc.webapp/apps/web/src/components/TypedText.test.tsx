import { act, render } from '@testing-library/react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { TYPE_STEP } from '../utils/greeting';
import { TypedText } from './TypedText';

const media = window.matchMedia;
const part = (root: HTMLElement, cls: string) => root.querySelector(`.${cls}`)!.textContent;

describe('chữ chạy', () => {
  beforeEach(() => void vi.useFakeTimers());
  afterEach(() => {
    vi.useRealTimers();
    window.matchMedia = media;
  });

  it('chờ delay rồi gõ từng chữ đến hết câu', () => {
    const { container } = render(<TypedText text="Chào Ngọc" delay={100} />);
    expect(part(container, 'type-rest')).toBe('Chào Ngọc');
    act(() => void vi.advanceTimersByTime(100 + TYPE_STEP * 4));
    expect(part(container, 'type-done')).toBe('Chào');
    expect(part(container, 'type-rest')).toBe(' Ngọc');
    act(() => void vi.advanceTimersByTime(TYPE_STEP * 20));
    expect(part(container, 'type-done')).toBe('Chào Ngọc');
    expect(container.querySelector('.type-caret')).toBeNull();
  });

  it('trình đọc màn hình có cả câu ngay từ đầu', () => {
    const { container } = render(<TypedText text="Chào Ngọc" delay={100} />);
    expect(part(container, 'sr-only')).toBe('Chào Ngọc');
  });

  it('tắt hiệu ứng chuyển động thì hiện cả câu ngay', () => {
    window.matchMedia = (q) => ({ ...media(q), matches: q.includes('reduced-motion') });
    const { container } = render(<TypedText text="Chào Ngọc" delay={100} />);
    expect(part(container, 'type-done')).toBe('Chào Ngọc');
  });
});
