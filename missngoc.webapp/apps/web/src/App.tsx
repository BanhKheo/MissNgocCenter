import { lazy } from 'react';
import { Navigate, Route, Routes } from 'react-router-dom';
import { PMS, RoutePaths } from '@missngoc/core';
import { AuthRehydrator } from './auth/AuthRehydrator';
import { RequireAuth, RequirePermission } from './auth/guards';
import { PhoneQr } from './components/PhoneQr';
import { AppLayout } from './layouts/AppLayout';
import { useCan } from './store';
import { ChangePasswordPage } from './views/auth/ChangePasswordPage';
import { LoginPage } from './views/auth/LoginPage';

// Mỗi trang tải riêng khi mở lần đầu (code splitting): lần mở app đầu tiên không phải tải cả trình soạn ExamDSL,
// trang quản trị... Đăng nhập và đổi mật khẩu tải sẵn vì là màn hình đầu tiên.
const page = <K extends string>(load: () => Promise<Record<K, React.ComponentType>>, name: K) =>
  lazy(() => load().then((m) => ({ default: m[name] })));

const AuditLogsPage = page(() => import('./views/admin/AuditLogsPage'), 'AuditLogsPage');
const GradebookSettingsPage = page(() => import('./views/admin/GradebookSettingsPage'), 'GradebookSettingsPage');
const ReportTemplatePage = page(() => import('./views/admin/ReportTemplatePage'), 'ReportTemplatePage');
const RolesPage = page(() => import('./views/admin/RolesPage'), 'RolesPage');
const AiAssistantPage = page(() => import('./views/admin/AiAssistantPage'), 'AiAssistantPage');
const UsersPage = page(() => import('./views/admin/UsersPage'), 'UsersPage');
const CapturePage = page(() => import('./views/capture/CapturePage'), 'CapturePage');
const ClassDetailPage = page(() => import('./views/classes/ClassDetailPage'), 'ClassDetailPage');
const ClassListPage = page(() => import('./views/classes/ClassListPage'), 'ClassListPage');
const SessionPage = page(() => import('./views/classes/SessionPage'), 'SessionPage');
const DashboardPage = page(() => import('./views/dashboard/DashboardPage'), 'DashboardPage');
const ExamDetailPage = page(() => import('./views/exams/ExamDetailPage'), 'ExamDetailPage');
const ExamDslPage = page(() => import('./views/exams/ExamDslPage'), 'ExamDslPage');
const ExamListPage = page(() => import('./views/exams/ExamListPage'), 'ExamListPage');
const GradebookPage = page(() => import('./views/gradebook/GradebookPage'), 'GradebookPage');
const ReportPage = page(() => import('./views/report/ReportPage'), 'ReportPage');
const ReviewQueuePage = page(() => import('./views/review/ReviewQueuePage'), 'ReviewQueuePage');
const SubmissionReviewPage = page(() => import('./views/review/SubmissionReviewPage'), 'SubmissionReviewPage');
const FeedbackPage = page(() => import('./views/support/FeedbackPage'), 'FeedbackPage');

const VIEW_EXAMS = [PMS.EXAM_AD, PMS.GRD_USER, PMS.RPT_AD, PMS.RPT_USER, PMS.CLS_AD, PMS.ATT_USER];
const VIEW_CLASSES = [PMS.CLS_AD, PMS.ATT_USER, PMS.EXAM_AD, PMS.GRD_USER, PMS.RPT_AD, PMS.RPT_USER];

/** Màn hình đầu: Dashboard. Chụp bài mở từ trang bài kiểm tra trong Quản lý lớp học */
function Home() {
  const canView = useCan(...VIEW_EXAMS, ...VIEW_CLASSES);
  const canUsers = useCan(PMS.USER_AD);
  if (canView) return <DashboardPage />;
  if (canUsers) return <Navigate to={RoutePaths.users} replace />;
  return <Navigate to={RoutePaths.exams} replace />;
}

export function App() {
  return (
    <AuthRehydrator>
      <Routes>
        <Route path={RoutePaths.login} element={<LoginPage />} />
        <Route path={RoutePaths.changePassword} element={<ChangePasswordPage />} />
        <Route
          element={
            <RequireAuth>
              <AppLayout />
            </RequireAuth>
          }
        >
          <Route index element={<Home />} />
          <Route path="capture" element={<RequirePermission any={[PMS.GRD_USER]}><CapturePage /></RequirePermission>} />
          <Route path="classes" element={<RequirePermission any={VIEW_CLASSES}><ClassListPage /></RequirePermission>} />
          <Route path="classes/:id" element={<RequirePermission any={VIEW_CLASSES}><ClassDetailPage /></RequirePermission>} />
          <Route path="classes/:id/gradebook" element={<RequirePermission any={VIEW_CLASSES}><GradebookPage /></RequirePermission>} />
          <Route path="classes/:id/sessions/:sessionId" element={<RequirePermission any={VIEW_CLASSES}><SessionPage /></RequirePermission>} />
          <Route path="exams" element={<RequirePermission any={VIEW_EXAMS}><ExamListPage /></RequirePermission>} />
          <Route path="exams/:id" element={<RequirePermission any={VIEW_EXAMS}><ExamDetailPage /></RequirePermission>} />
          <Route path="exams/:id/dsl" element={<RequirePermission any={[PMS.EXAM_AD]}><ExamDslPage /></RequirePermission>} />
          <Route path="exams/:id/review" element={<RequirePermission any={[PMS.GRD_USER]}><ReviewQueuePage /></RequirePermission>} />
          <Route
            path="exams/:id/review/:submissionId"
            element={<RequirePermission any={[PMS.GRD_USER, PMS.EXAM_AD, PMS.RPT_AD, PMS.RPT_USER]}><SubmissionReviewPage /></RequirePermission>}
          />
          <Route path="exams/:id/report" element={<RequirePermission any={[PMS.RPT_AD, PMS.RPT_USER]}><ReportPage /></RequirePermission>} />
          <Route path="admin/users" element={<RequirePermission any={[PMS.USER_AD]}><UsersPage /></RequirePermission>} />
          <Route path="admin/roles" element={<RequirePermission any={[PMS.USER_AD]}><RolesPage /></RequirePermission>} />
          <Route path="admin/audit-logs" element={<RequirePermission any={[PMS.SYS_AD]}><AuditLogsPage /></RequirePermission>} />
          <Route path="admin/report-template" element={<RequirePermission any={[PMS.SYS_AD]}><ReportTemplatePage /></RequirePermission>} />
          <Route path="admin/gradebook" element={<RequirePermission any={[PMS.SYS_AD]}><GradebookSettingsPage /></RequirePermission>} />
          <Route path="admin/ai" element={<RequirePermission any={[PMS.SYS_AD]}><AiAssistantPage /></RequirePermission>} />
          <Route path="feedback" element={<FeedbackPage />} />
          <Route path="*" element={<Navigate to="/" replace />} />
        </Route>
      </Routes>
      <PhoneQr />
    </AuthRehydrator>
  );
}
