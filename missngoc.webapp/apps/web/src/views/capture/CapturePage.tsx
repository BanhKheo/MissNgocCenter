import { CameraOutlined, CheckCircleFilled, CloudUploadOutlined, SearchOutlined } from '@ant-design/icons';
import { useQueryClient } from '@tanstack/react-query';
import { Alert, App, Button, Empty, Flex, Input, Progress, Result, Select, Skeleton, Space, Tag } from 'antd';
import { useCallback, useEffect, useMemo, useState } from 'react';
import { useNavigate, useSearchParams } from 'react-router-dom';
import { RoutePaths } from '@missngoc/core';
import { qk, useClassOptions, useExam, useExams, useSubmissions } from '../../api/queries';
import type { SubmissionRow } from '../../api/types';
import { QueryError } from '../../components/LoadError';
import { StatusTag } from '../../components/StatusTag';
import { selectProfile, useAppSelector } from '../../store';
import { discardPhoto, enqueuePhoto, flushPhotos, usePhotoQueue } from '../../uploads/photoQueue';
import { formatDate } from '../../utils/format';
import { pressable } from '../../utils/rowProps';
import { matches } from '../../utils/text';
import { StudentCapture } from './StudentCapture';

function remember(key: string, value?: string) {
  try {
    if (value) localStorage.setItem(key, value);
    return localStorage.getItem(key) ?? undefined;
  } catch {
    return undefined;
  }
}

/**
 * Chụp bài (FR-CAP-01..09): chọn lớp → chọn bài kiểm tra → chạm học sinh → Chụp bài.
 * Tải xong tự chuyển sang học sinh kế tiếp chưa có ảnh.
 */
