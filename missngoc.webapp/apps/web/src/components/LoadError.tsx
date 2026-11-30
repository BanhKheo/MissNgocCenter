import { ReloadOutlined } from '@ant-design/icons';
import { Alert, Button } from 'antd';
import { errorMessage } from '../api/client';

/**
 * Báo tải dữ liệu thất bại kèm nút Thử lại. Dùng thay cho việc để bảng trống hoặc khung chờ quay mãi
 * khi máy chủ lỗi / mất mạng.
 */
export function LoadError({ error, onRetry, what = 'dữ liệu', className }: { error: unknown; onRetry: () => void; what?: string; className?: string }) {
  return (
    <Alert
      type="error"
      showIcon
      role="alert"
      className={className ?? 'mb-16'}
      title={`Không tải được ${what}`}
      description={errorMessage(error)}
      action={
        <Button size="small" icon={<ReloadOutlined />} onClick={onRetry}>
          Thử lại
        </Button>
      }
    />
  );
}
