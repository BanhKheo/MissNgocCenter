import { ReloadOutlined } from '@ant-design/icons';
import { Alert, Button } from 'antd';
import { errorMessage } from '../api/client';

/** Phần của kết quả useQuery mà thông báo lỗi cần */
export interface QueryLike {
  /** Lỗi khi chưa từng có dữ liệu: không có gì để hiện */
  isLoadingError: boolean;
  /** Lỗi khi tải lại, dữ liệu cũ vẫn còn: KHÔNG được ẩn dữ liệu */
  isRefetchError: boolean;
  isFetching: boolean;
  error: unknown;
  refetch: () => unknown;
}

/** Chữ thay cho "Không có dữ liệu" trong bảng trống vì tải lỗi: bảng trống dễ bị hiểu là dữ liệu đã mất */
export const LOAD_FAILED_TEXT = 'Không tải được dữ liệu';

/**
 * Báo lỗi tải dữ liệu, kèm nút Thử lại.
 * - Chưa có dữ liệu: báo lỗi đỏ.
 * - Đã có dữ liệu nhưng tải lại lỗi (Wi-Fi chập chờn): chỉ nhắc nhẹ, trang vẫn giữ dữ liệu và phần đang nhập.
 * Truyền nhiều query thì gộp thành một thông báo (mất mạng là lỗi tất cả cùng lúc), Thử lại chỉ tải phần bị lỗi.
 * Vì vậy trang chỉ được thoát sớm khi `isLoadingError`, không dùng `isError` (đúng trong cả hai trường hợp).
 */
export function QueryError({ query, what = 'dữ liệu', className = 'mb-16' }: { query: QueryLike | QueryLike[]; what?: string; className?: string }) {
  const failed = (Array.isArray(query) ? query : [query]).filter((q) => q.isLoadingError || q.isRefetchError);
  if (failed.length === 0) return null;
  const stale = failed.every((q) => q.isRefetchError);
  return (
    <Alert
      type={stale ? 'warning' : 'error'}
      showIcon
      role={stale ? 'status' : 'alert'}
      className={className}
      title={stale ? `Chưa cập nhật được ${what}, đang hiện dữ liệu cũ` : `Không tải được ${what}`}
      description={stale ? undefined : errorMessage(failed.find((q) => q.isLoadingError)?.error)}
      action={
        <Button size="small" icon={<ReloadOutlined />} loading={failed.some((q) => q.isFetching)} onClick={() => failed.forEach((q) => void q.refetch())}>
          Thử lại
        </Button>
      }
    />
  );
}
