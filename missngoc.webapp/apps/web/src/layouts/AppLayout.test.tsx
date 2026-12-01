import { act, screen } from '@testing-library/react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { PMS } from '@missngoc/core';
import * as client from '../api/client';
import { loginAs, renderApp } from '../test/render';
import { AppLayout } from './AppLayout';

const desktop = window.matchMedia;
const setPhone = (phone: boolean) => {
  window.matchMedia = (q) => ({ ...desktop(q), matches: phone && q.includes('max-width: 767px') });
};

const pages = [
  { index: true, element: <p>Trang tổng quan</p> },
  { path: 'capture', element: <p>Trang chụp bài</p> },
  { path: 'classes', element: <p>Trang lớp học</p> },
];
const open = (at: string) => renderApp(<AppLayout />, [], { at, children: pages });
const go = (router: ReturnType<typeof open>['router'], to: string) => act(() => router.navigate(to));

describe('màn hình đầu trên điện thoại (FR-CAP-01)', () => {
  beforeEach(() => void vi.spyOn(client, 'get').mockResolvedValue({ count: 0, items: [] } as never));
  afterEach(() => {
    window.matchMedia = desktop;
  });

  it('người chấm bài vào thẳng Chụp bài, sau đó vẫn mở được Tổng quan', async () => {
    setPhone(true);
    loginAs([PMS.GRD_USER]);
    const { router } = open('/');
    expect(await screen.findByText('Trang chụp bài')).toBeTruthy();
    await go(router, '/');
    expect(await screen.findByText('Trang tổng quan')).toBeTruthy();
  });

  it('mở thẳng trang khác thì không bị chuyển, về Tổng quan cũng không', async () => {
    setPhone(true);
    loginAs([PMS.GRD_USER]);
    const { router } = open('/classes');
    expect(await screen.findByText('Trang lớp học')).toBeTruthy();
    await go(router, '/');
    expect(await screen.findByText('Trang tổng quan')).toBeTruthy();
  });

  it('không có quyền chấm bài thì vào Tổng quan', async () => {
    setPhone(true);
    loginAs([PMS.ATT_USER]);
    open('/');
    expect(await screen.findByText('Trang tổng quan')).toBeTruthy();
  });

  it('máy tính thì vào Tổng quan', async () => {
    setPhone(false);
    loginAs([PMS.GRD_USER]);
    open('/');
    expect(await screen.findByText('Trang tổng quan')).toBeTruthy();
  });
});
