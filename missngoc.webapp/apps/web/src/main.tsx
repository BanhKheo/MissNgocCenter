import { QueryClientProvider } from '@tanstack/react-query';
import { App as AntApp, ConfigProvider } from 'antd';
import viVN from 'antd/locale/vi_VN';
import dayjs from 'dayjs';
import 'dayjs/locale/vi';
import React, { useMemo } from 'react';
import ReactDOM from 'react-dom/client';
import { Provider } from 'react-redux';
import { createBrowserRouter, RouterProvider } from 'react-router-dom';
import { App } from './App';
import { queryClient } from './api/queryClient';
import { RouterCrash } from './components/RouteBoundary';
import { store } from './store';
import '@fontsource-variable/baloo-2/wght.css';
import '@fontsource/be-vietnam-pro/400.css';
import '@fontsource/be-vietnam-pro/500.css';
import '@fontsource/be-vietnam-pro/600.css';
import '@fontsource/be-vietnam-pro/700.css';
import './styles.css';
import { applyCssVars, buildAntdTheme } from './theme';
import { useReducedMotion } from './hooks/useReducedMotion';

dayjs.locale('vi');
applyCssVars(); // đặt màu trước khi vẽ

// Data router để dùng được useBlocker (hỏi lại khi còn thay đổi chưa lưu); các route vẫn khai báo trong App
const router = createBrowserRouter([{ path: '*', element: <App />, errorElement: <RouterCrash /> }], {
  future: {
    v7_relativeSplatPath: true,
    v7_fetcherPersist: true,
    v7_normalizeFormMethod: true,
    v7_partialHydration: true,
    v7_skipActionErrorRevalidation: true,
  },
});

function Root() {
  const reducedMotion = useReducedMotion();
  const antdTheme = useMemo(() => buildAntdTheme(reducedMotion), [reducedMotion]);
  return (
    <Provider store={store}>
      <QueryClientProvider client={queryClient}>
        <ConfigProvider locale={viVN} theme={antdTheme}>
          <AntApp>
            <RouterProvider router={router} future={{ v7_startTransition: true }} />
          </AntApp>
        </ConfigProvider>
      </QueryClientProvider>
    </Provider>
  );
}

ReactDOM.createRoot(document.getElementById('root')!).render(
  <React.StrictMode>
    <Root />
  </React.StrictMode>,
);
