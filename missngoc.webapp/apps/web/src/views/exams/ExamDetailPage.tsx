import {
  BookOutlined,
  CameraOutlined,
  CheckOutlined,
  CodeOutlined,
  DeleteOutlined,
  DownOutlined,
  EditOutlined,
  EyeOutlined,
  FileExcelOutlined,
  FormOutlined,
  PictureOutlined,
  ReloadOutlined,
  SettingOutlined,
  UserAddOutlined,
  UserDeleteOutlined,
} from '@ant-design/icons';
import { useQueryClient } from '@tanstack/react-query';
import { App, Button, Card, Descriptions, Dropdown, Flex, Input, Select, Space, Table, Tabs, Tag } from 'antd';
import { useState } from 'react';
import { Link, useNavigate, useParams } from 'react-router-dom';
import { GRADING_MODE_LABEL, PMS, RoutePaths, SUBMISSION_STATUS_LABEL, type SubmissionStatus } from '@missngoc/core';
import { del, downloadBlob, errorMessage, get, patch, put, saveBlob } from '../../api/client';
import { qk, useAnswerKeys, useExam, useGradebookTemplate, useSubmissions } from '../../api/queries';
import type { AnswerKeyGrid, ExamRow, SubmissionDetail, SubmissionRow } from '../../api/types';
import { ImportExcelButton, RowAction } from '../../components/buttons';
import { ImportModal } from '../../components/ImportModal';
import { QueryError } from '../../components/LoadError';
import { PageHeader } from '../../components/PageHeader';
import { SparkIcon } from '../../components/SparkIcon';
import { StatusTag } from '../../components/StatusTag';
import { useIsMobile } from '../../hooks/useIsMobile';
import { useCan } from '../../store';
import { formatDate } from '../../utils/format';
import { clickableRow } from '../../utils/rowProps';
import { AiAnswerModal } from './AiAnswerModal';
import { AnswerKeyPanel } from './AnswerKeyPanel';
import { ExamFormModal } from './ExamFormModal';
import { keyStatus } from './ExamListPage';
import { GeneratePanel } from './GeneratePanel';
import { QuestionStats } from './QuestionStats';

/** Lưới đáp án để dò lại với đáp án giấy (bản xem trước khi import) */
export function KeyPreview({ keys }: { keys: AnswerKeyGrid[] }) {
  return (
    <Card size="small" title="Dò lại với đáp án giấy trước khi lưu" className="mb-8">
      {keys.map((k) => (
        <div key={k.versionCode} className="mb-8">
          <b>{k.versionCode ? `Mã đề ${k.versionCode}` : 'Mã đề chung'}</b>
          <div className="key-preview">
            {k.items.map((it) => (
              <span key={it.q}>
                {it.q}-{it.correct.join('/')}
              </span>
            ))}
          </div>
        </div>
      ))}
    </Card>
  );
}

function StatTile({ label, value, tone }: { label: string; value: React.ReactNode; tone?: 'good' | 'warn' }) {
  return (
    <div className="stat-tile">
      <div className="label">{label}</div>
      <div className={`value${tone ? ` ${tone}` : ''}`}>{value}</div>
    </div>
  );
}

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

/** Bỏ dấu và chữ hoa để tìm tên không cần gõ dấu */
const fold = (s: string) =>
  s
    .normalize('NFD')
    .replace(/\p{M}/gu, '')
    .replace(/đ/g, 'd')
    .toLowerCase();

type SortKey = 'name' | 'scoreDesc' | 'scoreAsc';

/** Các ô thống kê đầu trang chấm bài: số bài theo trạng thái, điểm trung bình, cao nhất / thấp nhất */
function statTiles(e: ExamRow, rows: SubmissionRow[], manual: boolean) {
  const c = e.counts;
  if (manual) {
    return [
      <StatTile key="none" label="Chưa có điểm" value={c.NO_IMAGE} />,
      <StatTile key="graded" label={SUBMISSION_STATUS_LABEL.GRADED} value={c.GRADED} tone="good" />,
      <StatTile key="absent" label={SUBMISSION_STATUS_LABEL.ABSENT} value={c.ABSENT} />,
    ];
  }
  const scores = rows.map((r) => r.score).filter((s): s is number => s !== null);
  const avg = scores.length ? (scores.reduce((a, b) => a + b, 0) / scores.length).toFixed(2) : '—';
  const range = scores.length ? `${Math.max(...scores)} / ${Math.min(...scores)}` : '—';
  const withImage = c.total - c.NO_IMAGE - c.ABSENT;
  return [
    <StatTile key="img" label="Có ảnh" value={`${withImage}/${c.total}`} />,
    <StatTile key="wait" label="Chờ chấm" value={c.UPLOADED + c.QUEUED} />,
    <StatTile key="run" label="Đang chấm" value={c.PROCESSING} />,
    <StatTile key="review" label={SUBMISSION_STATUS_LABEL.NEEDS_REVIEW} value={c.NEEDS_REVIEW} tone={c.NEEDS_REVIEW > 0 ? 'warn' : undefined} />,
    <StatTile key="graded" label={SUBMISSION_STATUS_LABEL.GRADED} value={c.GRADED} tone="good" />,
    ...(c.FAILED > 0 ? [<StatTile key="failed" label={SUBMISSION_STATUS_LABEL.FAILED} value={c.FAILED} tone="warn" />] : []),
    <StatTile key="absent" label={SUBMISSION_STATUS_LABEL.ABSENT} value={c.ABSENT} />,
    <StatTile key="avg" label="Điểm TB" value={avg} />,
    <StatTile key="range" label="Cao / thấp" value={range} />,
  ];
}

