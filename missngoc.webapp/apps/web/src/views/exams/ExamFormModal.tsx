import { CheckOutlined } from '@ant-design/icons';
import { App, Button, DatePicker, Form, Input, InputNumber, Modal, Segmented, Select } from 'antd';
import dayjs, { type Dayjs } from 'dayjs';
import { useEffect, useMemo } from 'react';
import { PMS, WEEKDAY_LABEL, type GradingMode } from '@missngoc/core';
import { errorMessage, patch, post } from '../../api/client';
import { useCategories, useClassOptions, useSessions } from '../../api/queries';
import type { ExamRow } from '../../api/types';
import { useCan } from '../../store';

interface Values {
  classId: string;
  title: string;
  examDate: Dayjs;
  maxScore: number;
  sessionId: string | null;
  categoryId: string | null;
  // Chỉ khi sửa bài chấm AI: số câu, bộ lựa chọn (thường do nhập đáp án Excel / ExamDSL tự cập nhật)
  questionCount: number;
  options: string;
}

const ymd = (iso: string) => iso.slice(0, 10);
const NO_SESSION = '';

/**
 * Tạo / sửa bài kiểm tra: tên, ngày, điểm tối đa, buổi học, loại bài (trọng số khi tính điểm trung bình).
 * Gắn buổi học thì điểm của bài hiện ở trang buổi học, và điểm danh buổi đó hiện ở trang bài.
 * Số câu và đáp án nhập sau ở trang bài (Soạn đáp án bằng AI hoặc ExamDSL).
 */
