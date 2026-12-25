import { CalendarOutlined, PlusOutlined } from '@ant-design/icons';
import { useQueryClient } from '@tanstack/react-query';
import { App, Button, Card, DatePicker, Flex, Form, Input, Modal, Segmented, Table } from 'antd';
import dayjs, { type Dayjs } from 'dayjs';
import { useEffect, useMemo, useRef, useState } from 'react';
import { useNavigate, useParams } from 'react-router-dom';
import { PMS, RoutePaths } from '@missngoc/core';
import { del, downloadBlob, errorMessage, post, put, saveBlob } from '../../api/client';
import { qk, useClass, useGradebook } from '../../api/queries';
import type { GbColumn, GbRow, Gradebook } from '../../api/types';
import { EDIT_SESSIONS } from '../../auth/permissions';
import { ExportExcelButton } from '../../components/buttons';
import { LOAD_FAILED_TEXT, QueryError } from '../../components/LoadError';
import { PageHeader } from '../../components/PageHeader';
import { useIsMobile } from '../../hooks/useIsMobile';
import { useCan } from '../../store';
import { ExamFormModal } from '../exams/ExamFormModal';
import { gradebookColumns, type Active } from './gradebookColumns';
import { useGridKeys } from './useGridKeys';

type Period = { mode: 'all' } | { mode: 'month'; month: Dayjs };
/**
 * Sổ điểm lớp: điểm danh, bài tập về nhà, điểm các bài kiểm tra (AI chấm hoặc nhập tay),
 * điểm trung bình có hệ số và xếp hạng. Màu theo mẫu sổ điểm trong Quản trị.
 */
