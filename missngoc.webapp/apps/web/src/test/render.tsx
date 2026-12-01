import { QueryClientProvider } from '@tanstack/react-query';
import { render } from '@testing-library/react';
import { App } from 'antd';
import type { ReactElement } from 'react';
import { Provider } from 'react-redux';
import { createMemoryRouter, RouterProvider, type RouteObject } from 'react-router-dom';
import { queryClient } from '../api/queryClient';
import { loggedIn, store } from '../store';

export function loginAs(permissions: string[], id = 'u1') {
  store.dispatch(
    loggedIn({
      accessToken: `token-${id}`,
      profile: { id, username: id, fullName: 'Người dùng thử', role: 'STAFF', permissions, mustChangePassword: false },
    }),
  );
}

/** Dựng một màn hình với đủ các lớp bọc của app. `others`: các route khác để thử chuyển trang */
export function renderApp(element: ReactElement, others: RouteObject[] = [], { path = '/', at, children }: { path?: string; at?: string; children?: RouteObject[] } = {}) {
  const router = createMemoryRouter([{ path, element, children }, ...others], { initialEntries: [at ?? path] });
  const view = render(
    <Provider store={store}>
      <QueryClientProvider client={queryClient}>
        <App>
          <RouterProvider router={router} future={{ v7_startTransition: true }} />
        </App>
      </QueryClientProvider>
    </Provider>,
  );
  return { ...view, router };
}
