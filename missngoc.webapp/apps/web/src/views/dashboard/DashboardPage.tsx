import { ArrowRightOutlined } from '@ant-design/icons';
import { Card, Col, Row, Skeleton, Table, Tag } from 'antd';
import { useNavigate } from 'react-router-dom';
import { PMS, RoutePaths } from '@missngoc/core';
import { useClasses, useExams } from '../../api/queries';
import type { ClassRow, ExamRow } from '../../api/types';
import { RowAction } from '../../components/buttons';
import { LoadError } from '../../components/LoadError';
import { MobileCards } from '../../components/MobileCards';
import { PageHeader } from '../../components/PageHeader';
import { useIsMobile } from '../../hooks/useIsMobile';
import { selectProfile, useAppSelector, useCan } from '../../store';
import { formatDate } from '../../utils/format';
import { clickableRow, pressable } from '../../utils/rowProps';

const VIEW_EXAMS = [PMS.EXAM_AD, PMS.GRD_USER, PMS.RPT_AD, PMS.RPT_USER, PMS.CLS_AD, PMS.ATT_USER];
const VIEW_CLASSES = [PMS.CLS_AD, PMS.ATT_USER, PMS.EXAM_AD, PMS.GRD_USER, PMS.RPT_AD, PMS.RPT_USER];

/** Ô số liệu: khung chờ khi đang tải, "—" khi tải lỗi (không để khung chờ quay mãi) */
function Tile({ label, value, tone, failed, onClick }: { label: string; value: React.ReactNode; tone?: 'good' | 'warn'; failed?: boolean; onClick?: () => void }) {
  const body = failed ? (
    <span className="muted" title="Không tải được">
      —
    </span>
  ) : value === undefined ? (
    <Skeleton.Input active size="small" className="tile-skeleton" />
  ) : (
    value
  );
  return (
    <div className={onClick ? 'stat-tile stat-tile-link' : 'stat-tile'} {...(onClick ? pressable(onClick) : {})}>
      <div className="label">{label}</div>
      <div className={`value${tone && !failed ? ` ${tone}` : ''}`}>{body}</div>
    </div>
  );
}

const gradedText = (e: ExamRow) => `${e.counts.GRADED} / ${e.counts.total - e.counts.ABSENT}`;
const reviewTag = (e: ExamRow) =>
  e.counts.NEEDS_REVIEW > 0 ? (
    <Tag color="gold" className="ml-8">
      {e.counts.NEEDS_REVIEW} cần duyệt
    </Tag>
  ) : null;

