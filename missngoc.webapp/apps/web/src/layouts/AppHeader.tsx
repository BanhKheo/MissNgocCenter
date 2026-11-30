import {
  KeyOutlined,
  LogoutOutlined,
  MenuFoldOutlined,
  MenuOutlined,
  MenuUnfoldOutlined,
  MessageOutlined,
  MoonOutlined,
  QuestionCircleOutlined,
  ReloadOutlined,
  SearchOutlined,
  SunOutlined,
} from '@ant-design/icons';
import { useQueryClient } from '@tanstack/react-query';
import { Badge, Button, Dropdown, Input, Layout, Tooltip, type MenuProps } from 'antd';
import { useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { RoutePaths } from '@missngoc/core';
import { useFeedbackUnread } from '../api/queries';
import { selectProfile, useAppSelector, useCan } from '../store';
import { setThemeMode, useThemeMode } from '../themeMode';
import { VIEW_CLASSES, VIEW_EXAMS } from './nav';
import { ReviewBell } from './ReviewBell';

interface Props {
  isMobile: boolean;
  collapsed: boolean;
  drawerOpen: boolean;
  /** Máy tính: thu gọn / mở rộng cột menu. Điện thoại: mở ngăn kéo menu */
  onToggleNav: () => void;
  onHelp: () => void;
  onLogout: () => void;
}

// Chữ cái đầu của họ và của tên, ví dụ "Nguyễn Tấn Khánh" → NK
const initialsOf = (fullName: string) => {
  const words = fullName.split(' ').filter(Boolean);
  return (words.length > 1 ? words[0].charAt(0) + words[words.length - 1].charAt(0) : (words[0] ?? '?').charAt(0)).toUpperCase();
};

/**
 * Thanh đầu trang. Trên điện thoại chỉ giữ nút menu, chuông và tài khoản; Góp ý, Hướng dẫn, Tải lại,
 * Giao diện sáng tối chuyển vào menu tài khoản để thanh không chật (mỗi nút vẫn đủ 44 px để chạm).
 */
export function AppHeader({ isMobile, collapsed, drawerOpen, onToggleNav, onHelp, onLogout }: Props) {
  const profile = useAppSelector(selectProfile)!;
  const navigate = useNavigate();
  const queryClient = useQueryClient();
  const mode = useThemeMode();
  const canClasses = useCan(...VIEW_CLASSES);
  const canExams = useCan(...VIEW_EXAMS);
  const feedbackUnread = useFeedbackUnread().data?.count ?? 0;
  const [search, setSearch] = useState('');

  const dark = mode === 'dark';
  const toggleTheme = () => setThemeMode(dark ? 'light' : 'dark');
  const reload = () => void queryClient.invalidateQueries();
  const toggleLabel = isMobile ? 'Mở menu' : collapsed ? 'Mở rộng menu' : 'Thu gọn menu';

  const runSearch = () => {
    const q = search.trim();
    navigate(q ? `${RoutePaths.classes}?keyword=${encodeURIComponent(q)}` : RoutePaths.classes);
  };

  const userMenu: MenuProps['items'] = [
    ...(isMobile
      ? [
          {
            key: 'feedback',
            icon: <MessageOutlined />,
            label: <Badge dot={feedbackUnread > 0} offset={[6, 0]}>Góp ý & báo lỗi</Badge>,
            onClick: () => navigate(RoutePaths.feedback),
          },
          { key: 'help', icon: <QuestionCircleOutlined />, label: 'Hướng dẫn nhanh', onClick: onHelp },
          { key: 'reload', icon: <ReloadOutlined />, label: 'Tải lại dữ liệu', onClick: reload },
          { key: 'theme', icon: dark ? <SunOutlined /> : <MoonOutlined />, label: dark ? 'Giao diện sáng' : 'Giao diện tối', onClick: toggleTheme },
          { type: 'divider' as const },
        ]
      : []),
    { key: 'password', icon: <KeyOutlined />, label: 'Đổi mật khẩu', onClick: () => navigate(RoutePaths.changePassword) },
    { key: 'logout', icon: <LogoutOutlined />, label: 'Đăng xuất', danger: true, onClick: onLogout },
  ];

  return (
    <Layout.Header className="app-header" style={{ padding: isMobile ? '0 12px' : '0 24px' }}>
      <Tooltip title={isMobile ? undefined : toggleLabel} placement="bottomLeft">
        <Button
          className="hdr-btn"
          icon={isMobile ? <MenuOutlined /> : collapsed ? <MenuUnfoldOutlined /> : <MenuFoldOutlined />}
          aria-label={toggleLabel}
          aria-expanded={isMobile ? drawerOpen : !collapsed}
          aria-controls={isMobile ? undefined : 'app-sider'}
          onClick={onToggleNav}
        />
      </Tooltip>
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
      <div className="hdr-spacer" />
      {!isMobile && (
        <>
          <Tooltip title="Góp ý & báo lỗi">
            <Badge dot={feedbackUnread > 0} offset={[-6, 6]}>
              <Button className="hdr-btn" icon={<MessageOutlined />} aria-label="Góp ý và báo lỗi" onClick={() => navigate(RoutePaths.feedback)} />
            </Badge>
          </Tooltip>
          <Tooltip title="Hướng dẫn nhanh">
            <Button className="hdr-btn" icon={<QuestionCircleOutlined />} aria-label="Hướng dẫn nhanh" onClick={onHelp} />
          </Tooltip>
          <Tooltip title="Tải lại dữ liệu">
            <Button className="hdr-btn" icon={<ReloadOutlined />} aria-label="Tải lại dữ liệu" onClick={reload} />
          </Tooltip>
        </>
      )}
      {canExams && <ReviewBell />}
      {!isMobile && (
        <Tooltip title={dark ? 'Giao diện sáng' : 'Giao diện tối'}>
          <Button className="hdr-btn" icon={dark ? <SunOutlined /> : <MoonOutlined />} aria-label="Đổi giao diện sáng tối" onClick={toggleTheme} />
        </Tooltip>
      )}
      <Dropdown menu={{ items: userMenu }} trigger={['click']} placement="bottomRight">
        <button type="button" className="user-chip" aria-label={`Tài khoản ${profile.fullName}`}>
          {/* Điện thoại: chấm đỏ trên ảnh đại diện khi có phản hồi góp ý chưa đọc (nút Góp ý nằm trong menu này) */}
          <Badge dot={isMobile && feedbackUnread > 0} offset={[-4, 4]}>
            <span className="user-avatar" aria-hidden>
              {initialsOf(profile.fullName)}
            </span>
          </Badge>
          {!isMobile && (
            <span className="user-meta">
              <span className="user-name">{profile.fullName}</span>
              <span className="user-role">{profile.role}</span>
            </span>
          )}
        </button>
      </Dropdown>
      {!isMobile && (
        <Button className="logout-btn" icon={<LogoutOutlined />} onClick={onLogout}>
          Đăng xuất
        </Button>
      )}
    </Layout.Header>
  );
}
