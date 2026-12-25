import { act, renderHook } from '@testing-library/react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { useSearchKeyword } from './useSearchKeyword';

describe('useSearchKeyword', () => {
  beforeEach(() => void vi.useFakeTimers());
  afterEach(() => void vi.useRealTimers());

  it('chỉ tìm một lần sau khi ngừng gõ', () => {
    const onSearch = vi.fn();
    const { result } = renderHook(() => useSearchKeyword(onSearch));
    for (const t of ['a', 'an', 'an ']) {
      act(() => result.current.setText(t));
      act(() => void vi.advanceTimersByTime(200));
    }
    expect(result.current.keyword).toBe('');
    act(() => void vi.advanceTimersByTime(100));
    expect(result.current.keyword).toBe('an');
    expect(onSearch).toHaveBeenCalledTimes(1);
  });

  it('mở trang hoặc chỉ thêm khoảng trắng thì không tìm lại', () => {
    const onSearch = vi.fn();
    const { result } = renderHook(() => useSearchKeyword(onSearch, 'lop a'));
    act(() => result.current.setText('lop a '));
    act(() => void vi.advanceTimersByTime(1000));
    expect(onSearch).not.toHaveBeenCalled();
    expect(result.current.keyword).toBe('lop a');
  });
});
