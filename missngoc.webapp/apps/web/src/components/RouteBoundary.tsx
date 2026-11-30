import { ReloadOutlined } from '@ant-design/icons';
import { Button, Result, Skeleton } from 'antd';
import { Component, Suspense, type ErrorInfo, type ReactNode } from 'react';
import { useLocation } from 'react-router-dom';

/** Khung chờ khi mã của trang đang tải lần đầu: giữ dáng đầu trang + một thẻ, không nhảy bố cục */
export function PageSkeleton() {
  return (
    <div role="status" aria-busy="true" aria-label="Đang tải trang">
      <Skeleton.Input active size="small" className="mb-16" style={{ width: 160 }} />
      <Skeleton active title={{ width: 240 }} paragraph={{ rows: 1, width: 180 }} className="mb-20" />
      <div className="page-skeleton-card">
        <Skeleton active paragraph={{ rows: 6 }} />
      </div>
    </div>
  );
}

const UUID = /[0-9a-f]{8}(-[0-9a-f]{4}){3}-[0-9a-f]{12}/gi;

interface Props {
  children: ReactNode;
  /** Đổi giá trị thì xoá lỗi đang hiện */
  resetKey: string;
}

interface State {
  error: Error | null;
}

/** Bản mới vừa triển khai thì tệp mã cũ không còn: tải lại trang là đủ */
const isChunkError = (e: Error) => /Failed to fetch dynamically imported module|Importing a module script failed|error loading dynamically imported module/i.test(e.message);

class ErrorBoundary extends Component<Props, State> {
  state: State = { error: null };

  static getDerivedStateFromError(error: Error): State {
    return { error };
  }

  componentDidUpdate(prev: Props) {
    if (this.state.error && prev.resetKey !== this.props.resetKey) this.setState({ error: null });
  }

  componentDidCatch(error: Error, info: ErrorInfo) {
    console.error('Lỗi hiển thị trang', error, info.componentStack);
  }

  render() {
    const { error } = this.state;
    if (!error) return this.props.children;
    const chunk = isChunkError(error);
    return (
      <Result
        status={chunk ? 'info' : 'error'}
        title={chunk ? 'Ứng dụng vừa được cập nhật' : 'Trang này gặp lỗi'}
        subTitle={chunk ? 'Tải lại trang để dùng phiên bản mới.' : 'Menu và các trang khác vẫn dùng được. Thử tải lại, nếu vẫn lỗi hãy gửi Góp ý & báo lỗi.'}
        extra={
          <Button type="primary" icon={<ReloadOutlined />} onClick={() => window.location.reload()}>
            Tải lại trang
          </Button>
        }
      />
    );
  }
}

/**
 * Bọc nội dung trang trong khung chính: một trang lỗi không làm trắng cả app (menu, đầu trang vẫn còn),
 * và hiện khung chờ khi mã trang đang tải. Đổi đường dẫn thì khung lỗi tự xoá.
 * Khung chờ theo loại trang (bỏ mã id): sang bài làm kế tiếp vẫn là trang Duyệt bài, không dựng lại trang.
 */
export function RouteBoundary({ children }: { children: ReactNode }) {
  const { pathname } = useLocation();
  return (
    <ErrorBoundary resetKey={pathname}>
      <Suspense key={pathname.replace(UUID, ':id')} fallback={<PageSkeleton />}>{children}</Suspense>
    </ErrorBoundary>
  );
}
