import { Empty, Skeleton } from 'antd';
import type { ReactNode } from 'react';

export interface CardContent {
  /** Dòng chính, đậm */
  title: ReactNode;
  /** Dòng phụ dưới tiêu đề (giáo viên, lịch, ngày) */
  meta?: ReactNode;
  /** Nhãn trạng thái, số liệu ngắn */
  tags?: ReactNode;
}

/**
 * Danh sách thẻ cho điện thoại, thay bảng nhiều cột (bảng thu hẹp làm tên bị ngắt từng chữ và giấu cột cuối).
 * Mỗi thẻ là một nút lớn, bấm cả thẻ để mở.
 */
export function MobileCards<T>({
  items,
  rowKey,
  render,
  onOpen,
  loading,
  empty = 'Không có dữ liệu',
  footer,
  label,
}: {
  items: T[];
  rowKey: (item: T) => string;
  render: (item: T) => CardContent;
  onOpen: (item: T) => void;
  loading?: boolean;
  empty?: ReactNode;
  footer?: ReactNode;
  /** Tên danh sách cho trình đọc màn hình */
  label: string;
}) {
  if (loading) {
    return (
      <div className="m-cards" role="status" aria-busy="true" aria-label={`Đang tải ${label}`}>
        {[0, 1, 2, 3].map((i) => (
          <div key={i} className="m-card m-card-skeleton">
            <Skeleton active title={{ width: '55%' }} paragraph={{ rows: 1, width: '80%' }} />
          </div>
        ))}
      </div>
    );
  }
  if (items.length === 0) return <Empty image={Empty.PRESENTED_IMAGE_SIMPLE} description={empty} style={{ margin: '32px 0' }} />;
  return (
    <>
      <ul className="m-cards" aria-label={label}>
        {items.map((item) => {
          const c = render(item);
          return (
            <li key={rowKey(item)}>
              <button type="button" className="m-card" onClick={() => onOpen(item)}>
                <span className="m-card-title">{c.title}</span>
                {c.meta && <span className="m-card-meta">{c.meta}</span>}
                {c.tags && <span className="m-card-tags">{c.tags}</span>}
              </button>
            </li>
          );
        })}
      </ul>
      {footer}
    </>
  );
}