export function CapturePage() {
  const { message } = App.useApp();
  const navigate = useNavigate();
  const queryClient = useQueryClient();
  const [params] = useSearchParams();
  const paramExam = useExam(params.get('examId') ?? undefined);

  const classes = useClassOptions();
  const [classId, setClassId] = useState<string | undefined>(() => remember('capture.classId'));
  const [examId, setExamId] = useState<string | undefined>(() => params.get('examId') ?? undefined);
  const examsQuery = useExams({ page: 1, pageSize: 50, classId, status: 'OPEN' }, !!classId);
  // Bài nhập điểm tay không chụp ảnh
  const exams = useMemo(
    () => ({ ...examsQuery, data: examsQuery.data && { ...examsQuery.data, items: examsQuery.data.items.filter((e) => e.gradingMode === 'AI') } }),
    [examsQuery],
  );
  const subs = useSubmissions(examId, 15_000);

  const [currentId, setCurrentId] = useState<string | null>(null);
  const [keyword, setKeyword] = useState('');
  const [lastSaved, setLastSaved] = useState<{ studentId: string; name: string } | null>(null);
  const userId = useAppSelector(selectProfile)?.id;
  const pending = usePhotoQueue(userId);

  // Mở từ trang bài kiểm tra (?examId=): chọn đúng lớp của bài đó
  useEffect(() => {
    if (paramExam.data) setClassId(paramExam.data.class.id);
  }, [paramExam.data]);

  useEffect(() => {
    if (!classes.data?.length) return;
    if (!classId || !classes.data.some((c) => c.id === classId)) setClassId(classes.data[0].id);
  }, [classes.data, classId]);

  // Mặc định chọn bài gần nhất chưa chấm xong của lớp, và nhớ lựa chọn cho lần sau (FR-CAP-02)
  useEffect(() => {
    if (!classId || !exams.data) return;
    const list = exams.data.items;
    if (examId && list.some((e) => e.id === examId)) return;
    const saved = remember(`capture.exam.${classId}`);
    const pick =
      list.find((e) => e.id === saved) ?? list.find((e) => e.counts.NO_IMAGE > 0 || e.counts.UPLOADED > 0) ?? list[0];
    setExamId(pick?.id);
  }, [classId, exams.data, examId]);

  useEffect(() => {
    if (classId) remember('capture.classId', classId);
    if (classId && examId) remember(`capture.exam.${classId}`, examId);
  }, [classId, examId]);

  const rows = useMemo(() => (subs.data ?? []).filter((r) => r.inClass), [subs.data]);
  const pendingFor = useCallback((studentId: string) => pending.some((p) => p.studentId === studentId && p.examId === examId), [pending, examId]);
  const hasImage = useCallback((r: SubmissionRow) => r.imageCount > 0 || pendingFor(r.studentId), [pendingFor]);
  const present = rows.filter((r) => r.status !== 'ABSENT');
  const done = present.filter(hasImage).length;
  const current = rows.find((r) => r.studentId === currentId) ?? null;
  const exam = exams.data?.items.find((e) => e.id === examId);

  const refresh = useCallback(() => {
    if (!examId) return;
    void queryClient.invalidateQueries({ queryKey: qk.submissions(examId) });
    void queryClient.invalidateQueries({ queryKey: ['submissions'] });
    void queryClient.invalidateQueries({ queryKey: ['exams'] });
  }, [examId, queryClient]);

  /** Học sinh kế tiếp chưa có ảnh, tính từ học sinh vừa chụp */
  const nextAfter = useCallback(
    (studentId: string): SubmissionRow | null => {
      const start = rows.findIndex((r) => r.studentId === studentId);
      for (let i = 1; i <= rows.length; i++) {
        const r = rows[(start + i) % rows.length];
        if (r.studentId !== studentId && r.status !== 'ABSENT' && !hasImage(r)) return r;
      }
      return null;
    },
    [rows, hasImage],
  );

  const afterSaved = (row: SubmissionRow) => {
    setLastSaved({ studentId: row.studentId, name: row.fullName });
    const next = nextAfter(row.studentId);
    setCurrentId(next?.studentId ?? null);
    refresh();
  };

  // Mạng chập chờn: ảnh chờ trên máy và tự tải lại (FR-CAP-09); việc tải chạy trong AppLayout ở mọi trang
  const queueUpload = (row: SubmissionRow, blob: Blob) => {
    if (userId) void enqueuePhoto({ userId, examId: examId!, studentId: row.studentId, studentName: row.fullName, blob });
  };

  const filtered = rows.filter((r) => matches(keyword, r.fullName, r.studentCode));

  const waiting = pending.filter((p) => !p.error).length;
  const pendingTitle = [
    waiting > 0 && `${waiting} ảnh đang chờ, sẽ tự tải khi có mạng.`,
    waiting < pending.length && `${pending.length - waiting} ảnh bị lỗi, cần xử lý.`,
    pending.some((p) => p.id < 0) ? 'Đừng đóng trang này.' : 'Ảnh đã được giữ trên máy.',
  ]
    .filter(Boolean)
    .join(' ');

  const pendingBanner = pending.length > 0 && (
    <Alert
      type={pending.some((p) => p.error) ? 'error' : 'warning'}
      showIcon
      icon={<CloudUploadOutlined />}
      className="mb-12"
      title={pendingTitle}
      description={pending
        .filter((p) => p.error)
        .map((p) => (
          <div key={p.id}>
            {p.studentName}: {p.error}{' '}
            <Button size="small" type="link" onClick={() => void discardPhoto(p.id)}>
              Bỏ ảnh này
            </Button>
          </div>
        ))}
      action={
        <Button size="small" onClick={() => void flushPhotos(true)}>
          Thử ngay
        </Button>
      }
    />
  );

  if (current && examId && exam) {
    return (
      <>
        {pendingBanner}
        <StudentCapture
          key={current.studentId}
          exam={exam}
          row={current}
          rows={rows}
          pending={pendingFor(current.studentId)}
          lastSaved={lastSaved && lastSaved.studentId !== current.studentId ? lastSaved : null}
          onAddPage={(studentId) => setCurrentId(studentId)}
          onBack={() => setCurrentId(null)}
          onSkip={() => setCurrentId(nextAfter(current.studentId)?.studentId ?? null)}
          onUploaded={() => afterSaved(current)}
          onQueued={(blob) => {
            queueUpload(current, blob);
            message.warning('Chưa tải được: ảnh được giữ lại và sẽ tự tải khi có mạng');
            afterSaved(current);
          }}
          onChanged={refresh}
        />
      </>
    );
  }

  return (
    <div className="page-narrow">
      <h1 className="sr-only">Chụp bài</h1>
      {pendingBanner}
      <Space orientation="vertical" className="w-full" size={8}>
        <Select
          size="large"
          className="w-full"
          aria-label="Chọn lớp"
          placeholder="Chọn lớp"
          loading={classes.isLoading}
          // Mã lớp đã nhớ từ lần trước chưa có trong danh sách (đang tải) thì để trống, không hiện chuỗi mã
          value={classes.data?.some((c) => c.id === classId) ? classId : undefined}
          onChange={(v) => {
            setClassId(v);
            setExamId(undefined);
          }}
          options={(classes.data ?? []).map((c) => ({ value: c.id, label: c.label }))}
          showSearch={{ optionFilterProp: 'label' }}
        />
        <Select
          size="large"
          className="w-full"
          aria-label="Chọn bài kiểm tra"
          placeholder="Chọn bài kiểm tra"
          loading={exams.isLoading}
          value={examId}
          onChange={setExamId}
          notFoundContent="Lớp chưa có bài kiểm tra"
          options={(exams.data?.items ?? []).map((e) => ({
            value: e.id,
            label: `${e.title} · ${formatDate(e.examDate)}`,
          }))}
        />
      </Space>

      {!classes.isLoading && classes.data?.length === 0 && <Empty style={{ marginTop: 32 }} description="Chưa có lớp nào" />}

      {examId && (
        <>
          <div style={{ margin: '16px 0 8px' }}>
            <Flex justify="space-between" align="baseline">
              <span className="capture-progress-label">
                {done}/{present.length} đã có ảnh
              </span>
              <Button type="link" onClick={() => navigate(RoutePaths.examDetail(examId))} className="p-0">
                Mở trang chấm
              </Button>
            </Flex>
            <Progress aria-label="Số học sinh đã có ảnh" percent={present.length ? Math.round((done / present.length) * 100) : 0} showInfo={false} />
          </div>

          {present.length > 0 && done === present.length && (
            <Result
              status="success"
              title="Đã chụp đủ cả lớp"
              subTitle="Mở trang bài kiểm tra và bấm Chấm bài mới."
              extra={
                <Button type="primary" size="large" onClick={() => navigate(RoutePaths.examDetail(examId))}>
                  Mở trang chấm
                </Button>
              }
            />
          )}

          <Input
            size="large"
            allowClear
            prefix={<SearchOutlined />}
            aria-label="Tìm theo tên"
            placeholder="Tìm theo tên"
            value={keyword}
            onChange={(e) => setKeyword(e.target.value)}
            className="mb-8"
          />

          <QueryError query={subs} what="danh sách học sinh" className="mb-8" />
          {subs.isLoadingError ? null : subs.isLoading ? (
            <div role="status" aria-busy="true" aria-label="Đang tải danh sách học sinh">
              {[0, 1, 2, 3, 4].map((i) => (
                <Skeleton.Button key={i} active block className="capture-skeleton" />
              ))}
            </div>
          ) : rows.length === 0 ? (
            <Empty description="Lớp chưa có học sinh" />
          ) : (
            <Space orientation="vertical" className="w-full" size={6}>
              {filtered.map((r) => (
                <div key={r.studentId} className="capture-student" {...pressable(() => setCurrentId(r.studentId))}>
                  {hasImage(r) ? (
                    <CheckCircleFilled className="capture-student-icon done" />
                  ) : (
                    <CameraOutlined className="capture-student-icon" />
                  )}
                  <div style={{ flex: 1, minWidth: 0 }}>
                    <div className="capture-student-name">{r.fullName}</div>
                    <div className="muted capture-student-sub">
                      {r.studentCode}
                      {r.imageCount > 1 ? ` · ${r.imageCount} trang` : ''}
                    </div>
                  </div>
                  {pendingFor(r.studentId) ? <Tag color="orange">Chờ tải</Tag> : <StatusTag status={r.status} error={r.lastError} />}
                </div>
              ))}
            </Space>
          )}
        </>
      )}
    </div>
  );
}
