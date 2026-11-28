import { ArrowRightOutlined } from '@ant-design/icons';
import { Card, Col, Row, Skeleton, Table, Tag } from 'antd';
import { useNavigate } from 'react-router-dom';
import { PMS, RoutePaths } from '@missngoc/core';
import { useClasses, useExams } from '../../api/queries';
import type { ClassRow, ExamRow } from '../../api/types';
import { RowAction } from '../../components/buttons';
import { PageHeader } from '../../components/PageHeader';
import { selectProfile, useAppSelector, useCan } from '../../store';
import { formatDate } from '../../utils/format';
import { clickableRow } from '../../utils/rowProps';

const VIEW_EXAMS = [PMS.EXAM_AD, PMS.GRD_USER, PMS.RPT_AD, PMS.RPT_USER, PMS.CLS_AD, PMS.ATT_USER];
const VIEW_CLASSES = [PMS.CLS_AD, PMS.ATT_USER, PMS.EXAM_AD, PMS.GRD_USER, PMS.RPT_AD, PMS.RPT_USER];

function Tile({ label, value, tone, onClick }: { label: string; value: React.ReactNode; tone?: 'good' | 'warn'; onClick?: () => void }) {
  return (
    <div className="stat-tile" style={{ cursor: onClick ? 'pointer' : undefined }} onClick={onClick}>
      <div className="label">{label}</div>
      <div className={`value${tone ? ` ${tone}` : ''}`}>{value === undefined ? <Skeleton.Input active size="small" style={{ width: 64, minWidth: 64 }} /> : value}</div>
    </div>
  );
}

/** Trang chính: số liệu tổng quan lấy từ lớp học và bài kiểm tra đang mở */
export function DashboardPage() {
  const navigate = useNavigate();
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

  return (
    <div>
      <PageHeader title="Dashboard" subtitle={profile ? `Xin chào, ${profile.fullName}` : undefined} />
      <Row gutter={[12, 12]} style={{ marginBottom: 16 }}>
        {canClasses && (
          <>
            <Col xs={12} md={6}>
              <Tile label="Lớp đang hoạt động" value={classes.data?.total} onClick={() => navigate(RoutePaths.classes)} />
            </Col>
            <Col xs={12} md={6}>
              <Tile label="Học sinh" value={classes.data ? students : undefined} />
            </Col>
          </>
        )}
        {canExams && (
          <>
            <Col xs={12} md={6}>
              <Tile label="Bài kiểm tra đang mở" value={exams.data?.total} onClick={() => navigate(RoutePaths.exams)} />
            </Col>
            <Col xs={12} md={6}>
              <Tile label="Bài chờ chấm / cần duyệt" value={exams.data ? `${awaiting} / ${needsReview}` : undefined} tone={needsReview > 0 ? 'warn' : undefined} />
            </Col>
          </>
        )}
      </Row>

      {canExams && (
        <Card title="Bài kiểm tra gần đây" styles={{ body: { padding: 8 } }} style={{ marginBottom: 16 }}>
          <Table<ExamRow>
            rowKey="id"
            loading={exams.isLoading}
            dataSource={recent}
            pagination={false}
            scroll={{ x: true }}
            onRow={(r) => clickableRow(() => navigate(RoutePaths.examDetail(r.id)))}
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
                    {e.counts.GRADED} / {e.counts.total - e.counts.ABSENT}
                    {e.counts.NEEDS_REVIEW > 0 && (
                      <Tag color="gold" style={{ marginLeft: 8 }}>
                        {e.counts.NEEDS_REVIEW} cần duyệt
                      </Tag>
                    )}
                  </>
                ),
              },
              {
                title: '',
                key: 'go',
                width: 60,
                render: (_: unknown, e: ExamRow) => (
                  <RowAction icon={<ArrowRightOutlined className="cell-link" />} label="Mở bài kiểm tra" onClick={() => navigate(RoutePaths.examDetail(e.id))} />
                ),
              },
            ]}
          />
        </Card>
      )}

      {canClasses && (
        <Card title="Lớp học" styles={{ body: { padding: 8 } }}>
          <Table<ClassRow>
            rowKey="id"
            loading={classes.isLoading}
            dataSource={classItems.slice(0, 6)}
            pagination={false}
            scroll={{ x: true }}
            onRow={(r) => clickableRow(() => navigate(RoutePaths.classDetail(r.id)))}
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
        </Card>
      )}
    </div>
  );
}