export function ExamDetailPage() {
  const { id = '' } = useParams();
  const navigate = useNavigate();
  const { message } = App.useApp();
  const queryClient = useQueryClient();
  const isMobile = useIsMobile();
  const canExam = useCan(PMS.EXAM_AD);
  const canGrade = useCan(PMS.GRD_USER);
  const canAtt = useCan(PMS.ATT_USER);
  const canReport = useCan(PMS.RPT_AD, PMS.RPT_USER);
  const exam = useExam(id);
  const template = useGradebookTemplate();
  const attendanceCodes = template.data?.attendanceCodes ?? [];
  const keys = useAnswerKeys(id, canExam || canGrade);
  const subs = useSubmissions(id);
  const [tab, setTab] = useState('subs');
  const [importKeys, setImportKeys] = useState(false);
  const [aiAnswer, setAiAnswer] = useState(false);
  const [editExam, setEditExam] = useState(false);
  const [search, setSearch] = useState('');
  const [statusFilter, setStatusFilter] = useState<SubmissionStatus | 'ALL'>('ALL');
  const [sort, setSort] = useState<SortKey>('name');
  const [exporting, setExporting] = useState(false);

  const refresh = () => {
    void queryClient.invalidateQueries({ queryKey: qk.exam(id) });
    void queryClient.invalidateQueries({ queryKey: qk.answerKeys(id) });
    void queryClient.invalidateQueries({ queryKey: qk.submissions(id) });
    void queryClient.invalidateQueries({ queryKey: qk.report(id) });
    void queryClient.invalidateQueries({ queryKey: qk.stats(id) });
  };

  const toggleArchive = async () => {
    try {
      await patch(`/exams/${id}`, { status: e?.status === 'ARCHIVED' ? 'OPEN' : 'ARCHIVED' });
      refresh();
    } catch (err) {
      message.error(errorMessage(err));
    }
  };

  const exportXlsx = async () => {
    setExporting(true);
    try {
      const { blob, fileName } = await downloadBlob(`/exams/${id}/report?format=xlsx`);
      saveBlob(blob, fileName ?? 'bang-diem.xlsx');
    } catch (err) {
      message.error(errorMessage(err));
    } finally {
      setExporting(false);
    }
  };

  /** Đánh vắng hoặc bỏ đánh vắng. API từ chối khi học sinh đã có ảnh: lúc đó xoá ảnh trước */
  const setAbsent = async (r: SubmissionRow, absent: boolean) => {
    try {
      await put(`/exams/${id}/submissions/${r.studentId}/absent`, { absent });
      message.success(absent ? `Đã đánh vắng ${r.fullName}` : `Đã bỏ đánh vắng ${r.fullName}`);
      refresh();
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
      refresh();
    } catch (err) {
      message.error(errorMessage(err));
    }
  };

  const e = exam.data;
  if (exam.isLoadingError) return <QueryError query={[exam, subs]} what="bài kiểm tra" />;
  if (!e) return <Card loading />;
  const needsReview = (subs.data ?? []).filter((s) => s.status === 'NEEDS_REVIEW');
  const manual = e.gradingMode === 'MANUAL';
  // Bài nhập điểm tay: giáo viên có quyền điểm danh cũng sửa được
  const canEditExam = canExam || (manual && canAtt);
  const gradedTotal = `${e.counts.GRADED}/${e.counts.total}`;
  const open = e.status === 'OPEN';

  const allRows = subs.data ?? [];
  const q = fold(search.trim());
  const shownRows = allRows
    .filter((r) => (statusFilter === 'ALL' || r.status === statusFilter) && (!q || fold(r.fullName).includes(q) || fold(r.studentCode).includes(q)))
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

  // Bài nhập điểm tay không có đáp án: chỉ hiện thông tin bài
  const infoTab = (
    <Descriptions size="small" column={1}>
      <Descriptions.Item label="Cách chấm">{GRADING_MODE_LABEL[e.gradingMode]}</Descriptions.Item>
      <Descriptions.Item label="Thang điểm">{e.maxScore}</Descriptions.Item>
      {!manual && <Descriptions.Item label="Đáp án">{keyStatus(e)}</Descriptions.Item>}
    </Descriptions>
  );

  const answersTab = keys.data ? (
    <AnswerKeyPanel
      exam={e}
      keys={keys.data}
      canEdit={canExam}
      onSaved={refresh}
      actions={
        <>
          <Button icon={<SparkIcon />} onClick={() => setAiAnswer(true)}>
            Soạn đáp án bằng AI
          </Button>
          <ImportExcelButton onClick={() => setImportKeys(true)} />
          <Button icon={<CodeOutlined />} onClick={() => navigate(RoutePaths.examDsl(id))}>
            Soạn bằng ExamDSL
          </Button>
        </>
      }
    />
  ) : (
    <Card loading variant="borderless" />
  );

  const hasResult = (r: SubmissionRow) => !!r.submissionId && ['GRADED', 'NEEDS_REVIEW'].includes(r.status);

  const submissionsTab = (
    <div>
      <Flex wrap gap={12} className="mb-16">
        {statTiles(e, subs.data ?? [], manual)}
      </Flex>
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
            <Button type="text" className="btn-soft" icon={<ReloadOutlined />} onClick={refresh}>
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
        <Select value={statusFilter} onChange={setStatusFilter} options={statusOptions} style={{ minWidth: 200 }} />
        <Select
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
        loading={subs.isLoading}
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
                  title: '',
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

  const items = manual
    ? [
        { key: 'subs', label: 'Điểm', children: submissionsTab },
        { key: 'info', label: 'Thông tin', children: infoTab },
      ]
    : [
        { key: 'subs', label: `Bài làm (${gradedTotal})`, children: submissionsTab },
        { key: 'keys', label: 'Đáp án', children: answersTab },
        { key: 'stats', label: 'Thống kê câu sai', children: <QuestionStats examId={id} enabled={tab === 'stats'} /> },
      ];

  return (
    <div>
      <QueryError query={[exam, subs]} what="bài kiểm tra" />
      <PageHeader
        parents={[
          { label: 'Quản lý lớp học', to: RoutePaths.classes },
          { label: e.class.name, to: RoutePaths.classDetail(e.class.id) },
        ]}
        back={{ label: e.title, to: RoutePaths.classDetail(e.class.id) }}
        title={manual ? 'Nhập điểm' : 'Chấm bằng ảnh'}
        tags={e.status === 'ARCHIVED' && <Tag>Đã lưu trữ</Tag>}
        subtitle={
          <>
            {[
              e.title,
              `Ngày kiểm tra ${formatDate(e.examDate)}`,
              `Điểm tối đa ${e.maxScore}`,
              `Trọng số ${e.effectiveWeight}${e.category ? ` (${e.category.name})` : ''}`,
            ].join(' · ')}
            {e.session && (
              <>
                {' · '}
                <Link to={RoutePaths.classSession(e.class.id, e.session.id)}>Buổi học {formatDate(e.session.date)}</Link>
              </>
            )}
          </>
        }
        actions={
          <>
            {canReport && !manual && (
              <Button type="text" icon={<FileExcelOutlined />} loading={exporting} onClick={exportXlsx}>
                Xuất Excel
              </Button>
            )}
            {canEditExam && (
              <Dropdown
                trigger={['click']}
                menu={{
                  items: [
                    { key: 'edit', icon: <EditOutlined />, label: 'Sửa thông tin bài' },
                    ...(canReport ? [{ key: 'report', icon: <BookOutlined />, label: 'Mở bảng điểm' }] : []),
                    { key: 'archive', label: e.status === 'ARCHIVED' ? 'Mở lại bài' : 'Lưu trữ bài' },
                  ],
                  onClick: ({ key }) => {
                    if (key === 'edit') setEditExam(true);
                    else if (key === 'report') navigate(RoutePaths.examReport(id));
                    else void toggleArchive();
                  },
                }}
              >
                <Button type="text" icon={<SettingOutlined />}>
                  Cài đặt <DownOutlined style={{ fontSize: 10 }} />
                </Button>
              </Dropdown>
            )}
          </>
        }
      />

      <Card>
        <Tabs activeKey={tab} onChange={setTab} items={items} />
      </Card>

      <AiAnswerModal open={aiAnswer} exam={e} onClose={() => setAiAnswer(false)} onSaved={refresh} />
      <ImportModal<AnswerKeyGrid[]>
        open={importKeys}
        onClose={() => setImportKeys(false)}
        type="answer-keys"
        specParams={{ examId: id }}
        uploadUrl={`/exams/${id}/answer-keys/import`}
        onSaved={refresh}
        renderExtra={(grid) => (grid.length ? <KeyPreview keys={grid} /> : null)}
      />
      <ExamFormModal open={editExam} value={e} onClose={() => setEditExam(false)} onSaved={refresh} />
    </div>
  );
}
