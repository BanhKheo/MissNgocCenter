import { ArrowLeftOutlined, HomeOutlined } from '@ant-design/icons';
import { Breadcrumb, Button, Flex, Space } from 'antd';
import { useEffect, type ReactNode } from 'react';
import { useLocation, useNavigate } from 'react-router-dom';
import { RoutePaths } from '@missngoc/core';

interface Props {
  title: ReactNode;
  /** Trang cha: hiện trên đường dẫn và là đích của mũi tên quay lại */
  back?: { label: ReactNode; to: string };
  /** Các cấp cao hơn trang cha, hiện trước trang cha trên đường dẫn (ví dụ Quản lý lớp học › Lớp 6 › Buổi 48) */
  parents?: { label: ReactNode; to: string }[];
  /** Nhãn trạng thái cạnh tiêu đề (ví dụ "Đã lưu trữ") */
  tags?: ReactNode;
  /** Dòng phụ dưới tiêu đề */
  subtitle?: ReactNode;
  /** Nút hành động bên phải */
  actions?: ReactNode;
}

/** Đầu trang dùng chung: đường dẫn, mũi tên quay lại, tiêu đề, dòng phụ, nút hành động. Trang không tự dựng h1 + flex. */
export function PageHeader({ title, back, parents, tags, subtitle, actions }: Props) {
  const navigate = useNavigate();
  // Trang chủ không cần đường dẫn "🏠 / Tổng quan": chính nó là trang chủ
  const atHome = useLocation().pathname === RoutePaths.home;
  // Tab trình duyệt và lịch sử có tên trang, người dùng mở nhiều tab vẫn phân biệt được
  useEffect(() => {
    if (typeof title === 'string' && title) document.title = `${title} · Ms Ngoc`;
    return () => {
      document.title = 'Ms Ngoc';
    };
  }, [title]);
  const link = (label: ReactNode, to: string) => ({ title: label, onClick: () => navigate(to), className: 'crumb-link' });
  const crumbs = [
    { title: <HomeOutlined />, onClick: () => navigate(RoutePaths.home), className: 'crumb-link' },
    ...(parents ?? []).map((p) => link(p.label, p.to)),
    ...(back ? [link(back.label, back.to)] : []),
    ...(typeof title === 'string' && title ? [{ title, className: 'crumb-current' }] : []),
  ];
  return (
    <div className="page-header">
      {!atHome && <Breadcrumb className="page-crumbs" items={crumbs} />}
      <Flex justify="space-between" align="flex-start" wrap gap={12}>
        <div className="page-header-main">
          <Flex align="center" gap={12}>
            {back && (
              <Button type="text" className="page-back" icon={<ArrowLeftOutlined />} aria-label="Quay lại" onClick={() => navigate(back.to)} />
            )}
            <h1 className="page-title">
              {title}
              {tags && <span className="page-title-tags">{tags}</span>}
            </h1>
          </Flex>
          {subtitle && <div className="page-subtitle">{subtitle}</div>}
        </div>
        {actions && <Space wrap>{actions}</Space>}
      </Flex>
    </div>
  );
}
