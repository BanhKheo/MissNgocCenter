import { keepPreviousData, useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { del, get, patch, post, put } from './client';
import type {
  AiSettings,
  AiStatus,
  AiUsage,
  AnswerKeyGrid,
  AssessmentCategory,
  AuditLogRow,
  ClassRow,
  ExamRow,
  FeedbackDetail,
  FeedbackList,
  Gradebook,
  GradebookTemplate,
  GradingRunProgress,
  Option,
  Paged,
  PermissionGroup,
  QuestionStatsVersion,
  ReportGrid,
  ReportTemplateConfig,
  RoleDetail,
  RoleRow,
  SessionDetail,
  SessionRow,
  StudentRow,
  SubmissionDetail,
  SubmissionRow,
  UserRow,
} from './types';

export const qk = {
  classes: (params?: object) => ['classes', params ?? {}] as const,
  classOptions: ['classes', 'options'] as const,
  class: (id: string) => ['classes', id] as const,
  students: (classId: string) => ['classes', classId, 'students'] as const,
  sessions: (classId: string) => ['classes', classId, 'sessions'] as const,
  session: (sessionId: string) => ['class-sessions', sessionId] as const,
  exams: (params?: object) => ['exams', params ?? {}] as const,
  exam: (id: string) => ['exams', id] as const,
  answerKeys: (examId: string) => ['exams', examId, 'answer-keys'] as const,
  submissions: (examId: string) => ['exams', examId, 'submissions'] as const,
  submission: (id: string) => ['submissions', id] as const,
  report: (examId: string) => ['exams', examId, 'report'] as const,
  stats: (examId: string) => ['exams', examId, 'stats'] as const,
  latestRun: (examId: string) => ['exams', examId, 'grading-runs', 'latest'] as const,
  users: (params?: object) => ['users', params ?? {}] as const,
  userOptions: ['users', 'options'] as const,
  roles: ['roles'] as const,
  roleOptions: ['roles', 'options'] as const,
  role: (id: string) => ['roles', id] as const,
  permissions: ['permissions'] as const,
  auditLogs: (params?: object) => ['audit-logs', params ?? {}] as const,
  reportTemplate: ['report-template'] as const,
  gradebook: (classId: string, params?: object) => ['classes', classId, 'gradebook', params ?? {}] as const,
  categories: ['assessment-categories'] as const,
  gradebookTemplate: ['gradebook-template'] as const,
  feedback: (params?: object) => ['feedback', params ?? {}] as const,
  feedbackItem: (id: string) => ['feedback', 'item', id] as const,
  feedbackUnread: ['feedback', 'unread'] as const,
  aiStatus: ['ai', 'status'] as const,
  aiUsage: (month?: string) => ['ai', 'usage', month ?? 'current'] as const,
  aiSettings: ['ai', 'settings'] as const,
};

// ───── Lớp, học sinh ─────
export const useClasses = (
  params: { page: number; pageSize: number; keyword?: string; status?: string; teacherId?: string; todayOnly?: boolean },
  enabled = true,
) =>
  useQuery({ queryKey: qk.classes(params), queryFn: () => get<Paged<ClassRow>>('/classes', { params }), placeholderData: keepPreviousData, enabled });

export const useClassOptions = () => useQuery({ queryKey: qk.classOptions, queryFn: () => get<Option[]>('/classes/options') });

export const useClass = (id: string) => useQuery({ queryKey: qk.class(id), queryFn: () => get<ClassRow>(`/classes/${id}`) });

export const useStudents = (classId: string | undefined, includeLeft = false) =>
  useQuery({
    queryKey: [...qk.students(classId ?? ''), { includeLeft }],
    queryFn: () => get<StudentRow[]>(`/classes/${classId}/students`, { params: includeLeft ? { includeLeft: true } : undefined }),
    enabled: !!classId,
  });

export const useSessions = (classId: string | undefined) =>
  useQuery({ queryKey: qk.sessions(classId ?? ''), queryFn: () => get<SessionRow[]>(`/classes/${classId}/sessions`), enabled: !!classId });

export const useSession = (sessionId: string | undefined) =>
  useQuery({ queryKey: qk.session(sessionId ?? ''), queryFn: () => get<SessionDetail>(`/class-sessions/${sessionId}`), enabled: !!sessionId });

// ───── Bài kiểm tra ─────
export const useExams = (params: { page: number; pageSize: number; classId?: string; keyword?: string; status?: string }, enabled = true) =>
  useQuery({
    queryKey: qk.exams(params),
    queryFn: () => get<Paged<ExamRow>>('/exams', { params }),
    placeholderData: keepPreviousData,
    enabled,
  });

export const useExam = (id: string | undefined) =>
  useQuery({ queryKey: qk.exam(id ?? ''), queryFn: () => get<ExamRow>(`/exams/${id}`), enabled: !!id });

export const useAnswerKeys = (examId: string, enabled = true) =>
  useQuery({ queryKey: qk.answerKeys(examId), queryFn: () => get<AnswerKeyGrid[]>(`/exams/${examId}/answer-keys`), enabled });

export const useSubmissions = (examId: string | undefined, refetchInterval?: number | false) =>
  useQuery({
    queryKey: qk.submissions(examId ?? ''),
    queryFn: () => get<SubmissionRow[]>(`/exams/${examId}/submissions`),
    enabled: !!examId,
    refetchInterval,
  });

export const useSubmission = (id: string | undefined) =>
  useQuery({ queryKey: qk.submission(id ?? ''), queryFn: () => get<SubmissionDetail>(`/submissions/${id}`), enabled: !!id });

export const useLatestRun = (examId: string, enabled = true) =>
  useQuery({
    queryKey: qk.latestRun(examId),
    queryFn: () => get<GradingRunProgress | null>(`/exams/${examId}/grading-runs/latest`),
    enabled,
  });

export const useReport = (examId: string) =>
  useQuery({ queryKey: qk.report(examId), queryFn: () => get<ReportGrid>(`/exams/${examId}/report`) });

export const useStats = (examId: string, enabled = true) =>
  useQuery({ queryKey: qk.stats(examId), queryFn: () => get<QuestionStatsVersion[]>(`/exams/${examId}/stats`), enabled });

// ───── Tài khoản, vai trò ─────
export const useUsers = (params: { page: number; pageSize: number; keyword?: string }) =>
  useQuery({ queryKey: qk.users(params), queryFn: () => get<Paged<UserRow>>('/iam/users', { params }), placeholderData: keepPreviousData });

export const useUserOptions = (enabled = true) =>
  useQuery({
    queryKey: qk.userOptions,
    queryFn: () => get<(Option & { role: string })[]>('/iam/users/options'),
    enabled,
  });

export const useRoles = () => useQuery({ queryKey: qk.roles, queryFn: () => get<RoleRow[]>('/iam/roles') });

export const useRoleOptions = () =>
  useQuery({ queryKey: qk.roleOptions, queryFn: () => get<(Option & { name: string })[]>('/iam/roles/options') });

export const useRole = (id: string | null) =>
  useQuery({ queryKey: qk.role(id ?? ''), queryFn: () => get<RoleDetail>(`/iam/roles/${id}`), enabled: !!id });

export const usePermissions = () =>
  useQuery({ queryKey: qk.permissions, queryFn: () => get<PermissionGroup[]>('/iam/permissions') });

export const useAuditLogs = (params: { page: number; pageSize: number; keyword?: string }) =>
  useQuery({
    queryKey: qk.auditLogs(params),
    queryFn: () => get<Paged<AuditLogRow>>('/audit-logs', { params }),
    placeholderData: keepPreviousData,
  });

export const useReportTemplate = () =>
  useQuery({ queryKey: qk.reportTemplate, queryFn: () => get<ReportTemplateConfig>('/report-templates/default') });

// ───── Sổ điểm ─────
export const useGradebook = (classId: string, params: { from?: string; to?: string }) =>
  useQuery({
    queryKey: qk.gradebook(classId, params),
    queryFn: () => get<Gradebook>(`/classes/${classId}/gradebook`, { params }),
    placeholderData: keepPreviousData,
  });

export const useCategories = () => useQuery({ queryKey: qk.categories, queryFn: () => get<AssessmentCategory[]>('/assessment-categories') });

export const useGradebookTemplate = () =>
  useQuery({ queryKey: qk.gradebookTemplate, queryFn: () => get<GradebookTemplate>('/gradebook-template') });

// ───── Góp ý & báo lỗi ─────
export const useFeedback = (params: { page: number; pageSize: number; scope: 'mine' | 'all'; keyword?: string; status?: string; type?: string }) =>
  useQuery({ queryKey: qk.feedback(params), queryFn: () => get<FeedbackList>('/feedback', { params }), placeholderData: keepPreviousData });

export const useFeedbackItem = (id: string | null) =>
  useQuery({ queryKey: qk.feedbackItem(id ?? ''), queryFn: () => get<FeedbackDetail>(`/feedback/${id}`), enabled: !!id });

/** Số góp ý của mình có phản hồi chưa xem, cho chấm đỏ trên menu */
export const useFeedbackUnread = () =>
  useQuery({ queryKey: qk.feedbackUnread, queryFn: () => get<{ count: number }>('/feedback/unread-count'), refetchInterval: 60_000 });

// ───── Trợ lý AI ─────
export const useAiStatus = () => useQuery({ queryKey: qk.aiStatus, queryFn: () => get<AiStatus>('/assistant/status'), staleTime: 30_000 });

export const useAiUsage = (month?: string) =>
  useQuery({ queryKey: qk.aiUsage(month), queryFn: () => get<AiUsage>('/ai/usage', { params: { month } }), placeholderData: keepPreviousData });

export const useAiSettings = () => useQuery({ queryKey: qk.aiSettings, queryFn: () => get<AiSettings>('/ai/settings') });

/** Mutation dùng chung: gọi API rồi làm mới các query liên quan */
export function useApiMutation<TVars, TResult = unknown>(
  fn: (vars: TVars) => Promise<TResult>,
  invalidate: readonly (readonly unknown[])[] = [],
) {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: fn,
    onSuccess: async () => {
      await Promise.all(invalidate.map((key) => qc.invalidateQueries({ queryKey: key })));
    },
  });
}

export const api = { get, post, put, patch, del };
