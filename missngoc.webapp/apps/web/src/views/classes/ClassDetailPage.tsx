import { ArrowRightOutlined, EditOutlined, SearchOutlined, SwapOutlined, TableOutlined, UserAddOutlined, UserDeleteOutlined } from '@ant-design/icons';
import { App, Button, Card, Checkbox, Descriptions, Flex, Input, Modal, Select, Space, Table, Tabs, Tag } from 'antd';
import dayjs from 'dayjs';
import { useState } from 'react';
import { useNavigate, useParams } from 'react-router-dom';
import { formatSchedule, PMS, RoutePaths } from '@missngoc/core';
import { del, errorMessage, patch, post } from '../../api/client';
import { qk, useApiMutation, useClass, useClassOptions, useExams, useSessions, useStudents } from '../../api/queries';
import type { ExamRow, StudentRow } from '../../api/types';
import { AddButton, ArchiveButton, EditButton, ImportExcelButton, RowAction } from '../../components/buttons';
import { ImportModal } from '../../components/ImportModal';
import { MobileCards } from '../../components/MobileCards';
import { LOAD_FAILED_TEXT, QueryError } from '../../components/LoadError';
import { PageHeader } from '../../components/PageHeader';
import { useIsMobile } from '../../hooks/useIsMobile';
import { useCan } from '../../store';
import { formatDate } from '../../utils/format';
import { ExamFormModal } from '../exams/ExamFormModal';
import { ClassFormModal } from './ClassFormModal';
import { ClassScheduleTab } from './ClassScheduleTab';
import { StudentFormModal } from './StudentFormModal';
import { clickableRow } from '../../utils/rowProps';

