import { useEffect, useRef, useState } from 'react';

/**
 * Ô tìm kiếm gọi API: gõ xong 300 ms mới đổi `keyword`, không gọi API mỗi phím.
 * `onSearch` chạy khi từ khoá đổi (thường là về trang 1).
 */
export function useSearchKeyword(onSearch: () => void, initial = '') {
  const [text, setText] = useState(initial);
  const [keyword, setKeyword] = useState(initial.trim());
  const callback = useRef(onSearch);
  useEffect(() => {
    callback.current = onSearch;
  });

  useEffect(() => {
    const next = text.trim();
    if (next === keyword) return;
    const t = window.setTimeout(() => {
      setKeyword(next);
      callback.current();
    }, 300);
    return () => window.clearTimeout(t);
  }, [text, keyword]);

  return { text, setText, keyword };
}
