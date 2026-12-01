import { TableOutlined } from '@ant-design/icons';
import { App, Button, Card, Descriptions, Flex, Tabs, Tag } from 'antd';
import dayjs from 'dayjs';
import { useState } from 'react';
import { useNavigate, useParams } from 'react-router-dom';
import { formatSchedule, PMS, RoutePaths } from '@missngoc/core';
import { errorMessage, patch } from '../../api/client';
import { useClass, useExams, useSessions, useStudents } from '../../api/queries';
import { EDIT_SESSIONS } from '../../auth/permissions';
import { ArchiveButton, EditButton } from '../../components/buttons';
import { QueryError } from '../../components/LoadError';
import { PageHeader } from '../../components/PageHeader';
import { useIsMobile } from '../../hooks/useIsMobile';
import { useCan } from '../../store';
import { formatDate } from '../../utils/format';
import { ClassExamsTab } from './ClassExamsTab';
import { ClassFormModal } from './ClassFormModal';
import { ClassScheduleTab } from './ClassScheduleTab';
import { ClassStudentsTab } from './ClassStudentsTab';

export function ClassDetailPage() {
  const { id = '' } = useParams();
  const navigate = useNavigate();
  const { message } = App.useApp();
  const isMobile = useIsMobile();
  const canEdit = useCan(PMS.CLS_AD);
  const canExam = useCan(PMS.EXAM_AD);
  const canSessions = useCan(...EDIT_SESSIONS);
  const cls = useClass(id);
  const students = useStudents(id, true);
  const sessions = useSessions(id);
  const exams = useExams({ page: 1, pageSize: 100, classId: id });

  const [classForm, setClassForm] = useState(false);

  const archive = async () => {
    try {
      await patch(`/classes/${id}`, { status: cls.data?.status === 'ARCHIVED' ? 'ACTIVE' : 'ARCHIVED' });
      message.success('Đã cập nhật');
      void cls.refetch();
    } catch (err) {
      message.error(errorMessage(err));
    }
  };

  const c = cls.data;
  const allStudents = students.data ?? [];
  const activeStudents = allStudents.filter((s) => !s.leftAt);
  const schedule = c ? formatSchedule(c.scheduleDays, c.scheduleStart, c.scheduleEnd) : '';
  const today = dayjs().format('YYYY-MM-DD');
  const sessionList = sessions.data ?? [];
  const held = sessionList.filter((s) => s.date.slice(0, 10) <= today).length;
  const recorded = sessionList.filter((s) => s.attendanceCount > 0).length;

  return (
    <div>
      <PageHeader
        back={{ label: 'Quản lý lớp học', to: RoutePaths.classes }}
        subtitle={
          c && (
            <>
              {[c.teacher && `GV: ${c.teacher.fullName}`, schedule && `Lịch: ${schedule}`].filter(Boolean).join(' · ')}{' '}
              {c.status === 'ACTIVE' ? <Tag color="green">Đang hoạt động</Tag> : <Tag color="blue">Đã kết thúc</Tag>}
            </>
          )
        }
        title={c?.name}
        actions={
          c && (
            <>
              <EditButton isRender={canEdit} onClick={() => setClassForm(true)} />
              <ArchiveButton
                isRender={canEdit}
                archived={c.status === 'ARCHIVED'}
                confirmTitle={{ archive: 'Lưu trữ lớp? Lớp sẽ ẩn khỏi danh sách, điểm vẫn giữ.', restore: 'Mở lại lớp này?' }}
                onConfirm={archive}
              />
            </>
          )
        }
      />

      <QueryError query={[cls, students, sessions, exams]} what="dữ liệu của lớp" />
      <Card className="card-tight">
        <Tabs
          defaultActiveKey="students"
          // Điện thoại: nhãn ngắn, bỏ số đếm và thu khoảng cách để đủ 5 tab trên một hàng, không bị giấu sau dấu "…"
          tabBarGutter={isMobile ? 12 : undefined}
          items={[
            {
              key: 'info',
              label: isMobile ? 'Chung' : 'Thông tin chung',
              children: c && (
                <Descriptions column={{ xs: 1, md: 2 }} size="middle" styles={{ label: { color: 'var(--mn-muted)', width: 150 } }}>
                  <Descriptions.Item label="Mã lớp">{c.code ?? '—'}</Descriptions.Item>
                  <Descriptions.Item label="Tên lớp">{c.name}</Descriptions.Item>
                  <Descriptions.Item label="Trình độ">{c.level ?? '—'}</Descriptions.Item>
                  <Descriptions.Item label="Giáo viên">{c.teacher ? <span className="cell-link">{c.teacher.fullName}</span> : '—'}</Descriptions.Item>
                  <Descriptions.Item label="Lịch học">{schedule || '—'}</Descriptions.Item>
                  <Descriptions.Item label="Trạng thái">
                    {c.status === 'ACTIVE' ? <Tag color="green">Đang hoạt động</Tag> : <Tag color="blue">Đã kết thúc</Tag>}
                  </Descriptions.Item>
                  <Descriptions.Item label="Ngày bắt đầu">{formatDate(c.startDate) || '—'}</Descriptions.Item>
                  <Descriptions.Item label="Ngày kết thúc">{formatDate(c.endDate) || '—'}</Descriptions.Item>
                  <Descriptions.Item label="Sĩ số">{c.studentCount}</Descriptions.Item>
                  <Descriptions.Item label="Bài kiểm tra">{c.examCount}</Descriptions.Item>
                </Descriptions>
              ),
            },
            {
              key: 'students',
              label: isMobile || !students.data ? 'Học sinh' : `Học sinh (${activeStudents.length})`,
              children: <ClassStudentsTab classId={id} students={students} canEdit={canEdit} />,
            },
            {
              key: 'schedule',
              label: isMobile || !sessions.data ? 'Lịch học' : `Lịch học (${sessionList.length})`,
              children: c && <ClassScheduleTab cls={c} canEditSchedule={canEdit} canManageSessions={canSessions} />,
            },
            {
              key: 'tracking',
              label: 'Theo dõi',
              children: (
                <div>
                  <Flex gap={12} wrap className="mb-16">
                    <div className="stat-tile">
                      <div className="label">Sĩ số</div>
                      <div className="value">{students.data ? activeStudents.length : '—'}</div>
                    </div>
                    <div className="stat-tile">
                      <div className="label">Số buổi đã học</div>
                      <div className="value">{sessions.data ? `${held}/${sessionList.length}` : '—'}</div>
                    </div>
                    <div className="stat-tile">
                      <div className="label">Buổi đã điểm danh</div>
                      <div className="value good">{sessions.data ? recorded : '—'}</div>
                    </div>
                  </Flex>
                  <p className="muted">Điểm danh, bài tập về nhà và điểm các bài kiểm tra của cả lớp nằm trong sổ điểm. Điểm danh từng buổi mở ở tab Lịch học.</p>
                  <Button type="primary" icon={<TableOutlined />} onClick={() => navigate(RoutePaths.classGradebook(id))}>
                    Mở sổ điểm
                  </Button>
                </div>
              ),
            },
            {
              key: 'exams',
              label: isMobile || !exams.data ? 'Kiểm tra' : `Kiểm tra (${exams.data.total})`,
              children: <ClassExamsTab classId={id} exams={exams} canExam={canExam} />,
            },
          ]}
        />
      </Card>

      <ClassFormModal open={classForm} value={c ?? null} onClose={() => setClassForm(false)} onSaved={() => void cls.refetch()} />
    </div>
  );
}
