import {
  AppstoreOutlined,
  AuditOutlined,
  BellOutlined,
  BgColorsOutlined,
  CommentOutlined,
  KeyOutlined,
  LogoutOutlined,
  MenuOutlined,
  MessageOutlined,
  MoonOutlined,
  QuestionCircleOutlined,
  ReloadOutlined,
  RightOutlined,
  SafetyOutlined,
  SearchOutlined,
  SunOutlined,
  TableOutlined,
  TeamOutlined,
  UserOutlined,
} from '@ant-design/icons';
import { useQueryClient } from '@tanstack/react-query';
import { Badge, Button, Drawer, Dropdown, Empty, Input, Layout, Menu, Modal, Popover, Tooltip, type MenuProps } from 'antd';
import { useMemo, useState } from 'react';
import { Outlet, useLocation, useNavigate } from 'react-router-dom';
import { hasAnyPermission, PMS, RoutePaths } from '@missngoc/core';
import { useExams, useFeedbackUnread } from '../api/queries';
import { AssistantFab } from '../components/AssistantFab';
import { SparkIcon } from '../components/SparkIcon';
import { useIsMobile } from '../hooks/useIsMobile';
import { loggedOut, selectProfile, useAppDispatch, useAppSelector, useCan } from '../store';
import { setThemeMode, useThemeMode } from '../themeMode';

const { Header, Sider, Content } = Layout;

type Item = { key: string; label: string; icon: React.ReactNode; perms: PMS[] };

const VIEW_EXAMS = [PMS.EXAM_AD, PMS.GRD_USER, PMS.RPT_AD, PMS.RPT_USER, PMS.CLS_AD, PMS.ATT_USER];
const VIEW_CLASSES = [PMS.CLS_AD, PMS.ATT_USER, PMS.EXAM_AD, PMS.GRD_USER, PMS.RPT_AD, PMS.RPT_USER];

const HOME: Item[] = [{ key: RoutePaths.home, label: 'Dashboard', icon: <AppstoreOutlined />, perms: [...VIEW_EXAMS, ...VIEW_CLASSES] }];

// Bài kiểm tra và Chụp bài nằm trong Quản lý lớp học (tab Bài kiểm tra của từng lớp)
const MAIN: Item[] = [{ key: RoutePaths.classes, label: 'Quản lý lớp học', icon: <TeamOutlined />, perms: VIEW_CLASSES }];

const STAFF: Item[] = [
  { key: RoutePaths.users, label: 'Quản lý nhân sự', icon: <UserOutlined />, perms: [PMS.USER_AD] },
  { key: RoutePaths.roles, label: 'Vai trò và quyền', icon: <SafetyOutlined />, perms: [PMS.USER_AD] },
];

const ADMIN: Item[] = [
  { key: RoutePaths.aiAssistant, label: 'Trợ lý AI', icon: <SparkIcon />, perms: [PMS.SYS_AD] },
  { key: RoutePaths.reportTemplate, label: 'Mẫu bảng điểm', icon: <BgColorsOutlined />, perms: [PMS.SYS_AD] },
  { key: RoutePaths.gradebookSettings, label: 'Sổ điểm và trọng số', icon: <TableOutlined />, perms: [PMS.SYS_AD] },
  { key: RoutePaths.auditLogs, label: 'Nhật ký thao tác', icon: <AuditOutlined />, perms: [PMS.SYS_AD] },
];

// Mọi người dùng đã đăng nhập đều thấy (perms rỗng)
const SUPPORT: Item[] = [{ key: RoutePaths.feedback, label: 'Góp ý & báo lỗi', icon: <CommentOutlined />, perms: [] }];

const GROUPS: { label: string; items: Item[] }[] = [
  { label: 'CHÍNH', items: HOME },
  { label: 'ĐÀO TẠO', items: MAIN },
  { label: 'NHÂN SỰ', items: STAFF },
  { label: 'QUẢN TRỊ HỆ THỐNG', items: ADMIN },
  { label: 'HỖ TRỢ', items: SUPPORT },
];

