import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { App as AntApp, ConfigProvider } from 'antd';
import viVN from 'antd/locale/vi_VN';
import dayjs from 'dayjs';
import 'dayjs/locale/vi';
import React, { useEffect, useMemo } from 'react';
import ReactDOM from 'react-dom/client';
import { Provider } from 'react-redux';
import { BrowserRouter } from 'react-router-dom';
import { App } from './App';
import { store } from './store';
import './styles.css';
import { applyCssVars, buildAntdTheme } from './theme';
import { getThemeMode, useThemeMode } from './themeMode';
import { useReducedMotion } from './hooks/useReducedMotion';

dayjs.locale('vi');
applyCssVars(getThemeMode()); // đặt màu trước khi vẽ, tránh nháy giao diện sáng

const queryClient = new QueryClient({
  defaultOptions: {
    queries: { retry: 1, refetchOnWindowFocus: false, staleTime: 10_000 },
  },
});

function Root() {
  const mode = useThemeMode();
  const reducedMotion = useReducedMotion();
  useEffect(() => applyCssVars(mode), [mode]);
  const antdTheme = useMemo(() => buildAntdTheme(mode, reducedMotion), [mode, reducedMotion]);
  return (
    <Provider store={store}>
      <QueryClientProvider client={queryClient}>
        <ConfigProvider locale={viVN} theme={antdTheme}>
          <AntApp>
            <BrowserRouter future={{ v7_startTransition: true, v7_relativeSplatPath: true }}>
              <App />
            </BrowserRouter>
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
