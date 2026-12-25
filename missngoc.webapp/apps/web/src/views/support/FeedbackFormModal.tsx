import { PlusOutlined } from '@ant-design/icons';
import { useQueryClient } from '@tanstack/react-query';
import { App, Form, Input, Modal, Radio, Upload, type UploadFile } from 'antd';
import { useState } from 'react';
import { errorMessage, post, upload } from '../../api/client';
import { FEEDBACK_TYPE_LABEL, type FeedbackType } from '../../api/types';

const MAX_IMAGES = 5;

interface Values {
  type: FeedbackType;
  title: string;
  content: string;
}

/** Gửi góp ý mới: loại, tiêu đề, nội dung và tối đa 5 ảnh minh hoạ */
export function FeedbackFormModal({ open, onClose, onCreated }: { open: boolean; onClose: () => void; onCreated: (id: string) => void }) {
  const { message } = App.useApp();
  const queryClient = useQueryClient();
  const [form] = Form.useForm<Values>();
  const [files, setFiles] = useState<UploadFile[]>([]);
  const [saving, setSaving] = useState(false);

  const close = () => {
    form.resetFields();
    setFiles([]);
    onClose();
  };

  const submit = async () => {
    const values = await form.validateFields();
    setSaving(true);
    try {
      const { id } = await post<{ id: string }>('/feedback', values);
      // Ảnh gửi sau khi tạo góp ý; một ảnh lỗi không làm mất góp ý
      let failed = 0;
      for (const f of files) {
        try {
          await upload(`/feedback/${id}/images`, f.originFileObj as Blob, f.name);
        } catch {
          failed += 1;
        }
      }
      if (failed) message.warning(`Đã gửi góp ý, nhưng ${failed} ảnh không tải lên được`);
      else message.success('Đã gửi góp ý. Cảm ơn bạn!');
      void queryClient.invalidateQueries({ queryKey: ['feedback'] });
      close();
      onCreated(id);
    } catch (err) {
      message.error(errorMessage(err));
    } finally {
      setSaving(false);
    }
  };

  return (
    <Modal open={open} title="Gửi góp ý / báo lỗi" okText="Gửi" cancelText="Huỷ" confirmLoading={saving} onOk={submit} onCancel={close} destroyOnHidden width={620}>
      <Form form={form} layout="vertical" initialValues={{ type: 'BUG' }} requiredMark={false}>
        <Form.Item name="type" label="Loại">
          <Radio.Group
            optionType="button"
            options={(Object.keys(FEEDBACK_TYPE_LABEL) as FeedbackType[]).map((t) => ({ value: t, label: FEEDBACK_TYPE_LABEL[t] }))}
          />
        </Form.Item>
        <Form.Item name="title" label="Tiêu đề" rules={[{ required: true, message: 'Nhập tiêu đề' }, { min: 3, message: 'Tối thiểu 3 ký tự' }]}>
          <Input maxLength={200} placeholder="Ví dụ: Thêm nút Sửa cho bài kiểm tra" />
        </Form.Item>
        <Form.Item name="content" label="Nội dung" rules={[{ required: true, message: 'Mô tả chi tiết để quản trị dễ xử lý' }, { min: 5, message: 'Tối thiểu 5 ký tự' }]}>
          <Input.TextArea rows={6} maxLength={5000} showCount placeholder="Bạn đang làm gì, thấy gì, mong muốn thế nào?" />
        </Form.Item>
        <Form.Item label={`Ảnh minh hoạ (tối đa ${MAX_IMAGES})`}>
          <Upload
            listType="picture-card"
            accept="image/jpeg,image/png,image/webp"
            multiple
            fileList={files}
            beforeUpload={() => false}
            onChange={({ fileList }) => setFiles(fileList.slice(0, MAX_IMAGES))}
          >
            {files.length < MAX_IMAGES && (
              <div>
                <PlusOutlined />
                <div style={{ marginTop: 6 }}>Thêm ảnh</div>
              </div>
            )}
          </Upload>
        </Form.Item>
      </Form>
    </Modal>
  );
}
