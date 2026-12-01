import { LogoutOutlined } from '@ant-design/icons';
import { App, Button, Drawer, Layout, Modal } from 'antd';
import { useEffect, useRef, useState } from 'react';
import { Navigate, Outlet, useLocation, useNavigate } from 'react-router-dom';
import { RoutePaths } from '@missngoc/core';
import { CAPTURE } from '../auth/permissions';
import { AssistantFab } from '../components/AssistantFab';
import { RouteBoundary } from '../components/RouteBoundary';
import { useIsMobile } from '../hooks/useIsMobile';
import { hasUnsavedChanges, UNSAVED_CONFIRM } from '../hooks/useUnsavedGuard';
import { loggedOut, selectProfile, useAppDispatch, useAppSelector, useCan } from '../store';
import { usePhotoUploader } from '../uploads/photoQueue';
import { pageKindOf } from '../utils/pageKind';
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
  let saved: string | null = null;
  try {
    saved = localStorage.getItem(COLLAPSE_KEY);
  } catch {
    // trình duyệt chặn lưu trữ: theo bề rộng màn hình
  }
  return saved === null ? window.innerWidth < 1200 : saved === '1';
};

/** Khung chung sau khi đăng nhập: menu trái (máy tính) / ngăn kéo (điện thoại), thanh đầu trang, nội dung trang */
export function AppLayout() {
  const dispatch = useAppDispatch();
  const navigate = useNavigate();
  const isMobile = useIsMobile();
  const { pathname } = useLocation();
  const { modal } = App.useApp();
  // Điện thoại: mở app hay vừa đăng nhập thì vào thẳng Chụp bài (FR-CAP-01). Sau đó bấm Tổng quan vẫn mở được Dashboard
  const canCapture = useCan(...CAPTURE);
  const [landing, setLanding] = useState(isMobile && canCapture && pathname === RoutePaths.home);
  useEffect(() => {
    if (pathname !== RoutePaths.home) setLanding(false);
  }, [pathname]);
  usePhotoUploader(useAppSelector(selectProfile)?.id);
  const [drawerOpen, setDrawerOpen] = useState(false);
  const [collapsed, setCollapsed] = useState(initialCollapsed);
  const [helpOpen, setHelpOpen] = useState(false);
  useEffect(() => {
    try {
      localStorage.setItem(COLLAPSE_KEY, collapsed ? '1' : '0');
    } catch {
      // không lưu được thì chỉ nhớ trong lần mở này
    }
  }, [collapsed]);

  // Sang trang khác thì đưa focus vào nội dung, để bàn phím và trình đọc màn hình không kẹt ở menu.
  // Sang bài kế tiếp trong cùng loại trang thì giữ focus ở nút vừa bấm.
  const pageKind = pageKindOf(pathname);
  const lastKind = useRef(pageKind);
  useEffect(() => {
    if (lastKind.current === pageKind) return;
    lastKind.current = pageKind;
    document.getElementById('main')?.focus({ preventScroll: true });
  }, [pageKind]);

  const leave = () => {
    dispatch(loggedOut());
    navigate(RoutePaths.login, { replace: true });
  };
  const logout = () => {
    if (hasUnsavedChanges()) modal.confirm({ ...UNSAVED_CONFIRM, okText: 'Đăng xuất', onOk: leave });
    else leave();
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
            {landing && pathname === RoutePaths.home ? <Navigate to={RoutePaths.capture} replace /> : <Outlet />}
          </RouteBoundary>
        </Layout.Content>
      </Layout>
      <Drawer rootClassName="nav-drawer" open={drawerOpen} onClose={() => setDrawerOpen(false)} placement="left" size={280} title={<Brand />} styles={{ body: { padding: 0 } }}>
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
