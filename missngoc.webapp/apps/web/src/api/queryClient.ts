import { QueryClient } from '@tanstack/react-query';
import { store } from '../store';

export const queryClient = new QueryClient({
  defaultOptions: {
    queries: { retry: 1, refetchOnWindowFocus: false, staleTime: 10_000 },
  },
});

// Hết phiên bằng bất kỳ cách nào (nút Đăng xuất, API trả 401, đăng xuất ở trang Đổi mật khẩu) thì xoá dữ liệu
// đã tải, để người đăng nhập sau trên cùng máy không thấy học sinh, điểm của người trước.
let lastToken = store.getState().app.accessToken;
store.subscribe(() => {
  const token = store.getState().app.accessToken;
  if (token === lastToken) return;
  const ended = lastToken !== null && token === null;
  lastToken = token;
  if (ended) queryClient.clear();
});
