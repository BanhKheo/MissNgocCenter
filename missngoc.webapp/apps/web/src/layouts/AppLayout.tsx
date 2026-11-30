import { LogoutOutlined } from '@ant-design/icons';
import { useQueryClient } from '@tanstack/react-query';
import { Button, Drawer, Layout, Modal } from 'antd';
import { useEffect, useState } from 'react';
import { Outlet, useNavigate } from 'react-router-dom';
import { RoutePaths } from '@missngoc/core';
import { AssistantFab } from '../components/AssistantFab';
import { RouteBoundary } from '../components/RouteBoundary';
import { useIsMobile } from '../hooks/useIsMobile';
import { loggedOut, useAppDispatch } from '../store';
import { AppHeader } from './AppHeader';
import { AppSider, Brand, NavMenu } from './AppSider';

const GUIDE = [
  'Lớp học: tạo lớp và thêm học sinh (nhập từ Excel được), tạo lịch học và điểm danh từng buổi.',
  'Tab Bài kiểm tra của lớp: tạo bài (gắn buổi học, chọn loại bài để có trọng số), rồi nhập đáp án bằng AI hoặc ExamDSL.',
  'Trong bài kiểm tra bấm "Chụp bài" để chụp ảnh bài làm của từng học sinh bằng điện thoại.',
  'Trong bài kiểm tra bấm "Chấm bài mới", AI đọc ảnh và hệ thống tính điểm.',
  'Duyệt các câu AI không chắc, rồi mở Bảng điểm để xem và xuất Excel.',
];

// Nhớ lựa chọn thu gọn menu giữa các lần mở; lần đầu thu gọn sẵn khi màn hình hẹp (máy tính bảng)
const COLLAPSE_KEY = 'mn.siderCollapsed';
const initialCollapsed = () => {
  const saved = localStorage.getItem(COLLAPSE_KEY);
  return saved === null ? window.innerWidth < 1200 : saved === '1';
};

/** Khung chung sau khi đăng nhập: menu trái (máy tính) / ngăn kéo (điện thoại), thanh đầu trang, nội dung trang */
export function AppLayout() {
  const dispatch = useAppDispatch();
  const queryClient = useQueryClient();
  const navigate = useNavigate();
  const isMobile = useIsMobile();
  const [drawerOpen, setDrawerOpen] = useState(false);
  const [collapsed, setCollapsed] = useState(initialCollapsed);
  const [helpOpen, setHelpOpen] = useState(false);
  useEffect(() => localStorage.setItem(COLLAPSE_KEY, collapsed ? '1' : '0'), [collapsed]);

  const logout = () => {
    dispatch(loggedOut());
    queryClient.clear();
    navigate(RoutePaths.login, { replace: true });
  };

  return (
    <Layout className="app-shell">
      <a className="skip-link" href="#main">
        Bỏ qua điều hướng
      </a>
      {!isMobile && <AppSider collapsed={collapsed} />}
      <Layout>
        <AppHeader
          isMobile={isMobile}
          collapsed={collapsed}
          drawerOpen={drawerOpen}
          onToggleNav={() => (isMobile ? setDrawerOpen(true) : setCollapsed((c) => !c))}
          onHelp={() => setHelpOpen(true)}
          onLogout={logout}
        />
        <Layout.Content id="main" tabIndex={-1} className="app-content" style={{ padding: isMobile ? 12 : 24 }}>
          <RouteBoundary>
            <Outlet />
          </RouteBoundary>
        </Layout.Content>
      </Layout>
      <Drawer open={drawerOpen} onClose={() => setDrawerOpen(false)} placement="left" size={280} title={<Brand />} styles={{ body: { padding: 0 } }}>
        <NavMenu onNavigate={() => setDrawerOpen(false)} />
        <div className="drawer-foot">
          <Button block icon={<LogoutOutlined />} onClick={logout}>
            Đăng xuất
          </Button>
        </div>
      </Drawer>
      <AssistantFab />
      <Modal open={helpOpen} title="Hướng dẫn nhanh" footer={null} onCancel={() => setHelpOpen(false)}>
        <ol className="guide-list">
          {GUIDE.map((s) => (
            <li key={s}>{s}</li>
          ))}
        </ol>
      </Modal>
    </Layout>
  );
}
