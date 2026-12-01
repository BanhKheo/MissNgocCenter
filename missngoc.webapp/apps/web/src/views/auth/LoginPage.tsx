import { LockOutlined, UserOutlined } from '@ant-design/icons';
import { Alert, Button, Form, Input } from 'antd';
import { useState } from 'react';
import { Navigate, useLocation, useNavigate } from 'react-router-dom';
import { RoutePaths } from '@missngoc/core';
import { errorMessage, post } from '../../api/client';
import type { LoginResponse } from '../../api/types';
import { loggedIn, selectProfile, useAppDispatch, useAppSelector } from '../../store';
import { LoginArt } from './LoginArt';

// Chỉ có username và mật khẩu do Admin cấp. Không có đăng ký, không có email (FR-AUTH-01)
export function LoginPage() {
  const dispatch = useAppDispatch();
  const navigate = useNavigate();
  const location = useLocation();
  const profile = useAppSelector(selectProfile);
  const [error, setError] = useState<string | null>(null);
  const [loading, setLoading] = useState(false);

  if (profile) return <Navigate to={profile.mustChangePassword ? RoutePaths.changePassword : RoutePaths.home} replace />;

  const onFinish = async (values: { username: string; password: string }) => {
    setLoading(true);
    setError(null);
    try {
      const res = await post<LoginResponse>('/auth/login', values);
      dispatch(loggedIn({ accessToken: res.accessToken, profile: res.user }));
      const from = (location.state as { from?: string } | null)?.from;
      navigate(res.user.mustChangePassword ? RoutePaths.changePassword : (from ?? RoutePaths.home), { replace: true });
    } catch (err) {
      setError(errorMessage(err));
    } finally {
      setLoading(false);
    }
  };

  return (
    <main className="login">
      <LoginArt />
      <div className="login-side">
        <div className="login-form">
          <img src="/logo.webp" alt="" className="login-logo" />
          <h1 className="login-title">Ms Ngoc</h1>
          <p className="login-tagline">Chấm bài trắc nghiệm</p>
          {error && <Alert type="error" showIcon title={error} className="mb-16" />}
          <Form layout="vertical" onFinish={onFinish} requiredMark={false} size="large">
            <Form.Item name="username" label="Tên đăng nhập" rules={[{ required: true, message: 'Nhập tên đăng nhập' }]}>
              <Input prefix={<UserOutlined />} autoCapitalize="none" autoCorrect="off" autoComplete="username" />
            </Form.Item>
            <Form.Item name="password" label="Mật khẩu" rules={[{ required: true, message: 'Nhập mật khẩu' }]}>
              <Input.Password prefix={<LockOutlined />} autoComplete="current-password" />
            </Form.Item>
            <Button type="primary" htmlType="submit" block loading={loading}>
              Đăng nhập
            </Button>
          </Form>
          <p className="muted mt-16">Quên mật khẩu? Liên hệ Admin</p>
        </div>
      </div>
    </main>
  );
}
