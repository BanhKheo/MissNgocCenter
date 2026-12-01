import 'fake-indexeddb/auto';
import { cleanup, configure } from '@testing-library/react';
import { afterEach } from 'vitest';

// jsdom chưa có các API trình duyệt mà antd cần
window.matchMedia = (query: string) =>
  ({
    matches: false,
    media: query,
    onchange: null,
    addEventListener: () => undefined,
    removeEventListener: () => undefined,
    addListener: () => undefined,
    removeListener: () => undefined,
    dispatchEvent: () => false,
  }) as MediaQueryList;

globalThis.ResizeObserver = class {
  observe() {}
  unobserve() {}
  disconnect() {}
};

const computedStyle = window.getComputedStyle.bind(window);
window.getComputedStyle = (el) => computedStyle(el); // jsdom không hỗ trợ phần tử giả (::before)

Blob.prototype.arrayBuffer = function () {
  return new Promise((resolve) => {
    const reader = new FileReader();
    reader.onload = () => resolve(new Uint8Array(reader.result as ArrayBuffer).slice().buffer);
    reader.readAsArrayBuffer(this);
  });
};

// Request của Node không nhận AbortSignal của jsdom (react-router tạo Request cho mỗi lần chuyển trang)
const NodeRequest = globalThis.Request;
globalThis.Request = class extends NodeRequest {
  constructor(input: RequestInfo | URL, init?: RequestInit) {
    super(input, { ...init, signal: undefined });
  }
};

afterEach(() => {
  cleanup();
  // CSS của antd dồn lại sau mỗi test làm jsdom chậm dần
  document.head.querySelectorAll('style').forEach((el) => el.remove());
  localStorage.clear();
});

configure({
  asyncUtilTimeout: 5000,
  getElementError: (text) => new Error(text ?? ''), // lỗi ngắn gọn, không in cả trang
});