export function ExamFormModal({
  open,
  value,
  defaultClassId,
  defaultMode,
  defaultDate,
  defaultSessionId,
  onClose,
  onSaved,
}: {
  open: boolean;
  value: ExamRow | null;
  defaultClassId?: string;
  /** Mở từ sổ điểm thì mặc định "Nhập điểm tay" */
  defaultMode?: GradingMode;
  defaultDate?: string;
  /** Mở từ một buổi học thì gắn sẵn buổi đó */
  defaultSessionId?: string;
  onClose: () => void;
  onSaved: (e: ExamRow) => void;
}) {
  const { message } = App.useApp();
  const [form] = Form.useForm<Values>();
  const classes = useClassOptions();
  const categories = useCategories();
  // Không có quyền quản lý bài kiểm tra thì chỉ tạo được bài nhập điểm tay
  const canAi = useCan(PMS.EXAM_AD);
  const gradingMode: GradingMode = value?.gradingMode ?? (canAi ? (defaultMode ?? 'AI') : 'MANUAL');
  const graded = value ? value.counts.GRADED + value.counts.NEEDS_REVIEW > 0 : false;
  const classId = Form.useWatch('classId', form) ?? value?.class.id ?? defaultClassId;
  const sessions = useSessions(open ? classId : undefined);

  const sortedCategories = useMemo(() => [...(categories.data ?? [])].sort((a, b) => a.sortOrder - b.sortOrder), [categories.data]);
  const sessionByDate = useMemo(() => new Map((sessions.data ?? []).map((s) => [ymd(s.date), s.id])), [sessions.data]);

  useEffect(() => {
    if (!open) return;
    if (value) {
      form.setFieldsValue({
        classId: value.class.id,
        title: value.title,
        examDate: dayjs(ymd(value.examDate)),
        maxScore: value.maxScore,
        sessionId: value.session?.id ?? NO_SESSION,
        categoryId: value.category?.id ?? null,
        questionCount: value.questionCount,
        options: value.options,
      });
    } else {
      form.resetFields();
      form.setFieldsValue({
        classId: defaultClassId,
        examDate: defaultDate ? dayjs(defaultDate) : dayjs(),
        maxScore: 10,
        sessionId: defaultSessionId ?? NO_SESSION,
      });
    }
  }, [open, value, defaultClassId, defaultDate, defaultSessionId, form]);

  // Bài mới: loại bài mặc định là loại đầu danh sách (kiểm tra thường xuyên, trọng số 1)
  useEffect(() => {
    if (open && !value && form.getFieldValue('categoryId') === undefined && sortedCategories[0]) {
      form.setFieldValue('categoryId', sortedCategories[0].id);
    }
  }, [open, value, sortedCategories, form]);

  // Bài mới chưa chọn buổi: ngày kiểm tra trùng ngày có buổi học thì gắn sẵn buổi đó
  useEffect(() => {
    if (!open || value || form.getFieldValue('sessionId')) return;
    const d = form.getFieldValue('examDate') as Dayjs | undefined;
    const sid = d && sessionByDate.get(d.format('YYYY-MM-DD'));
    if (sid) form.setFieldValue('sessionId', sid);
  }, [open, value, sessionByDate, form]);

  const onValuesChange = (changed: Partial<Values>) => {
    // Chọn buổi học thì ngày kiểm tra theo ngày của buổi
    if (changed.sessionId) {
      const s = sessions.data?.find((x) => x.id === changed.sessionId);
      if (s) form.setFieldValue('examDate', dayjs(ymd(s.date)));
    }
    // Đổi ngày sang ngày có buổi học thì gắn buổi đó; ngày không có buổi thì bỏ gắn
    if (changed.examDate) {
      form.setFieldValue('sessionId', sessionByDate.get(changed.examDate.format('YYYY-MM-DD')) ?? NO_SESSION);
    }
    if (changed.classId) form.setFieldValue('sessionId', NO_SESSION);
  };

  const submit = async () => {
    const v = await form.validateFields();
    const body = {
      title: v.title,
      examDate: v.examDate.format('YYYY-MM-DD'),
      maxScore: v.maxScore,
      sessionId: v.sessionId || null,
      categoryId: v.categoryId ?? null,
      // Trọng số lấy theo loại bài
      weight: null,
      ...(value && gradingMode === 'AI' ? { questionCount: v.questionCount, options: v.options } : {}),
    };
    try {
      const saved = value
        ? await patch<ExamRow>(`/exams/${value.id}`, body)
        : await post<ExamRow>('/exams', { ...body, classId: v.classId, gradingMode });
      message.success(value ? 'Đã lưu' : 'Đã tạo bài kiểm tra');
      onSaved(saved);
      onClose();
    } catch (err) {
      message.error(errorMessage(err));
    }
  };

  const sessionOptions = [
    { value: NO_SESSION, label: 'Không gắn buổi học' },
    // Buổi gần hôm nay nhất lên đầu (buổi vừa học và buổi sắp tới), không dồn các buổi xa trong tương lai lên trước
    ...[...(sessions.data ?? [])]
      .sort((a, b) => {
        const now = Date.parse(`${dayjs().format('YYYY-MM-DD')}T00:00:00Z`);
        const gap = (iso: string) => Math.abs(Date.parse(`${ymd(iso)}T00:00:00Z`) - now);
        return gap(a.date) - gap(b.date) || b.date.localeCompare(a.date);
      })
      .map((s) => ({
        value: s.id,
        label: `Buổi ${s.number} · ${WEEKDAY_LABEL[dayjs(ymd(s.date)).day() || 7]} ${ymd(s.date).split('-').reverse().join('/')}`,
      })),
  ];

  return (
    <Modal
      open={open}
      title={value ? 'Sửa bài kiểm tra' : 'Tạo bài kiểm tra'}
      onCancel={onClose}
      destroyOnHidden
      footer={
        <>
          <Button onClick={onClose}>Huỷ</Button>
          <Button type="primary" icon={<CheckOutlined />} onClick={() => void submit()}>
            Lưu
          </Button>
        </>
      }
    >
      <Form form={form} layout="vertical" requiredMark={false} onValuesChange={onValuesChange}>
        {/* Mở từ trang lớp thì đã biết lớp */}
        <Form.Item name="classId" label="Lớp" hidden={!!(value || defaultClassId)} rules={[{ required: true, message: 'Chọn lớp' }]}>
          <Select
            disabled={!!value}
            showSearch={{ optionFilterProp: 'label' }}
            placeholder="Chọn lớp"
            options={(classes.data ?? []).map((c) => ({ value: c.id, label: c.label }))}
          />
        </Form.Item>
        <Form.Item name="title" label="Tên bài kiểm tra *" rules={[{ required: true, message: 'Nhập tên bài kiểm tra' }]}>
          <Input maxLength={150} placeholder="Kiểm tra Unit 5" autoFocus={!value} />
        </Form.Item>
        <Form.Item name="examDate" label="Ngày kiểm tra" rules={[{ required: true, message: 'Chọn ngày kiểm tra' }]}>
          <DatePicker format="DD/MM/YYYY" allowClear={false} inputReadOnly style={{ width: '100%' }} />
        </Form.Item>
        <Form.Item name="maxScore" label="Điểm tối đa" rules={[{ required: true, message: 'Nhập điểm tối đa' }]}>
          <InputNumber min={1} max={1000} inputMode="decimal" style={{ width: '100%' }} />
        </Form.Item>
        <Form.Item name="sessionId" label="Buổi học" extra="Gắn buổi học: điểm bài này hiện ở buổi học, điểm danh buổi đó hiện ở bài kiểm tra">
          <Select options={sessionOptions} loading={sessions.isLoading} disabled={!classId} />
        </Form.Item>
        <Form.Item name="categoryId" label="Loại bài (trọng số)" extra="Trọng số dùng khi tính điểm trung bình. Admin sửa loại bài và trọng số ở Quản trị → Sổ điểm và trọng số">
          <Select
            allowClear
            placeholder="Không chọn (trọng số 1)"
            loading={categories.isLoading}
            options={sortedCategories.map((c) => ({ value: c.id, label: `${c.name} — trọng số ${c.weight}` }))}
          />
        </Form.Item>
        {value && gradingMode === 'AI' && (
          <>
            <Form.Item name="questionCount" label="Số câu" rules={[{ required: true }]} extra={graded ? 'Bài đã có kết quả chấm, không đổi được số câu' : 'Nhập đáp án bằng AI hoặc ExamDSL sẽ tự cập nhật'}>
              <InputNumber min={1} max={200} disabled={graded} style={{ width: '100%' }} />
            </Form.Item>
            <Form.Item name="options" label="Bộ lựa chọn" rules={[{ required: true }]}>
              <Segmented disabled={graded} options={[{ label: 'A–D', value: 'ABCD' }, { label: 'A–E', value: 'ABCDE' }]} />
            </Form.Item>
          </>
        )}
      </Form>
    </Modal>
  );
}
