import { App, Checkbox, Form, Input, Modal, Select, TimePicker } from 'antd';
import dayjs, { type Dayjs } from 'dayjs';
import { useEffect } from 'react';
import { WEEKDAY_LABEL } from '@missngoc/core';
import { errorMessage, patch, post } from '../../api/client';
import { useUserOptions } from '../../api/queries';
import type { ClassRow } from '../../api/types';

// Trình độ và thời gian khoá học: backend vẫn nhận, giao diện tạm ẩn cho gọn
interface Values {
  code?: string;
  name: string;
  teacherId?: string;
  scheduleDays?: number[];
  hours?: [Dayjs, Dayjs] | null;
}

const HH_MM = 'HH:mm';
const DAY_OPTIONS = [1, 2, 3, 4, 5, 6, 7].map((d) => ({ value: d, label: WEEKDAY_LABEL[d] }));
const toTime = (hhmm: string | null) => (hhmm ? dayjs(`2000-01-01 ${hhmm}`) : null);

export function ClassFormModal({ open, value, onClose, onSaved }: { open: boolean; value: ClassRow | null; onClose: () => void; onSaved: (c: ClassRow) => void }) {
  const { message } = App.useApp();
  const [form] = Form.useForm<Values>();
  const teachers = useUserOptions(open);

  useEffect(() => {
    if (!open) return;
    form.resetFields();
    if (!value) return;
    const start = toTime(value.scheduleStart);
    const end = toTime(value.scheduleEnd);
    form.setFieldsValue({
      code: value.code ?? undefined,
      name: value.name,
      teacherId: value.teacher?.id,
      scheduleDays: value.scheduleDays,
      hours: start && end ? [start, end] : undefined,
    });
  }, [open, value, form]);

  const submit = async () => {
    const v = await form.validateFields();
    const body = {
      code: v.code?.trim() ?? '',
      name: v.name,
      teacherId: v.teacherId ?? null,
      scheduleDays: v.scheduleDays ?? [],
      scheduleStart: v.hours ? v.hours[0].format(HH_MM) : null,
      scheduleEnd: v.hours ? v.hours[1].format(HH_MM) : null,
    };
    try {
      const saved = value ? await patch<ClassRow>(`/classes/${value.id}`, body) : await post<ClassRow>('/classes', body);
      message.success(value ? 'Đã lưu lớp' : 'Đã tạo lớp');
      onSaved(saved);
      onClose();
    } catch (err) {
      message.error(errorMessage(err));
    }
  };

  return (
    <Modal open={open} title={value ? 'Sửa lớp' : 'Thêm lớp học'} onCancel={onClose} onOk={submit} okText="Lưu" cancelText="Huỷ" destroyOnHidden>
      <Form form={form} layout="vertical" requiredMark={false}>
        <Form.Item name="code" label="Mã lớp" extra="Không bắt buộc, không trùng với lớp khác" normalize={(v: string) => v?.toUpperCase()}>
          <Input placeholder="Ví dụ: IE22" maxLength={30} />
        </Form.Item>
        <Form.Item name="name" label="Tên lớp" rules={[{ required: true, message: 'Nhập tên lớp' }]}>
          <Input placeholder="Ví dụ: Starters 3A" maxLength={100} />
        </Form.Item>
        <Form.Item name="teacherId" label="Giáo viên">
          <Select
            allowClear
            placeholder="Chọn giáo viên"
            showSearch={{ optionFilterProp: 'label' }}
            loading={teachers.isLoading}
            options={(teachers.data ?? []).map((u) => ({ value: u.id, label: u.label }))}
          />
        </Form.Item>
        <Form.Item name="scheduleDays" label="Thứ học trong tuần">
          <Checkbox.Group options={DAY_OPTIONS} />
        </Form.Item>
        <Form.Item name="hours" label="Giờ học">
          <TimePicker.RangePicker format={HH_MM} minuteStep={5} needConfirm={false} placeholder={['Bắt đầu', 'Kết thúc']} style={{ width: '100%' }} />
        </Form.Item>
      </Form>
    </Modal>
  );
}