const GUIDE = [
  'Lớp học: tạo lớp và thêm học sinh (nhập từ Excel được), tạo lịch học và điểm danh từng buổi.',
  'Tab Bài kiểm tra của lớp: tạo bài (gắn buổi học, chọn loại bài để có trọng số), rồi nhập đáp án bằng AI hoặc ExamDSL.',
  'Trong bài kiểm tra bấm "Chụp bài" để chụp ảnh bài làm của từng học sinh bằng điện thoại.',
  'Trong bài kiểm tra bấm "Chấm bài mới", AI đọc ảnh và hệ thống tính điểm.',
  'Duyệt các câu AI không chắc, rồi mở Bảng điểm để xem và xuất Excel.',
];

function Brand({ compact }: { compact?: boolean }) {
  return (
    <div className="brand-row">
      <img src="/logo.webp" alt="" className="brand-logo" />
      {!compact && <span className="brand-name">Ms Ngoc</span>}
    </div>
  );
}

export function AppLayout() {
  const profile = useAppSelector(selectProfile)!;
  const dispatch = useAppDispatch();
  const queryClient = useQueryClient();
  const navigate = useNavigate();
  const location = useLocation();
  const isMobile = useIsMobile();
  const mode = useThemeMode();
  const canClasses = useCan(...VIEW_CLASSES);
  const canExams = useCan(...VIEW_EXAMS);
  const [drawerOpen, setDrawerOpen] = useState(false);
  const [collapsed, setCollapsed] = useState(false);
  const [helpOpen, setHelpOpen] = useState(false);
  const [search, setSearch] = useState('');

  // Chuông: các bài kiểm tra đang mở còn câu AI không chắc, chờ người duyệt
  const exams = useExams({ page: 1, pageSize: 100, status: 'OPEN' }, canExams);
  const feedbackUnread = useFeedbackUnread().data?.count ?? 0;
  const toReview = (exams.data?.items ?? []).filter((e) => e.counts.NEEDS_REVIEW > 0);
  const reviewTotal = toReview.reduce((sum, e) => sum + e.counts.NEEDS_REVIEW, 0);

  const allowedItems = useMemo(
    () => GROUPS.map((g) => ({ label: g.label, items: g.items.filter((i) => i.perms.length === 0 || hasAnyPermission(profile.permissions, i.perms)) })).filter((g) => g.items.length),
    [profile.permissions],
  );

  const items = useMemo<MenuProps['items']>(
    () =>
      allowedItems.map((g) => ({
        type: 'group' as const,
        label: g.label,
        children: g.items.map((i) => ({
          key: i.key,
          icon: i.icon,
          label: (
            <span className="nav-row">
              {i.label}
              <RightOutlined className="nav-chev" />
            </span>
          ),
        })),
      })),
    [allowedItems],
  );

  // Trang bài kiểm tra và chụp bài thuộc Quản lý lớp học
  const navPath = /^\/(exams|capture)/.test(location.pathname) ? RoutePaths.classes : location.pathname;
  const selected =
    allowedItems
      .flatMap((g) => g.items)
      .map((i) => i.key)
      .find((k) => (k === RoutePaths.home ? navPath === k : navPath.startsWith(k))) ?? '';

  const onMenu: MenuProps['onClick'] = ({ key }) => {
    navigate(key);
    setDrawerOpen(false);
  };

  const logout = () => {
    dispatch(loggedOut());
    queryClient.clear();
    navigate(RoutePaths.login, { replace: true });
  };

  const userMenu: MenuProps = {
    items: [
      { key: 'password', icon: <KeyOutlined />, label: 'Đổi mật khẩu', onClick: () => navigate(RoutePaths.changePassword) },
      { key: 'logout', icon: <LogoutOutlined />, label: 'Đăng xuất', danger: true, onClick: logout },
    ],
  };

  // Chữ cái đầu của họ và của tên, ví dụ "Nguyễn Tấn Khánh" → NK
  const words = profile.fullName.split(' ').filter(Boolean);
  const initials = (words.length > 1 ? words[0].charAt(0) + words[words.length - 1].charAt(0) : (words[0] ?? '?').charAt(0)).toUpperCase();

  const runSearch = () => {
    const q = search.trim();
    navigate(q ? `${RoutePaths.classes}?keyword=${encodeURIComponent(q)}` : RoutePaths.classes);
  };

  const bellContent = toReview.length ? (
    <div className="bell-list">
      {toReview.map((e) => (
        <div key={e.id} className="bell-item" onClick={() => navigate(RoutePaths.examReview(e.id))}>
          <div>
            <b>{e.title}</b>
            <div className="cell-sub">{e.class.name}</div>
          </div>
          <span className="bell-count">{e.counts.NEEDS_REVIEW} bài</span>
        </div>
      ))}
    </div>
  ) : (
    <Empty image={Empty.PRESENTED_IMAGE_SIMPLE} description="Không có bài nào cần duyệt" />
  );

  const menu = <Menu mode="inline" selectedKeys={[selected]} items={items} onClick={onMenu} className="app-menu" />;

  return (
    <Layout style={{ minHeight: '100vh' }}>
      <a className="skip-link" href="#main">
        Bỏ qua điều hướng
      </a>
      {!isMobile && (
        <Sider width={260} collapsedWidth={84} collapsed={collapsed} theme="light" trigger={null} className="app-sider">
          <Brand compact={collapsed} />
          {menu}
        </Sider>
      )}
      <Layout>
        <Header className="app-header" style={{ padding: isMobile ? '0 12px' : '0 24px' }}>
          <Button
            className="hdr-btn"
            icon={<MenuOutlined />}
            aria-label="Mở menu"
            onClick={() => (isMobile ? setDrawerOpen(true) : setCollapsed((c) => !c))}
          />
          {!isMobile && canClasses && (
            <Input
              className="hdr-search"
              allowClear
              prefix={<SearchOutlined />}
              aria-label="Tìm lớp học"
              placeholder="Tìm lớp học (Enter)"
              value={search}
              onChange={(e) => setSearch(e.target.value)}
              onPressEnter={runSearch}
            />
          )}
          <div style={{ flex: 1 }} />
          <Tooltip title="Góp ý & báo lỗi">
            <Badge dot={feedbackUnread > 0} offset={[-6, 6]}>
              <Button className="hdr-btn" icon={<MessageOutlined />} aria-label="Góp ý và báo lỗi" onClick={() => navigate(RoutePaths.feedback)} />
            </Badge>
          </Tooltip>
          <Tooltip title="Hướng dẫn nhanh">
            <Button className="hdr-btn" icon={<QuestionCircleOutlined />} aria-label="Hướng dẫn nhanh" onClick={() => setHelpOpen(true)} />
          </Tooltip>
          <Tooltip title="Tải lại dữ liệu">
            <Button
              className="hdr-btn"
              icon={<ReloadOutlined />}
              aria-label="Tải lại dữ liệu"
              onClick={() => void queryClient.invalidateQueries()}
            />
          </Tooltip>
          {canExams && (
            <Popover trigger="click" placement="bottomRight" title="Bài cần duyệt" content={bellContent}>
              <Badge count={reviewTotal} overflowCount={9} offset={[-4, 4]}>
                <Button className="hdr-btn" icon={<BellOutlined />} aria-label="Bài cần duyệt" />
              </Badge>
            </Popover>
          )}
          <Tooltip title={mode === 'dark' ? 'Giao diện sáng' : 'Giao diện tối'}>
            <Button
              className="hdr-btn"
              icon={mode === 'dark' ? <SunOutlined /> : <MoonOutlined />}
              aria-label="Đổi giao diện sáng tối"
              onClick={() => setThemeMode(mode === 'dark' ? 'light' : 'dark')}
            />
          </Tooltip>
          <Dropdown menu={userMenu} trigger={['click']}>
            <div className="user-chip" role="button" tabIndex={0}>
              <span className="user-avatar">{initials}</span>
              {!isMobile && (
                <span className="user-meta">
                  <span className="user-name">{profile.fullName}</span>
                  <span className="user-role">{profile.role}</span>
                </span>
              )}
            </div>
          </Dropdown>
          {!isMobile && (
            <Button className="logout-btn" icon={<LogoutOutlined />} onClick={logout}>
              Đăng xuất
            </Button>
          )}
        </Header>
        <Content id="main" tabIndex={-1} className="app-content" style={{ padding: isMobile ? 12 : 24 }}>
          <Outlet />
        </Content>
      </Layout>
      <Drawer
        open={drawerOpen}
        onClose={() => setDrawerOpen(false)}
        placement="left"
        size={280}
        title={<Brand />}
        styles={{ body: { padding: 0 } }}
      >
        {menu}
        <div style={{ padding: 16 }}>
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
