import { App } from 'antd';
import { useEffect } from 'react';
import { useBlocker } from 'react-router-dom';
import { store } from '../store';

const dirtyPages = new Set<symbol>();

/** Có trang nào đang còn thay đổi chưa lưu (nút Đăng xuất hỏi lại trước khi thoát) */
export const hasUnsavedChanges = () => dirtyPages.size > 0;

export const UNSAVED_CONFIRM = {
  title: 'Còn thay đổi chưa lưu',
  content: 'Nếu rời đi bây giờ, các thay đổi này sẽ mất.',
  okButtonProps: { danger: true },
  cancelText: 'Ở lại',
};

/**
 * Còn thay đổi chưa lưu thì hỏi lại trước khi sang trang khác, đăng xuất, đóng hoặc tải lại tab.
 * Hết phiên (API trả 401) thì không giữ người dùng lại, vì trang không còn lưu được nữa.
 */
export function useUnsavedGuard(dirty: boolean) {
  const { modal } = App.useApp();

  useEffect(() => {
    if (!dirty) return;
    const key = Symbol();
    const warn = (e: BeforeUnloadEvent) => {
      e.preventDefault();
      e.returnValue = '';
    };
    dirtyPages.add(key);
    window.addEventListener('beforeunload', warn);
    return () => {
      dirtyPages.delete(key);
      window.removeEventListener('beforeunload', warn);
    };
  }, [dirty]);

  const blocker = useBlocker(
    ({ currentLocation, nextLocation }) =>
      dirty && store.getState().app.accessToken !== null && currentLocation.pathname !== nextLocation.pathname,
  );

  useEffect(() => {
    if (blocker.state !== 'blocked') return;
    const dialog = modal.confirm({
      ...UNSAVED_CONFIRM,
      okText: 'Rời trang',
      onOk: () => blocker.proceed(),
      onCancel: () => blocker.reset(),
    });
    return () => dialog.destroy();
  }, [blocker, modal]);
}
