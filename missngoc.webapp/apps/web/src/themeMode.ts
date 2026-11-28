import { useSyncExternalStore } from 'react';
import type { ThemeMode } from './theme';

const KEY = 'mn-theme';
const listeners = new Set<() => void>();

function read(): ThemeMode {
  try {
    return localStorage.getItem(KEY) === 'dark' ? 'dark' : 'light';
  } catch {
    return 'light'; // trình duyệt chặn lưu trữ: dùng giao diện sáng
  }
}

let mode: ThemeMode = read();

export const getThemeMode = () => mode;

export function setThemeMode(next: ThemeMode) {
  mode = next;
  try {
    localStorage.setItem(KEY, next);
  } catch {
    // không lưu được thì chỉ đổi cho lần mở này
  }
  listeners.forEach((l) => l());
}

/** Giao diện sáng / tối, nhớ lại lần sau trên chính trình duyệt này */
export function useThemeMode(): ThemeMode {
  return useSyncExternalStore(
    (cb) => {
      listeners.add(cb);
      return () => listeners.delete(cb);
    },
    () => mode,
  );
}