export function GradebookPage() {
  const { id = '' } = useParams();
  const navigate = useNavigate();
  const { message, modal } = App.useApp();
  const queryClient = useQueryClient();
  const isMobile = useIsMobile();
  const canEdit = useCan(...EDIT_SESSIONS);
  const canAddExam = useCan(PMS.ATT_USER, PMS.EXAM_AD);
  const cls = useClass(id);

  const [period, setPeriod] = useState<Period>({ mode: 'all' });
  const params = useMemo(
    () =>
      period.mode === 'month'
        ? { from: period.month.startOf('month').format('YYYY-MM-DD'), to: period.month.endOf('month').format('YYYY-MM-DD') }
        : {},
    [period],
  );
  const gb = useGradebook(id, params);
  const g = gb.data;
  const queryKey = qk.gradebook(id, params);

  const { gridProps, focusCell } = useGridKeys();
  const [active, setActive] = useState<Active>(null);
  const returnTo = useRef<Active>(null);
  const close = () => {
    returnTo.current = active;
    setActive(null);
  };
  // Đóng hộp nhập thì trả focus về ô vừa mở, trừ khi người dùng đã bấm sang chỗ khác
  useEffect(() => {
    const cell = returnTo.current;
    if (active || !cell) return;
    returnTo.current = null;
    const el = document.activeElement;
    if (!el || el === document.body || el.closest('.gb-editor')) focusCell(cell.row, cell.col);
  }, [active, focusCell]);

  const [sessionOpen, setSessionOpen] = useState(false);
  const [examOpen, setExamOpen] = useState(false);
  const [exporting, setExporting] = useState(false);
  const [sessionForm] = Form.useForm<{ date: Dayjs; note?: string }>();

  const refresh = () => void queryClient.invalidateQueries({ queryKey: ['classes', id, 'gradebook'] });

  /** Sửa ngay trên lưới để điểm danh nhanh, rồi tải lại để tính lại tổng buổi và trung bình */
  const patchCell = (studentId: string, key: string, value: string | null) => {
    queryClient.setQueryData<Gradebook>(queryKey, (old) => {
      if (!old) return old;
      const codes = key.startsWith('att:') ? old.attendanceCodes : old.homeworkCodes;
      const conf = codes.find((c) => c.code === value);
      return {
        ...old,
        rows: old.rows.map((r) =>
          r.studentId === studentId ? { ...r, cells: { ...r.cells, [key]: { value, style: conf?.fill || conf?.font ? { fill: conf.fill, font: conf.font } : undefined } } } : r,
        ),
      };
    });
  };

  const setAttendance = async (col: GbColumn, items: { studentId: string; value: string | null }[]) => {
    const field = col.kind === 'attendance' ? 'status' : 'homework';
    close();
    items.forEach((i) => patchCell(i.studentId, col.key, i.value));
    try {
      await put(`/class-sessions/${col.sessionId}/attendance`, { items: items.map((i) => ({ studentId: i.studentId, [field]: i.value })) });
    } catch (err) {
      message.error(errorMessage(err));
    }
    refresh();
  };

  const setScore = async (col: GbColumn, studentId: string, score: number | null, absent?: boolean) => {
    close();
    try {
      await put(`/exams/${col.examId}/scores/${studentId}`, { score, absent });
      void queryClient.invalidateQueries({ queryKey: qk.exam(col.examId!) });
      void queryClient.invalidateQueries({ queryKey: qk.submissions(col.examId!) });
    } catch (err) {
      message.error(errorMessage(err));
    }
    refresh();
  };

  const addSession = async () => {
    const v = await sessionForm.validateFields();
    try {
      await post(`/classes/${id}/sessions`, { date: v.date.format('YYYY-MM-DD'), note: v.note || undefined });
      message.success(`Đã thêm buổi ${v.date.format('DD/MM')}`);
      setSessionOpen(false);
      refresh();
    } catch (err) {
      message.error(errorMessage(err));
    }
  };

  const deleteSession = (col: GbColumn) =>
    modal.confirm({
      title: `Xoá buổi ${col.title} (${col.subtitle})?`,
      content: 'Điểm danh và bài tập của buổi này sẽ bị xoá. Điểm các bài kiểm tra không bị ảnh hưởng.',
      okText: 'Xoá buổi',
      okButtonProps: { danger: true },
      cancelText: 'Huỷ',
      onOk: async () => {
        try {
          await del(`/class-sessions/${col.sessionId}`);
          refresh();
        } catch (err) {
          message.error(errorMessage(err));
        }
      },
    });

  const exportXlsx = async () => {
    setExporting(true);
    try {
      const { blob, fileName } = await downloadBlob(`/classes/${id}/gradebook`, { params: { ...params, format: 'xlsx' } });
      saveBlob(blob, fileName ?? 'so-diem.xlsx');
    } catch (err) {
      message.error(errorMessage(err));
    } finally {
      setExporting(false);
    }
  };

  const columns = g
    ? gradebookColumns({
        g,
        canEdit,
        isMobile,
        active,
        setActive,
        close,
        navigate,
        onAttendance: (col, items) => void setAttendance(col, items),
        onScore: (col, studentId, score, absent) => void setScore(col, studentId, score, absent),
        onDeleteSession: deleteSession,
      })
    : [];

  return (
    <div>
      <PageHeader
        back={{ label: cls.data?.name ?? 'Lớp học', to: RoutePaths.classDetail(id) }}
        title={g?.title ?? 'Sổ điểm'}
        subtitle={g?.subtitle}
        actions={
          <>
            {canEdit && (
              <Button
                icon={<CalendarOutlined />}
                onClick={() => {
                  sessionForm.setFieldsValue({ date: dayjs(), note: undefined });
                  setSessionOpen(true);
                }}
              >
                Thêm buổi học
              </Button>
            )}
            {canAddExam && (
              <Button icon={<PlusOutlined />} onClick={() => setExamOpen(true)}>
                Thêm cột điểm
              </Button>
            )}
            <ExportExcelButton loading={exporting} onClick={exportXlsx} disabled={!g} />
          </>
        }
      />

      <Flex gap={8} wrap align="center" className="mb-12">
        <Segmented
          value={period.mode}
          onChange={(v) => setPeriod(v === 'month' ? { mode: 'month', month: dayjs() } : { mode: 'all' })}
          options={[
            { label: 'Cả khoá', value: 'all' },
            { label: 'Theo tháng', value: 'month' },
          ]}
        />
        {period.mode === 'month' && (
          <DatePicker aria-label="Tháng" picker="month" format="MM/YYYY" allowClear={false} value={period.month} onChange={(m) => m && setPeriod({ mode: 'month', month: m })} />
        )}
      </Flex>

      <QueryError query={gb} what="sổ điểm" />
      <Card styles={{ body: { padding: 0 } }}>
        <div {...gridProps}>
          <Table<GbRow>
            className="gb-table"
            rowKey="key"
            size="small"
            bordered
            sticky
            loading={gb.isLoading || gb.isFetching}
            pagination={false}
            dataSource={g?.rows}
            columns={columns}
            scroll={{ x: 'max-content' }}
            locale={{ emptyText: gb.isLoadingError ? LOAD_FAILED_TEXT : 'Lớp chưa có học sinh' }}
          />
        </div>
      </Card>

      {g && (
        <p className="hint">
          Điểm danh: {g.attendanceCodes.map((c) => `${c.code} = ${c.label}`).join(', ')} · Bài tập: {g.homeworkCodes.map((c) => `${c.code} = ${c.label}`).join(', ')} · V = vắng
          kiểm tra, không tính vào điểm trung bình · * = AI chấm, chờ duyệt · Điểm dưới {g.lowScore.below} (thang 10) được tô màu.
          {canEdit && ' Chạm vào ô để điểm danh hoặc nhập điểm; chạm tiêu đề buổi để điểm danh cả lớp. Bàn phím: mũi tên để sang ô khác, Enter để mở, Esc để đóng.'}
        </p>
      )}

      <Modal open={sessionOpen} title="Thêm buổi học" okText="Thêm" cancelText="Huỷ" onOk={addSession} onCancel={() => setSessionOpen(false)} destroyOnHidden>
        <Form form={sessionForm} layout="vertical" requiredMark="optional">
          <Form.Item name="date" label="Ngày học" rules={[{ required: true, message: 'Chọn ngày' }]} extra="Buổi không kiểm tra thì chỉ có điểm danh và bài tập">
            <DatePicker format="DD/MM/YYYY" className="w-full" />
          </Form.Item>
          <Form.Item name="note" label="Ghi chú">
            <Input maxLength={200} placeholder="Ví dụ: Unit 2 lesson 3" />
          </Form.Item>
        </Form>
      </Modal>

      <ExamFormModal
        open={examOpen}
        value={null}
        defaultClassId={id}
        defaultMode="MANUAL"
        defaultDate={period.mode === 'month' && !period.month.isSame(dayjs(), 'month') ? period.month.startOf('month').format('YYYY-MM-DD') : undefined}
        onClose={() => setExamOpen(false)}
        onSaved={() => refresh()}
      />
    </div>
  );
}
