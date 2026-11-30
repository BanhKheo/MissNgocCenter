import {
  AppstoreOutlined,
  AuditOutlined,
  BgColorsOutlined,
  CommentOutlined,
  RightOutlined,
  SafetyOutlined,
  TableOutlined,
  TeamOutlined,
  UserOutlined,
} from '@ant-design/icons';
import type { MenuProps } from 'antd';
import { useMemo } from 'react';
import { useLocation } from 'react-router-dom';
import { hasAnyPermission, PMS, RoutePaths } from '@missngoc/core';
import { SparkIcon } from '../components/SparkIcon';
import { selectProfile, useAppSelector } from '../store';

/** Cấu hình menu bên trái: nhóm, mục, quyền cần có để thấy mục */

type Item = { key: string; label: string; icon: React.ReactNode; perms: PMS[] };

export const VIEW_EXAMS = [PMS.EXAM_AD, PMS.GRD_USER, PMS.RPT_AD, PMS.RPT_USER, PMS.CLS_AD, PMS.ATT_USER];
export const VIEW_CLASSES = [PMS.CLS_AD, PMS.ATT_USER, PMS.EXAM_AD, PMS.GRD_USER, PMS.RPT_AD, PMS.RPT_USER];

const HOME: Item[] = [{ key: RoutePaths.home, label: 'Tổng quan', icon: <AppstoreOutlined />, perms: [...VIEW_EXAMS, ...VIEW_CLASSES] }];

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

/**
 * Mục menu người dùng được thấy và mục đang chọn theo đường dẫn.
 * Cùng một cấu trúc cho menu mở rộng và thu gọn để CSS chuyển mượt: khi thu gọn, tiêu đề nhóm co lại
 * thành đường kẻ mảnh (styles.css) và tên mục hiện trong tooltip khi rê chuột.
 */
export function useNavItems() {
  const permissions = useAppSelector(selectProfile)?.permissions;
  const { pathname } = useLocation();

  const allowed = useMemo(
    () =>
      GROUPS.map((g) => ({ label: g.label, items: g.items.filter((i) => i.perms.length === 0 || hasAnyPermission(permissions ?? [], i.perms)) })).filter(
        (g) => g.items.length,
      ),
    [permissions],
  );

  const items = useMemo<MenuProps['items']>(
    () =>
      allowed.map((g) => ({
        type: 'group' as const,
        label: g.label,
        children: g.items.map((i) => ({
          key: i.key,
          icon: i.icon,
          label: (
            <span className="nav-row">
              {i.label}
              <RightOutlined className="nav-chev" aria-hidden />
            </span>
          ),
        })),
      })),
    [allowed],
  );

  // Trang bài kiểm tra và chụp bài thuộc Quản lý lớp học
  const navPath = /^\/(exams|capture)/.test(pathname) ? RoutePaths.classes : pathname;
  const selected =
    allowed
      .flatMap((g) => g.items)
      .map((i) => i.key)
      .find((k) => (k === RoutePaths.home ? navPath === k : navPath.startsWith(k))) ?? '';

  return { items, selected };
}