/** Trang chính: số liệu tổng quan lấy từ lớp học và bài kiểm tra đang mở */
export function DashboardPage() {
  const navigate = useNavigate();
  const isMobile = useIsMobile();
  const profile = useAppSelector(selectProfile);
  const canClasses = useCan(...VIEW_CLASSES);
  const canExams = useCan(...VIEW_EXAMS);
  const classes = useClasses({ page: 1, pageSize: 100, status: 'ACTIVE' }, canClasses);
  const exams = useExams({ page: 1, pageSize: 100, status: 'OPEN' }, canExams);

  const classItems = classes.data?.items ?? [];
  const examItems = exams.data?.items ?? [];
  const students = classItems.reduce((sum, c) => sum + c.studentCount, 0);
  const needsReview = examItems.reduce((sum, e) => sum + e.counts.NEEDS_REVIEW, 0);
  const awaiting = examItems.reduce((sum, e) => sum + e.counts.UPLOADED + e.counts.FAILED, 0);
  const recent = [...examItems].sort((a, b) => b.examDate.localeCompare(a.examDate)).slice(0, 6);
  const topClasses = classItems.slice(0, 6);
  const openExam = (e: ExamRow) => navigate(RoutePaths.examDetail(e.id));
  const openClass = (c: ClassRow) => navigate(RoutePaths.classDetail(c.id));

  return (
    <div>
      <PageHeader title="Tổng quan" subtitle={profile ? `Xin chào, ${profile.fullName}` : undefined} />
      {classes.isError && <LoadError error={classes.error} what="danh sách lớp" onRetry={() => void classes.refetch()} />}
      {exams.isError && <LoadError error={exams.error} what="bài kiểm tra" onRetry={() => void exams.refetch()} />}
      <Row gutter={[12, 12]} className="mb-16">
        {canClasses && (
          <>
            <Col xs={12} md={6}>
              <Tile label="Lớp đang hoạt động" value={classes.data?.total} failed={classes.isError} onClick={() => navigate(RoutePaths.classes)} />
            </Col>
            <Col xs={12} md={6}>
              <Tile label="Học sinh" value={classes.data ? students : undefined} failed={classes.isError} />
            </Col>
          </>
        )}
        {canExams && (
          <>
            <Col xs={12} md={6}>
              <Tile label="Bài kiểm tra đang mở" value={exams.data?.total} failed={exams.isError} onClick={() => navigate(RoutePaths.exams)} />
            </Col>
            <Col xs={12} md={6}>
              <Tile label="Bài chờ chấm / cần duyệt" value={exams.data ? `${awaiting} / ${needsReview}` : undefined} failed={exams.isError} tone={needsReview > 0 ? 'warn' : undefined} />
            </Col>
          </>
        )}
      </Row>

      {canExams && (
        <Card title="Bài kiểm tra gần đây" styles={{ body: { padding: 8 } }} className="mb-16">
          {isMobile ? (
            <MobileCards<ExamRow>
              label="Bài kiểm tra gần đây"
              items={recent}
              rowKey={(e) => e.id}
              loading={exams.isLoading}
              empty={exams.isError ? 'Không tải được dữ liệu' : 'Chưa có bài kiểm tra đang mở'}
              onOpen={openExam}
              render={(e) => ({
                title: e.title,
                meta: `${e.class.name} · ${formatDate(e.examDate)}`,
                tags: (
                  <>
                    <span className="muted">Đã chấm {gradedText(e)}</span>
                    {reviewTag(e)}
                  </>
                ),
              })}
            />
          ) : (
            <Table<ExamRow>
              rowKey="id"
              loading={exams.isLoading}
              locale={{ emptyText: exams.isError ? 'Không tải được dữ liệu' : 'Chưa có bài kiểm tra đang mở' }}
              dataSource={recent}
              pagination={false}
              scroll={{ x: true }}
              onRow={(r) => clickableRow(() => openExam(r))}
              columns={[
                { title: 'Tên bài kiểm tra', dataIndex: 'title', render: (v: string) => <b>{v}</b> },
                { title: 'Lớp', key: 'class', render: (_: unknown, e: ExamRow) => e.class.name },
                { title: 'Ngày kiểm tra', dataIndex: 'examDate', width: 140, render: (v: string) => formatDate(v) },
                {
                  title: 'Đã chấm',
                  key: 'graded',
                  width: 190,
                  render: (_: unknown, e: ExamRow) => (
                    <>
                      {gradedText(e)}
                      {reviewTag(e)}
                    </>
                  ),
                },
                {
                  title: '',
                  key: 'go',
                  width: 60,
                  render: (_: unknown, e: ExamRow) => (
                    <RowAction icon={<ArrowRightOutlined className="cell-link" />} label="Mở bài kiểm tra" onClick={() => openExam(e)} />
                  ),
                },
              ]}
            />
          )}
        </Card>
      )}

      {canClasses && (
        <Card title="Lớp học" styles={{ body: { padding: 8 } }}>
          {isMobile ? (
            <MobileCards<ClassRow>
              label="Lớp học"
              items={topClasses}
              rowKey={(c) => c.id}
              loading={classes.isLoading}
              empty={classes.isError ? 'Không tải được dữ liệu' : 'Chưa có lớp đang hoạt động'}
              onOpen={openClass}
              render={(c) => ({
                title: c.name,
                meta: c.teacher ? `GV ${c.teacher.fullName}` : 'Chưa có giáo viên',
                tags: <span className="muted">{`${c.studentCount} học sinh · ${c.examCount} bài kiểm tra`}</span>,
              })}
            />
          ) : (
            <Table<ClassRow>
              rowKey="id"
              loading={classes.isLoading}
              locale={{ emptyText: classes.isError ? 'Không tải được dữ liệu' : 'Chưa có lớp đang hoạt động' }}
              dataSource={topClasses}
              pagination={false}
              scroll={{ x: true }}
              onRow={(r) => clickableRow(() => openClass(r))}
              columns={[
                { title: 'Tên lớp', dataIndex: 'name', render: (v: string) => <b>{v}</b> },
                {
                  title: 'Giáo viên',
                  key: 'teacher',
                  render: (_: unknown, c: ClassRow) => (c.teacher ? <span className="cell-link">{c.teacher.fullName}</span> : <span className="muted">—</span>),
                },
                { title: 'Sĩ số', dataIndex: 'studentCount', width: 90 },
                { title: 'Bài kiểm tra', dataIndex: 'examCount', width: 120 },
              ]}
            />
          )}
        </Card>
      )}
    </div>
  );
}
