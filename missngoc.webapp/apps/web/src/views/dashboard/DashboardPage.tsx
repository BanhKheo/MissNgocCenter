import { ArrowRightOutlined } from '@ant-design/icons';
import { Button, Card, Skeleton, Table, Tag } from 'antd';
import { useNavigate } from 'react-router-dom';
import { RoutePaths } from '@missngoc/core';
import { useClasses, useExams } from '../../api/queries';
import type { ClassRow, ExamRow } from '../../api/types';
import { VIEW_CLASSES, VIEW_EXAMS } from '../../auth/permissions';
import { BubbleMeter } from '../../components/BubbleMeter';
import { RowAction } from '../../components/buttons';
import { LOAD_FAILED_TEXT, QueryError } from '../../components/LoadError';
import { MobileCards } from '../../components/MobileCards';
import { PageHeader } from '../../components/PageHeader';
import { useIsMobile } from '../../hooks/useIsMobile';
import { selectProfile, useAppSelector, useCan } from '../../store';
import { formatDate } from '../../utils/format';
import { clickableRow, pressable } from '../../utils/rowProps';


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

const expectedOf = (e: ExamRow) => e.counts.total - e.counts.ABSENT;
const gradedText = (e: ExamRow) => `${e.counts.GRADED} / ${expectedOf(e)}`;
const reviewTag = (e: ExamRow) =>
  e.counts.NEEDS_REVIEW > 0 ? (
    <Tag color="gold">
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
  const graded = examItems.reduce((sum, e) => sum + e.counts.GRADED, 0);
  const expected = examItems.reduce((sum, e) => sum + expectedOf(e), 0);
  // Việc gấp nhất trước: có bài cần duyệt, rồi tới bài chờ chấm
  const nextExam = examItems.find((e) => e.counts.NEEDS_REVIEW > 0) ?? examItems.find((e) => e.counts.UPLOADED + e.counts.FAILED > 0);
  const lead = needsReview > 0 ? `${needsReview} bài cần duyệt` : awaiting > 0 ? `${awaiting} bài chờ chấm` : 'Không có bài nào đang chờ';
  const recent = [...examItems].sort((a, b) => b.examDate.localeCompare(a.examDate)).slice(0, 6);
  const topClasses = classItems.slice(0, 6);
  const openExam = (e: ExamRow) => navigate(RoutePaths.examDetail(e.id));
  const openClass = (c: ClassRow) => navigate(RoutePaths.classDetail(c.id));

  return (
    <div>
      <PageHeader title="Tổng quan" subtitle={profile && !canExams ? `Xin chào, ${profile.fullName}` : undefined} />
      <QueryError query={[classes, exams]} what="số liệu" />
      <div className="dash-top">
        {canExams && (
          <section className="dash-ink" aria-label="Việc cần làm">
            {profile && <p className="hello">Xin chào, {profile.fullName}</p>}
            {exams.data ? (
              <>
                <p className="lead">{lead}</p>
                {needsReview > 0 && awaiting > 0 && <p className="sub">và {awaiting} bài chờ chấm</p>}
                {nextExam && (
                  <Button className="dash-go" size="large" onClick={() => openExam(nextExam)}>
                    Mở {nextExam.title}
                  </Button>
                )}
                {expected > 0 && (
                  <div className="dash-meter">
                    <BubbleMeter value={graded} total={expected} count={30} />
                    <p className="meter-text">
                      Đã chấm {graded} / {expected} bài của các bài kiểm tra đang mở
                    </p>
                  </div>
                )}
              </>
            ) : exams.isLoadingError ? (
              <p className="lead">{LOAD_FAILED_TEXT}</p>
            ) : (
              <Skeleton active title={{ width: '60%' }} paragraph={{ rows: 2 }} />
            )}
          </section>
        )}
        <div className={canExams ? 'dash-tiles' : 'dash-tiles alone'}>
          {canClasses && (
            <>
              <Tile label="Lớp đang hoạt động" value={classes.data?.total} failed={classes.isLoadingError} onClick={() => navigate(RoutePaths.classes)} />
              <Tile label="Học sinh" value={classes.data ? students : undefined} failed={classes.isLoadingError} />
            </>
          )}
          {canExams && <Tile label="Bài kiểm tra đang mở" value={exams.data?.total} failed={exams.isLoadingError} onClick={() => navigate(RoutePaths.exams)} />}
        </div>
      </div>

      {canExams && (
        <Card title="Bài kiểm tra gần đây" styles={{ body: { padding: 8 } }} className="mb-16">
          {isMobile ? (
            <MobileCards<ExamRow>
              label="Bài kiểm tra gần đây"
              items={recent}
              rowKey={(e) => e.id}
              loading={exams.isLoading}
              empty={exams.isLoadingError ? LOAD_FAILED_TEXT : 'Chưa có bài kiểm tra đang mở'}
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
              locale={{ emptyText: exams.isLoadingError ? LOAD_FAILED_TEXT : 'Chưa có bài kiểm tra đang mở' }}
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
                  width: 340,
                  render: (_: unknown, e: ExamRow) => (
                    <div className="graded-cell">
                      <BubbleMeter value={e.counts.GRADED} total={expectedOf(e)} />
                      <span>{gradedText(e)}</span>
                      {reviewTag(e)}
                    </div>
                  ),
                },
                {
                  title: <span className="sr-only">Thao tác</span>,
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
              empty={classes.isLoadingError ? LOAD_FAILED_TEXT : 'Chưa có lớp đang hoạt động'}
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
              locale={{ emptyText: classes.isLoadingError ? LOAD_FAILED_TEXT : 'Chưa có lớp đang hoạt động' }}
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
