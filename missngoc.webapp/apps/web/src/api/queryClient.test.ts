import { expect, it } from 'vitest';
import { loggedOut, store } from '../store';
import { loginAs } from '../test/render';
import { queryClient } from './queryClient';

it('hết phiên thì xoá dữ liệu đã tải, người đăng nhập sau không thấy', () => {
  loginAs([]);
  queryClient.setQueryData(['students'], ['An']);
  store.dispatch(loggedOut());
  expect(queryClient.getQueryData(['students'])).toBeUndefined();
});

it('đang đăng nhập thì giữ dữ liệu', () => {
  loginAs([]);
  queryClient.setQueryData(['students'], ['An']);
  loginAs([]);
  expect(queryClient.getQueryData(['students'])).toEqual(['An']);
});
