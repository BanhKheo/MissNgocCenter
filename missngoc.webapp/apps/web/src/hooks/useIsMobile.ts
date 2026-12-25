import { useEffect, useState } from 'react';

/** Điện thoại: màn hình hẹp hơn 768 px (cùng mốc với breakpoint md của antd) */
const QUERY = '(max-width: 767px)';

/**
 * Đọc kích thước ngay ở lần vẽ đầu. Grid.useBreakpoint của antd trả về rỗng ở lần vẽ đầu,
 * nên máy tính bị coi là điện thoại trong khoảnh khắc đó và trang chủ chuyển nhầm sang Chụp bài.
 */
export function useIsMobile(): boolean {
  const [mobile, setMobile] = useState(() => window.matchMedia(QUERY).matches);
  useEffect(() => {
    const mq = window.matchMedia(QUERY);
    const update = () => setMobile(mq.matches);
    update();
    mq.addEventListener('change', update);
    return () => mq.removeEventListener('change', update);
  }, []);
  return mobile;
}
