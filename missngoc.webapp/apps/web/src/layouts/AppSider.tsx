import { Layout, Menu } from 'antd';
import { useNavigate } from 'react-router-dom';
import { useNavItems } from './nav';

export function Brand({ compact }: { compact?: boolean }) {
  return (
    <div className={compact ? 'brand-row compact' : 'brand-row'}>
      <img src="/logo.webp" alt="" width={44} height={44} className="brand-logo" />
      {/* Luôn vẽ tên để nó mờ dần khi thu gọn thay vì biến mất đột ngột */}
      <span className="brand-name" aria-hidden={compact}>
        Ms Ngoc
      </span>
    </div>
  );
}

/** Menu điều hướng dùng chung cho cột bên trái (máy tính) và ngăn kéo (điện thoại) */
export function NavMenu({ collapsed, onNavigate }: { collapsed?: boolean; onNavigate?: () => void }) {
  const navigate = useNavigate();
  const { items, selected } = useNavItems();
  return (
    <nav aria-label="Điều hướng chính">
      <Menu
        mode="inline"
        inlineCollapsed={collapsed}
        selectedKeys={[selected]}
        items={items}
        onClick={({ key }) => {
          navigate(key);
          onNavigate?.();
        }}
        className="app-menu"
      />
    </nav>
  );
}

/** Cột menu bên trái trên máy tính, co / giãn mượt (styles.css: .app-sider) */
export function AppSider({ collapsed }: { collapsed: boolean }) {
  return (
    <Layout.Sider
      id="app-sider"
      width={260}
      collapsedWidth={84}
      collapsed={collapsed}
      theme="light"
      trigger={null}
      className={collapsed ? 'app-sider collapsed' : 'app-sider'}
    >
      <Brand compact={collapsed} />
      <NavMenu collapsed={collapsed} />
    </Layout.Sider>
  );
}
