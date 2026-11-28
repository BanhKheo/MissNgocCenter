import { CodeOutlined } from '@ant-design/icons';
import { App, Button, DatePicker, Form, Input, InputNumber, Modal, Segmented, Select } from 'antd';
import dayjs, { type Dayjs } from 'dayjs';
import { useEffect } from 'react';
import { useNavigate } from 'react-router-dom';
import { PMS, RoutePaths, type GradingMode } from '@missngoc/core';
import { errorMessage, patch, post } from '../../api/client';
import { useClassOptions } from '../../api/queries';
import type { ExamRow } from '../../api/types';
import { useCan } from '../../store';

interface Values {
  classId: string;
  title: string;
  examDate: Dayjs;
  gradingMode: GradingMode;
  questionCount: number;
  options: string;
  maxScore: number;
}
// Loại bài, hệ số riêng, gợi ý bố cục: backend vẫn nhận, giao diện tạm ẩn. Không gửi lên thì giá trị cũ giữ nguyên.

export function ExamFormModal({
  open,
  value,
  defaultClassId,
  defaultMode,
  defaultDate,
  onClose,
  onSaved,
}: {
  open: boolean;
  value: ExamRow | null;
  defaultClassId?: string;
  /** Mở từ sổ điểm thì mặc định "Nhập điểm tay" */
  defaultMode?: GradingMode;
  defaultDate?: string;
  onClose: () => void;
  onSaved: (e: ExamRow) => void;
}) {
  const { message } = App.useApp();
  const navigate = useNavigate();
  const [form] = Form.useForm<Values>();
  const classes = useClassOptions();
  // Không có quyền quản lý bài kiểm tra thì chỉ tạo được bài nhập điểm tay
  const canAi = useCan(PMS.EXAM_AD);
  const mode = Form.useWatch('gradingMode', form);
  const manual = (value?.gradingMode ?? mode) === 'MANUAL';
  const graded = value ? value.counts.GRADED + value.counts.NEEDS_REVIEW > 0 : false;

  useEffect(() => {
    if (!open) return;
    if (value) {
      form.setFieldsValue({
        classId: value.class.id,
        title: value.title,
        examDate: dayjs(value.examDate),
        gradingMode: value.gradingMode,
        questionCount: value.questionCount,
        options: value.options,
        maxScore: value.maxScore,
      });
    } else {
      form.resetFields();
      form.setFieldsValue({
        classId: defaultClassId,
        examDate: defaultDate ? dayjs(defaultDate) : dayjs(),
        gradingMode: canAi ? (defaultMode ?? 'AI') : 'MANUAL',
        options: 'ABCD',
        maxScore: 10,
        questionCount: 40,
      });
    }
  }, [open, value, defaultClassId, defaultMode, defaultDate, canAi, form]);

  const submit = async () => {
    const v = await form.validateFields();
    const body = {
      title: v.title,
      examDate: v.examDate.format('YYYY-MM-DD'),
      maxScore: v.maxScore,
      ...(manual ? {} : { questionCount: v.questionCount, options: v.options }),
    };
    try {
      const saved = value
        ? await patch<ExamRow>(`/exams/${value.id}`, body)
        : await post<ExamRow>('/exams', { ...body, classId: v.classId, gradingMode: v.gradingMode });
      message.success(value ? 'Đã lưu' : 'Đã tạo bài kiểm tra');
      onSaved(saved);
      onClose();
    } catch (err) {
      message.error(errorMessage(err));
    }
  };

  /** Tạo bài AI bằng file đề ExamDSL: số câu, đáp án, thang điểm soạn trong file; lớp, ngày mang theo */
  const openDsl = async () => {
    const v = await form.validateFields(['classId', 'examDate']);
    const all = form.getFieldsValue();
    const q = new URLSearchParams({ classId: v.classId, date: v.examDate.format('YYYY-MM-DD') });
    if (all.title) q.set('title', all.title);
    onClose();
    navigate(`${RoutePaths.examCreateDsl}?${q.toString()}`);
  };

  return (
    <Modal
      open={open}
      title={value ? 'Sửa bài kiểm tra' : 'Tạo bài kiểm tra'}
      onCancel={onClose}
      destroyOnHidden
      footer={
        <>
          <Button onClick={onClose}>Huỷ</Button>
          {!value && !manual && canAi && (
            <Button icon={<CodeOutlined />} onClick={() => void openDsl()}>
              Soạn bằng ExamDSL
            </Button>
          )}
          <Button type="primary" onClick={() => void submit()}>
            Lưu
          </Button>
        </>
      }
    >
      <Form form={form} layout="vertical" requiredMark={false}>
        <Form.Item name="classId" label="Lớp" rules={[{ required: true, message: 'Chọn lớp' }]}>
          <Select
            disabled={!!value}
            showSearch={{ optionFilterProp: 'label' }}
            placeholder="Chọn lớp"
            options={(classes.data ?? []).map((c) => ({ value: c.id, label: c.label }))}
          />
        </Form.Item>
        {/* Bài mới luôn là chụp ảnh + AI chấm; người duyệt sửa tay từng câu ở trang Duyệt */}
        <Form.Item name="gradingMode" hidden>
          <Input />
        </Form.Item>
        <Form.Item name="title" label="Tên bài" rules={[{ required: true, message: 'Nhập tên bài' }]}>
          <Input maxLength={150} placeholder={manual ? 'Kiểm tra nói Unit 2' : 'Kiểm tra giữa kỳ Unit 1–4'} />
        </Form.Item>
        <Form.Item name="examDate" label="Ngày kiểm tra" rules={[{ required: true }]}>
          <DatePicker format="DD/MM/YYYY" style={{ width: '100%' }} />
        </Form.Item>
        {!manual && (
          <>
            <Form.Item name="questionCount" label="Số câu" rules={[{ required: true }]} extra={graded ? 'Bài đã có kết quả chấm, không đổi được số câu' : undefined}>
              <InputNumber min={1} max={200} disabled={graded} style={{ width: '100%' }} />
            </Form.Item>
            <Form.Item name="options" label="Bộ lựa chọn" rules={[{ required: true }]}>
              <Segmented disabled={graded} options={[{ label: 'A–D', value: 'ABCD' }, { label: 'A–E', value: 'ABCDE' }]} />
            </Form.Item>
          </>
        )}
        <Form.Item name="maxScore" label="Thang điểm" rules={[{ required: true }]}>
          <InputNumber min={1} max={1000} style={{ width: '100%' }} />
        </Form.Item>
      </Form>
    </Modal>
  );
}
