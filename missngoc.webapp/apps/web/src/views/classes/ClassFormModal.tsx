import { App, Form, Input, Modal } from 'antd';
import { useEffect } from 'react';
import { errorMessage, patch, post } from '../../api/client';
import type { ClassRow } from '../../api/types';

// Trình độ, giáo viên, thời gian khoá học: backend vẫn nhận, giao diện tạm ẩn cho gọn
interface Values {
  name: string;
}

export function ClassFormModal({ open, value, onClose, onSaved }: { open: boolean; value: ClassRow | null; onClose: () => void; onSaved: (c: ClassRow) => void }) {
  const { message } = App.useApp();
  const [form] = Form.useForm<Values>();

  useEffect(() => {
    if (!open) return;
    form.setFieldsValue({ name: value?.name });
    if (!value) form.resetFields();
  }, [open, value, form]);

  const submit = async () => {
    const v = await form.validateFields();
    // Chỉ gửi tên: khi sửa lớp, các trường đang ẩn giữ nguyên giá trị cũ
    const body = { name: v.name };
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
    <Modal open={open} title={value ? 'Sửa lớp' : 'Tạo lớp'} onCancel={onClose} onOk={submit} okText="Lưu" cancelText="Huỷ" destroyOnHidden>
      <Form form={form} layout="vertical" requiredMark={false}>
        <Form.Item name="name" label="Tên lớp" rules={[{ required: true, message: 'Nhập tên lớp' }]}>
          <Input placeholder="Ví dụ: Starters 3A" maxLength={100} />
        </Form.Item>
      </Form>
    </Modal>
  );
}
