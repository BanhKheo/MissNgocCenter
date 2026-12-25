import { act, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { beforeEach, describe, expect, it } from 'vitest';
import { loggedOut, store } from '../store';
import { loginAs, renderApp } from '../test/render';
import { hasUnsavedChanges, useUnsavedGuard } from './useUnsavedGuard';

function Editor({ dirty }: { dirty: boolean }) {
  useUnsavedGuard(dirty);
  return <p>Trang sửa</p>;
}

const open = (dirty: boolean) => renderApp(<Editor dirty={dirty} />, [{ path: '/other', element: <p>Trang khác</p> }]);
const asked = () => screen.findByText(/các thay đổi này sẽ mất/);
const unload = () => {
  const e = new Event('beforeunload', { cancelable: true });
  window.dispatchEvent(e);
  return e.defaultPrevented;
};

describe('useUnsavedGuard', () => {
  beforeEach(() => loginAs([]));

  it('chưa sửa gì thì không hỏi', async () => {
    const { router } = open(false);
    expect(hasUnsavedChanges()).toBe(false);
    expect(unload()).toBe(false);
    await act(() => router.navigate('/other'));
    expect(await screen.findByText('Trang khác')).toBeTruthy();
  });

  it('bấm Ở lại thì không rời trang', async () => {
    const user = userEvent.setup();
    const { router } = open(true);
    expect(hasUnsavedChanges()).toBe(true);
    expect(unload()).toBe(true);
    await act(() => router.navigate('/other'));
    await asked();
    await user.click(screen.getByRole('button', { name: 'Ở lại' }));
    expect(router.state.location.pathname).toBe('/');
    expect(screen.getByText('Trang sửa')).toBeTruthy();
  });

  it('bấm Rời trang thì đi và hết cảnh báo', async () => {
    const user = userEvent.setup();
    const { router } = open(true);
    await act(() => router.navigate('/other'));
    await asked();
    await user.click(screen.getByRole('button', { name: 'Rời trang' }));
    expect(await screen.findByText('Trang khác')).toBeTruthy();
    expect(hasUnsavedChanges()).toBe(false);
    expect(unload()).toBe(false);
  });

  it('hết phiên thì không giữ người dùng lại', async () => {
    const { router } = open(true);
    act(() => void store.dispatch(loggedOut()));
    await act(() => router.navigate('/other'));
    await waitFor(() => expect(router.state.location.pathname).toBe('/other'));
  });
});
