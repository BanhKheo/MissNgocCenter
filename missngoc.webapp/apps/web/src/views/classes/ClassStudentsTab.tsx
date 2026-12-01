import { EditOutlined, SearchOutlined, SwapOutlined, UserAddOutlined, UserDeleteOutlined } from '@ant-design/icons';
import { App, Button, Checkbox, Flex, Input, Modal, Select, Space, Table, Tag } from 'antd';
import { useState } from 'react';
import { del, errorMessage, post } from '../../api/client';
import { qk, useApiMutation, useClassOptions, type useStudents } from '../../api/queries';
import type { StudentRow } from '../../api/types';
import { AddButton, ImportExcelButton, RowAction } from '../../components/buttons';
import { ImportModal } from '../../components/ImportModal';
import { LOAD_FAILED_TEXT } from '../../components/LoadError';
import { useIsMobile } from '../../hooks/useIsMobile';
import { formatDate } from '../../utils/format';
import { matches } from '../../utils/text';
import { StudentFormModal } from './StudentFormModal';

/** Tab Học sinh của lớp: tìm, thêm, nhập Excel, chuyển lớp, rời lớp */
export function ClassStudentsTab({ classId, students, canEdit }: { classId: string; students: ReturnType<typeof useStudents>; canEdit: boolean }) {
  const { message } = App.useApp();
  const isMobile = useIsMobile();
  const classOptions = useClassOptions();
  const [studentForm, setStudentForm] = useState<{ open: boolean; value: StudentRow | null }>({ open: false, value: null });
  const [importOpen, setImportOpen] = useState(false);
  const [studentKeyword, setStudentKeyword] = useState('');
  const [showLeft, setShowLeft] = useState(false);
  const [transfer, setTransfer] = useState<{ student: StudentRow; to?: string } | null>(null);
  const refreshStudents = useApiMutation(async () => undefined, [qk.students(classId), qk.class(classId)]);

  const removeStudent = async (s: StudentRow) => {
    try {
      await del(`/classes/${classId}/students/${s.id}`);
      message.success(`${s.fullName} đã rời lớp. Lịch sử điểm vẫn được giữ`);
      refreshStudents.mutate(undefined);
    } catch (err) {
      message.error(errorMessage(err));
    }
  };

  const doTransfer = async () => {
    if (!transfer?.to) return;
    try {
      await post(`/classes/${classId}/students/${transfer.student.id}/transfer`, { toClassId: transfer.to });
      message.success('Đã chuyển lớp');
      setTransfer(null);
      refreshStudents.mutate(undefined);
    } catch (err) {
      message.error(errorMessage(err));
    }
  };

  const allStudents = students.data ?? [];
  const activeStudents = allStudents.filter((s) => !s.leftAt);
  const leftCount = allStudents.length - activeStudents.length;
  const filteredStudents = (showLeft ? allStudents : activeStudents).filter(
    (s) => matches(studentKeyword, s.fullName, s.studentCode),
  );

  return (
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
                  title: <span className="sr-only">Thao tác</span>,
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

      <StudentFormModal
        open={studentForm.open}
        classId={classId}
        value={studentForm.value}
        onClose={() => setStudentForm({ open: false, value: null })}
        onSaved={() => refreshStudents.mutate(undefined)}
      />
      <ImportModal
        open={importOpen}
        onClose={() => setImportOpen(false)}
        type="students"
        specParams={{ classId }}
        uploadUrl={`/classes/${classId}/students/import`}
        onSaved={() => refreshStudents.mutate(undefined)}
      />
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
          aria-label="Chọn lớp mới"
          placeholder="Chọn lớp mới"
          value={transfer?.to}
          onChange={(v) => setTransfer((t) => (t ? { ...t, to: v } : t))}
          showSearch={{ optionFilterProp: 'label' }}
          options={(classOptions.data ?? []).filter((o) => o.id !== classId).map((o) => ({ value: o.id, label: o.label }))}
        />
      </Modal>
    </>
  );
}