export function ClassDetailPage() {
  const { id = '' } = useParams();
  const navigate = useNavigate();
  const { message } = App.useApp();
  const isMobile = useIsMobile();
  const canEdit = useCan(PMS.CLS_AD);
  const canExam = useCan(PMS.EXAM_AD);
  const canSessions = useCan(PMS.ATT_USER, PMS.GRD_USER);
  const cls = useClass(id);
  const students = useStudents(id, true);
  const sessions = useSessions(id);
  const exams = useExams({ page: 1, pageSize: 100, classId: id });
  const classOptions = useClassOptions();

  const [classForm, setClassForm] = useState(false);
  const [studentForm, setStudentForm] = useState<{ open: boolean; value: StudentRow | null }>({ open: false, value: null });
  const [importOpen, setImportOpen] = useState(false);
  const [examForm, setExamForm] = useState(false);
  const [editExam, setEditExam] = useState<ExamRow | null>(null);
  const [studentKeyword, setStudentKeyword] = useState('');
  const [showLeft, setShowLeft] = useState(false);
  const [transfer, setTransfer] = useState<{ student: StudentRow; to?: string } | null>(null);

  const refreshStudents = useApiMutation(async () => undefined, [qk.students(id), qk.class(id)]);

  const archive = async () => {
    try {
      await patch(`/classes/${id}`, { status: cls.data?.status === 'ARCHIVED' ? 'ACTIVE' : 'ARCHIVED' });
      message.success('Đã cập nhật');
      void cls.refetch();
    } catch (err) {
      message.error(errorMessage(err));
    }
  };

  const removeStudent = async (s: StudentRow) => {
    try {
      await del(`/classes/${id}/students/${s.id}`);
      message.success(`${s.fullName} đã rời lớp. Lịch sử điểm vẫn được giữ`);
      refreshStudents.mutate(undefined);
    } catch (err) {
      message.error(errorMessage(err));
    }
  };

  const doTransfer = async () => {
    if (!transfer?.to) return;
    try {
      await post(`/classes/${id}/students/${transfer.student.id}/transfer`, { toClassId: transfer.to });
      message.success('Đã chuyển lớp');
      setTransfer(null);
      refreshStudents.mutate(undefined);
    } catch (err) {
      message.error(errorMessage(err));
    }
  };

  const c = cls.data;
  const allStudents = students.data ?? [];
  const activeStudents = allStudents.filter((s) => !s.leftAt);
  const leftCount = allStudents.length - activeStudents.length;
  const kw = studentKeyword.trim().toLowerCase();
  const filteredStudents = (showLeft ? allStudents : activeStudents).filter(
    (s) => !kw || s.fullName.toLowerCase().includes(kw) || s.studentCode.toLowerCase().includes(kw),
  );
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
              children: (
                <>
                  <Flex gap={12} wrap align="center" className="toolbar">
                    <Input
                      allowClear
                      prefix={<SearchOutlined />}
                      aria-label="Tìm học sinh (tên, mã)"
                      placeholder="Tìm học sinh (tên, mã)"
                      style={{ width: 200, maxWidth: '100%' }}
                      value={studentKeyword}
                      onChange={(e) => setStudentKeyword(e.target.value)}
                    />
                    {canEdit && <AddButton icon={<UserAddOutlined />} text="Thêm học sinh vào lớp" onClick={() => setStudentForm({ open: true, value: null })} />}
                    {canEdit && <ImportExcelButton onClick={() => setImportOpen(true)} />}
                    <Button className="btn-soft" icon={<UserDeleteOutlined />} onClick={() => setShowLeft((v) => !v)}>
                      {students.data ? `Đã nghỉ (${leftCount})` : 'Đã nghỉ'}
                    </Button>
                    <Checkbox checked={showLeft} onChange={(e) => setShowLeft(e.target.checked)} style={{ marginLeft: 'auto' }}>
                      Hiển thị học sinh đã nghỉ / đã chuyển lớp
                    </Checkbox>
                  </Flex>
                  <Table<StudentRow>
                    rowKey="id"
                    loading={students.isLoading}
                    locale={{ emptyText: students.isLoadingError ? LOAD_FAILED_TEXT : undefined }}
                    dataSource={filteredStudents}
                    pagination={false}
                    scroll={{ x: true }}
                    columns={[
                      // Điện thoại: một cột Học sinh (tên + mã, không ngắt chữ) để còn chỗ cho nút thao tác
                      ...(isMobile
                        ? [
                            {
                              title: 'Học sinh',
                              key: 'student',
                              render: (_: unknown, s: StudentRow) => (
                                <>
                                  <span className="cell-link nowrap">{s.fullName}</span> {s.leftAt && <Tag>Đã nghỉ</Tag>}
                                  <div className="cell-sub">{s.studentCode}</div>
                                </>
                              ),
                            },
                          ]
                        : [
                            { title: 'Mã HS', dataIndex: 'studentCode', width: 110, render: (v: string) => <span className="cell-link">{v}</span> },
                            { title: 'Họ tên', dataIndex: 'fullName', render: (v: string) => <span className="cell-link">{v}</span> },
                          ]),
                      ...(isMobile
                        ? []
                        : [
                            { title: 'Ngày sinh', dataIndex: 'dob', render: (v: string | null) => formatDate(v) },
                            { title: 'SĐT phụ huynh', dataIndex: 'parentPhone' },
                            { title: 'Ngày vào lớp', dataIndex: 'joinedAt', render: (v: string) => formatDate(v) },
                          ]),
                      ...(isMobile
                        ? []
                        : [
                            {
                              title: 'Trạng thái',
                              key: 'state',
                              width: 130,
                              render: (_: unknown, s: StudentRow) => (s.leftAt ? <Tag>Đã nghỉ</Tag> : <span>Đang học</span>),
                            },
                          ]),
                      ...(canEdit
                        ? [
                            {
                              title: '',
                              key: 'actions',
                              width: 120,
                              render: (_: unknown, s: StudentRow) =>
                                s.leftAt ? null : (
                                  <Space size={0}>
                                    <RowAction icon={<EditOutlined />} label="Sửa" onClick={() => setStudentForm({ open: true, value: s })} />
                                    <RowAction icon={<SwapOutlined />} label="Chuyển lớp" onClick={() => setTransfer({ student: s })} />
                                    <RowAction
                                      icon={<UserDeleteOutlined />}
                                      label="Rời lớp"
                                      danger
                                      confirm={{ title: `Cho ${s.fullName} rời lớp?`, description: 'Lịch sử điểm vẫn được giữ', okText: 'Rời lớp' }}
                                      onClick={() => removeStudent(s)}
                                    />
                                  </Space>
                                ),
                            },
                          ]
                        : []),
                    ]}
                  />
                </>
              ),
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
              children: (
                <>
                  <AddButton isRender={canExam} text="Tạo bài kiểm tra" className="mb-16" onClick={() => setExamForm(true)} />
                  {isMobile ? (
                    <MobileCards<ExamRow>
                      label="Danh sách bài kiểm tra của lớp"
                      items={exams.data?.items ?? []}
                      loading={exams.isLoading}
                      rowKey={(e) => e.id}
                      onOpen={(e) => navigate(RoutePaths.examDetail(e.id))}
                      empty={exams.isLoadingError ? LOAD_FAILED_TEXT : 'Lớp chưa có bài kiểm tra'}
                      render={(e) => ({
                        title: e.title,
                        meta: `${formatDate(e.examDate)}${e.category ? ` · ${e.category.name}` : ''} · tối đa ${e.maxScore}`,
                        tags: (
                          <>
                            <Tag>
                              Đã chấm {e.counts.GRADED}/{e.counts.total}
                            </Tag>
                            {e.gradingMode === 'MANUAL' && <Tag color="purple">Nhập điểm tay</Tag>}
                            {e.status === 'OPEN' ? <Tag color="cyan">Đang mở</Tag> : <Tag>Đã lưu trữ</Tag>}
                          </>
                        ),
                      })}
                    />
                  ) : (
                  <Table
                    rowKey="id"
                    loading={exams.isLoading}
                    locale={{ emptyText: exams.isLoadingError ? LOAD_FAILED_TEXT : undefined }}
                    dataSource={exams.data?.items}
                    pagination={false}
                    scroll={{ x: true }}
                    onRow={(r) => clickableRow(() => navigate(RoutePaths.examDetail(r.id)))}
                    columns={[
                      {
                        title: 'Tên bài kiểm tra',
                        dataIndex: 'title',
                        render: (v: string, e) => (
                          <>
                            <b>{v}</b>
                            {e.gradingMode === 'MANUAL' && <Tag color="purple" className="ml-8">Nhập điểm tay</Tag>}
                          </>
                        ),
                      },
                      ...(isMobile ? [] : [{ title: 'Loại bài', key: 'category', width: 140, render: (_: unknown, e: ExamRow) => e.category?.name ?? '—' }]),
                      { title: 'Ngày kiểm tra', dataIndex: 'examDate', width: 140, render: (v: string) => formatDate(v) },
                      ...(isMobile ? [] : [{ title: 'Điểm tối đa', dataIndex: 'maxScore', width: 120 }]),
                      { title: 'Đã chấm', key: 'graded', width: 110, render: (_: unknown, e: ExamRow) => `${e.counts.GRADED} / ${e.counts.total}` },
                      {
                        title: 'Trạng thái',
                        dataIndex: 'status',
                        width: 130,
                        render: (v: ExamRow['status']) => (v === 'OPEN' ? <Tag color="cyan">Đang mở</Tag> : <Tag>Đã lưu trữ</Tag>),
                      },
                      {
                        title: '',
                        key: 'go',
                        width: 100,
                        render: (_: unknown, e: ExamRow) => (
                          <Space size={0} onClick={(ev) => ev.stopPropagation()}>
                            <RowAction isRender={canExam} icon={<EditOutlined />} label="Sửa bài kiểm tra" onClick={() => setEditExam(e)} />
                            <RowAction icon={<ArrowRightOutlined className="cell-link" />} label="Mở bài kiểm tra" onClick={() => navigate(RoutePaths.examDetail(e.id))} />
                          </Space>
                        ),
                      },
                    ]}
                  />
                  )}
                </>
              ),
            },
          ]}
        />
      </Card>

      <ClassFormModal open={classForm} value={c ?? null} onClose={() => setClassForm(false)} onSaved={() => void cls.refetch()} />
      <StudentFormModal
        open={studentForm.open}
        classId={id}
        value={studentForm.value}
        onClose={() => setStudentForm({ open: false, value: null })}
        onSaved={() => refreshStudents.mutate(undefined)}
      />
      <ImportModal
        open={importOpen}
        onClose={() => setImportOpen(false)}
        type="students"
        specParams={{ classId: id }}
        uploadUrl={`/classes/${id}/students/import`}
        onSaved={() => refreshStudents.mutate(undefined)}
      />
      <ExamFormModal open={examForm} value={null} defaultClassId={id} onClose={() => setExamForm(false)} onSaved={(e) => navigate(RoutePaths.examDetail(e.id))} />
      <ExamFormModal open={!!editExam} value={editExam} onClose={() => setEditExam(null)} onSaved={() => void exams.refetch()} />
      <Modal
        open={!!transfer}
        title={`Chuyển lớp: ${transfer?.student.fullName ?? ''}`}
        okText="Chuyển"
        cancelText="Huỷ"
        okButtonProps={{ disabled: !transfer?.to }}
        onOk={doTransfer}
        onCancel={() => setTransfer(null)}
      >
        <p className="muted">Điểm ở lớp cũ vẫn được giữ.</p>
        <Select
          className="w-full"
          placeholder="Chọn lớp mới"
          value={transfer?.to}
          onChange={(v) => setTransfer((t) => (t ? { ...t, to: v } : t))}
          showSearch={{ optionFilterProp: 'label' }}
          options={(classOptions.data ?? []).filter((o) => o.id !== id).map((o) => ({ value: o.id, label: o.label }))}
        />
      </Modal>
    </div>
  );
}
