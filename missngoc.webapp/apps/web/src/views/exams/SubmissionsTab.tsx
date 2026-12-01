import {
  BookOutlined,
  CameraOutlined,
  CheckOutlined,
  DeleteOutlined,
  EditOutlined,
  EyeOutlined,
  FormOutlined,
  PictureOutlined,
  ReloadOutlined,
  UserAddOutlined,
  UserDeleteOutlined,
} from '@ant-design/icons';
import { App, Button, Flex, Input, Select, Space, Table, Tag } from 'antd';
import { useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { PMS, RoutePaths, SUBMISSION_STATUS_LABEL, type SubmissionStatus } from '@missngoc/core';
import { del, errorMessage, get, put } from '../../api/client';
import { useGradebookTemplate } from '../../api/queries';
import type { ExamRow, SubmissionDetail, SubmissionRow } from '../../api/types';
import { RowAction } from '../../components/buttons';
import { StatusTag } from '../../components/StatusTag';
import { useIsMobile } from '../../hooks/useIsMobile';
import { useCan } from '../../store';
import { clickableRow } from '../../utils/rowProps';
import { matches } from '../../utils/text';
import { GeneratePanel } from './GeneratePanel';
import { SubmissionStats } from './SubmissionStats';

/** Màu ô điểm theo tỉ lệ so với thang điểm: từ 80% xanh, từ 50% vàng, còn lại đỏ nhạt */
function scoreTone(score: number, max: number) {
  const ratio = max > 0 ? score / max : 0;
  return ratio >= 0.8 ? 'high' : ratio >= 0.5 ? 'mid' : 'low';
}

/** Xếp loại theo điểm quy về thang 10 */
function rating(score: number, max: number) {
  const s = max > 0 ? (score / max) * 10 : 0;
  return s >= 8 ? 'Giỏi' : s >= 6.5 ? 'Khá' : s >= 5 ? 'Trung bình' : 'Yếu';
}

type SortKey = 'name' | 'scoreDesc' | 'scoreAsc';

/** Tab Bài làm / Điểm: thống kê, tìm và lọc học sinh, chụp, đánh vắng, mở bài đã chấm */
export function SubmissionsTab({
  exam: e,
  rows: allRows,
  loading,
  onChanged,
}: {
  exam: ExamRow;
  rows: SubmissionRow[];
  loading: boolean;
  onChanged: () => void;
}) {
  const { id } = e;
  const navigate = useNavigate();
  const { message } = App.useApp();
  const isMobile = useIsMobile();
  const canExam = useCan(PMS.EXAM_AD);
  const canGrade = useCan(PMS.GRD_USER);
  const template = useGradebookTemplate();
  const attendanceCodes = template.data?.attendanceCodes ?? [];
  const [search, setSearch] = useState('');
  const [statusFilter, setStatusFilter] = useState<SubmissionStatus | 'ALL'>('ALL');
  const [sort, setSort] = useState<SortKey>('name');
  const manual = e.gradingMode === 'MANUAL';
  const open = e.status === 'OPEN';
  const needsReview = allRows.filter((s) => s.status === 'NEEDS_REVIEW');

  /** Đánh vắng hoặc bỏ đánh vắng. API từ chối khi học sinh đã có ảnh: lúc đó xoá ảnh trước */
  const setAbsent = async (r: SubmissionRow, absent: boolean) => {
    try {
      await put(`/exams/${id}/submissions/${r.studentId}/absent`, { absent });
      message.success(absent ? `Đã đánh vắng ${r.fullName}` : `Đã bỏ đánh vắng ${r.fullName}`);
      onChanged();
    } catch (err) {
      message.error(errorMessage(err));
    }
  };

  /** Xoá toàn bộ ảnh của bài: kết quả chấm cũ cũng mất, học sinh về "Chưa nộp" */
  const clearImages = async (r: SubmissionRow) => {
    if (!r.submissionId) return;
    try {
      const detail = await get<SubmissionDetail>(`/submissions/${r.submissionId}`);
      for (const img of detail.images) await del(`/submission-images/${img.id}`);
      message.success(`Đã xoá ảnh bài của ${r.fullName}`);
      onChanged();
    } catch (err) {
      message.error(errorMessage(err));
    }
  };

  const shownRows = allRows
    .filter((r) => (statusFilter === 'ALL' || r.status === statusFilter) && matches(search, r.fullName, r.studentCode))
    .sort((a, b) =>
      sort === 'name'
        ? a.fullName.localeCompare(b.fullName, 'vi')
        : sort === 'scoreDesc'
          ? (b.score ?? -1) - (a.score ?? -1)
          : (a.score ?? Infinity) - (b.score ?? Infinity),
    );
  const statusOptions = [
    { value: 'ALL', label: `Tất cả (${allRows.length})` },
    ...(Object.keys(SUBMISSION_STATUS_LABEL) as SubmissionStatus[])
      .map((s) => ({ s, n: allRows.filter((r) => r.status === s).length }))
      .filter(({ n }) => n > 0)
      .map(({ s, n }) => ({ value: s, label: `${SUBMISSION_STATUS_LABEL[s]} (${n})` })),
  ];

  const hasResult = (r: SubmissionRow) => !!r.submissionId && ['GRADED', 'NEEDS_REVIEW'].includes(r.status);

  return (
    <div>
      <SubmissionStats exam={e} rows={allRows} />
      {manual ? (
        <Flex gap={8} wrap align="center" className="mb-16">
          <Button type="primary" icon={<BookOutlined />} onClick={() => navigate(RoutePaths.classGradebook(e.class.id))}>
            Nhập điểm trong sổ điểm
          </Button>
          <span className="muted">Chạm vào ô điểm của từng học sinh để nhập, đánh vắng hoặc xoá.</span>
        </Flex>
      ) : (
        <Flex justify="space-between" align="flex-start" gap={12} wrap className="mb-16">
          <Space wrap>
            {canGrade && open && (
              <Button icon={<PictureOutlined />} onClick={() => navigate(`${RoutePaths.capture}?examId=${id}`)}>
                Tải cả xấp ảnh
              </Button>
            )}
            <Button type="text" className="btn-soft" icon={<ReloadOutlined />} onClick={onChanged}>
              Làm mới
            </Button>
            {canGrade && needsReview.length > 0 && (
              <Button icon={<FormOutlined />} onClick={() => navigate(RoutePaths.examReview(id))}>
                Duyệt ({needsReview.length})
              </Button>
            )}
          </Space>
          {(canGrade || canExam) && <GeneratePanel exam={e} canGenerate={canGrade && open} />}
        </Flex>
      )}
      <Flex gap={12} wrap className="toolbar">
        <Input
          allowClear
          aria-label="Tìm học sinh theo tên trên bài (không cần dấu)"
          placeholder="Tìm học sinh theo tên trên bài (không cần dấu)"
          style={{ width: 460, maxWidth: '100%' }}
          value={search}
          onChange={(ev) => setSearch(ev.target.value)}
        />
        <Select aria-label="Lọc theo trạng thái bài" value={statusFilter} onChange={setStatusFilter} options={statusOptions} style={{ minWidth: 200 }} />
        <Select
          aria-label="Sắp xếp danh sách"
          value={sort}
          onChange={setSort}
          style={{ minWidth: 190 }}
          options={[
            { value: 'name', label: 'Theo tên (A–Z)' },
            { value: 'scoreDesc', label: 'Điểm cao → thấp' },
            { value: 'scoreAsc', label: 'Điểm thấp → cao' },
          ]}
        />
      </Flex>
      <Table<SubmissionRow>
        rowKey="studentId"
        loading={loading}
        dataSource={shownRows}
        pagination={{ pageSize: 25, hideOnSinglePage: true, showSizeChanger: false }}
        scroll={{ x: true }}
        onRow={(r) => clickableRow(() => navigate(RoutePaths.submissionReview(id, r.submissionId!)), hasResult(r))}
        columns={[
          {
            title: 'Học sinh',
            dataIndex: 'fullName',
            width: 240,
            render: (v: string, r) => (
              <>
                <b className="nowrap">{v}</b> {!r.inClass && <Tag>Đã rời lớp</Tag>}
                {r.nameMismatch && <Tag color="orange">Tên trên bài khác</Tag>}
                <div className="cell-sub">{r.studentCode}</div>
              </>
            ),
          },
          // Bài gắn buổi học: điểm danh của buổi đó (có mặt / vắng)
          ...(e.session
            ? [
                {
                  title: 'Điểm danh',
                  key: 'attendance',
                  width: 130,
                  render: (_: unknown, r: SubmissionRow) => {
                    const c = attendanceCodes.find((x) => x.code === r.attendance);
                    if (!c) return <span className="muted">Chưa điểm danh</span>;
                    return <Tag color={c.present ? 'green' : 'red'}>{c.label}</Tag>;
                  },
                },
              ]
            : []),
          { title: 'Trạng thái', dataIndex: 'status', width: 140, render: (v: SubmissionStatus, r) => <StatusTag status={v} error={r.lastError} /> },
          {
            title: 'Điểm',
            dataIndex: 'score',
            width: 190,
            render: (v: number | null) =>
              v === null ? (
                ''
              ) : (
                <Space size={8}>
                  <span className={`score-badge ${scoreTone(v, e.maxScore)}`}>{v}</span>
                  <span className="muted">{rating(v, e.maxScore)}</span>
                </Space>
              ),
          },
          ...(manual
            ? []
            : [
                {
                  title: 'Câu đúng',
                  key: 'correct',
                  width: 110,
                  render: (_: unknown, r: SubmissionRow) => (r.correctCount === null ? '' : `${r.correctCount}/${e.questionCount}`),
                },
                {
                  title: 'Cần duyệt / ghi chú',
                  key: 'note',
                  width: 190,
                  render: (_: unknown, r: SubmissionRow) =>
                    r.uncertainCount > 0 ? (
                      <Tag color="gold">{r.uncertainCount} câu cần duyệt</Tag>
                    ) : r.reviewedBy ? (
                      <span className="muted">Duyệt: {r.reviewedBy}</span>
                    ) : (
                      <span className="muted">—</span>
                    ),
                },
                {
                  title: 'Bảng điểm',
                  key: 'gradebook',
                  width: 120,
                  render: (_: unknown, r: SubmissionRow) =>
                    r.status === 'GRADED' ? (
                      <span className="entered">
                        <CheckOutlined /> Đã vào
                      </span>
                    ) : r.status === 'NEEDS_REVIEW' ? (
                      <span className="muted">Chờ duyệt</span>
                    ) : (
                      <span className="muted">—</span>
                    ),
                },
              ]),
          ...(isMobile || manual || e.answerKeys.length < 2 ? [] : [{ title: 'Mã đề', dataIndex: 'versionCode', width: 80 }]),
          ...(manual
            ? []
            : [
                {
                  title: <span className="sr-only">Thao tác</span>,
                  key: 'actions',
                  width: 190,
                  render: (_: unknown, r: SubmissionRow) => (
                    <Space size={0} onClick={(ev) => ev.stopPropagation()}>
                      <RowAction
                        isRender={canGrade && open}
                        icon={<CameraOutlined className="cell-link" />}
                        label="Chụp bài"
                        onClick={() => navigate(`${RoutePaths.capture}?examId=${id}`)}
                      />
                      <RowAction
                        isRender={hasResult(r)}
                        icon={<EyeOutlined className="cell-link" />}
                        label="Xem bài đã chấm"
                        onClick={() => navigate(RoutePaths.submissionReview(id, r.submissionId!))}
                      />
                      <RowAction
                        isRender={canGrade && hasResult(r)}
                        icon={<EditOutlined />}
                        label="Sửa kết quả chấm"
                        onClick={() => navigate(RoutePaths.submissionReview(id, r.submissionId!))}
                      />
                      <RowAction
                        isRender={canGrade && open && r.status !== 'ABSENT'}
                        icon={<UserDeleteOutlined />}
                        label="Đánh vắng"
                        disabled={r.imageCount > 0}
                        confirm={{ title: `Đánh vắng ${r.fullName}?`, okText: 'Đánh vắng' }}
                        onClick={() => setAbsent(r, true)}
                      />
                      <RowAction isRender={canGrade && open && r.status === 'ABSENT'} icon={<UserAddOutlined />} label="Bỏ đánh vắng" onClick={() => setAbsent(r, false)} />
                      <RowAction
                        isRender={canGrade && open && r.imageCount > 0}
                        danger
                        icon={<DeleteOutlined />}
                        label="Xoá ảnh bài làm"
                        confirm={{ title: `Xoá ${r.imageCount} ảnh của ${r.fullName}?`, description: 'Kết quả chấm của bài này cũng bị xoá.', okText: 'Xoá' }}
                        onClick={() => clearImages(r)}
                      />
                    </Space>
                  ),
                },
              ]),
        ]}
      />
    </div>
  );
}
