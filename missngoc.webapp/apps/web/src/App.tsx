import { Navigate, Route, Routes } from 'react-router-dom';
import { PMS, RoutePaths } from '@missngoc/core';
import { AuthRehydrator } from './auth/AuthRehydrator';
import { RequireAuth, RequirePermission } from './auth/guards';
import { PhoneQr } from './components/PhoneQr';
import { useIsMobile } from './hooks/useIsMobile';
import { AppLayout } from './layouts/AppLayout';
import { useCan } from './store';
import { AuditLogsPage } from './views/admin/AuditLogsPage';
import { GradebookSettingsPage } from './views/admin/GradebookSettingsPage';
import { ReportTemplatePage } from './views/admin/ReportTemplatePage';
import { RolesPage } from './views/admin/RolesPage';
import { AiAssistantPage } from './views/admin/AiAssistantPage';
import { UsersPage } from './views/admin/UsersPage';
import { ChangePasswordPage } from './views/auth/ChangePasswordPage';
import { LoginPage } from './views/auth/LoginPage';
import { CapturePage } from './views/capture/CapturePage';
import { ClassDetailPage } from './views/classes/ClassDetailPage';
import { ClassListPage } from './views/classes/ClassListPage';
import { SessionPage } from './views/classes/SessionPage';
import { DashboardPage } from './views/dashboard/DashboardPage';
import { ExamDetailPage } from './views/exams/ExamDetailPage';
import { ExamDslPage } from './views/exams/ExamDslPage';
import { ExamListPage } from './views/exams/ExamListPage';
import { GradebookPage } from './views/gradebook/GradebookPage';
import { ReportPage } from './views/report/ReportPage';
import { ReviewQueuePage } from './views/review/ReviewQueuePage';
import { SubmissionReviewPage } from './views/review/SubmissionReviewPage';
import { FeedbackPage } from './views/support/FeedbackPage';

const VIEW_EXAMS = [PMS.EXAM_AD, PMS.GRD_USER, PMS.RPT_AD, PMS.RPT_USER, PMS.CLS_AD, PMS.ATT_USER];
const VIEW_CLASSES = [PMS.CLS_AD, PMS.ATT_USER, PMS.EXAM_AD, PMS.GRD_USER, PMS.RPT_AD, PMS.RPT_USER];

/** Màn hình đầu: giáo vụ trên điện thoại vào thẳng Chụp bài (FR-CAP-01) */
function Home() {
  const isMobile = useIsMobile();
  const canCapture = useCan(PMS.GRD_USER);
  const canView = useCan(...VIEW_EXAMS, ...VIEW_CLASSES);
  const canUsers = useCan(PMS.USER_AD);
  if (canCapture && isMobile) return <Navigate to={RoutePaths.capture} replace />;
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
          <Route path="exams/new/dsl" element={<RequirePermission any={[PMS.EXAM_AD]}><ExamDslPage /></RequirePermission>} />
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
