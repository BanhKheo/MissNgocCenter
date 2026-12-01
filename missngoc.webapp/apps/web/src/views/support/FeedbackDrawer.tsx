import { SendOutlined } from '@ant-design/icons';
import { useQueryClient } from '@tanstack/react-query';
import { App, Button, Drawer, Flex, Input, Select, Skeleton, Space, Tag } from 'antd';
import { useEffect, useState } from 'react';
import { PMS } from '@missngoc/core';
import { errorMessage, patch, post } from '../../api/client';
import { useFeedbackItem } from '../../api/queries';
import { FEEDBACK_STATUS_LABEL, FEEDBACK_TYPE_LABEL, type FeedbackDetail, type FeedbackStatus } from '../../api/types';
import { AuthImage } from '../../components/AuthImage';
import { useCan } from '../../store';
import { formatDateTime } from '../../utils/format';
import { STATUS_COLOR } from './statusColor';

/** Chi tiết một góp ý: nội dung, ảnh, luồng phản hồi; quản trị đổi trạng thái */
export function FeedbackDrawer({ id, onClose }: { id: string | null; onClose: () => void }) {
  const { message } = App.useApp();
  const queryClient = useQueryClient();
  const canAdmin = useCan(PMS.SYS_AD);
  const item = useFeedbackItem(id);
  const [text, setText] = useState('');
  const [sending, setSending] = useState(false);
  const f = item.data;

  // Mở góp ý khác thì xoá câu đang soạn; người gửi mở xem là đã đọc nên làm mới chấm "phản hồi mới"
  useEffect(() => setText(''), [id]);
  useEffect(() => {
    if (f) void queryClient.invalidateQueries({ queryKey: ['feedback'], predicate: (q) => q.queryKey[1] !== 'item' });
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [f?.id]);

  const apply = (next: FeedbackDetail) => {
    queryClient.setQueryData(['feedback', 'item', next.id], next);
    void queryClient.invalidateQueries({ queryKey: ['feedback'], predicate: (q) => q.queryKey[1] !== 'item' });
  };

  const send = async () => {
    if (!f || !text.trim()) return;
    setSending(true);
    try {
      apply(await post<FeedbackDetail>(`/feedback/${f.id}/replies`, { content: text.trim() }));
      setText('');
    } catch (err) {
      message.error(errorMessage(err));
    } finally {
      setSending(false);
    }
  };

  const setStatus = async (status: FeedbackStatus) => {
    if (!f) return;
    try {
      apply(await patch<FeedbackDetail>(`/feedback/${f.id}/status`, { status }));
      message.success('Đã đổi trạng thái');
    } catch (err) {
      message.error(errorMessage(err));
    }
  };

  return (
    <Drawer open={!!id} onClose={onClose} size={560} title={f?.title ?? 'Góp ý'} destroyOnHidden>
      {!f ? (
        <Skeleton active />
      ) : (
        <div>
          <Flex gap={8} wrap align="center" className="mb-12">
            <Tag>{FEEDBACK_TYPE_LABEL[f.type]}</Tag>
            <Tag color={STATUS_COLOR[f.status]}>{FEEDBACK_STATUS_LABEL[f.status]}</Tag>
            <span className="muted">
              {f.author.fullName} · {formatDateTime(f.createdAt)}
            </span>
          </Flex>
          {canAdmin && (
            <Flex gap={8} align="center" className="mb-12">
              <span>Trạng thái:</span>
              <Select<FeedbackStatus>
                aria-label="Trạng thái góp ý"
                value={f.status}
                style={{ width: 170 }}
                onChange={setStatus}
                options={(Object.keys(FEEDBACK_STATUS_LABEL) as FeedbackStatus[]).map((s) => ({ value: s, label: FEEDBACK_STATUS_LABEL[s] }))}
              />
            </Flex>
          )}
          <div className="fb-body">{f.content}</div>
          {f.images.length > 0 && (
            <Space wrap size={8} style={{ margin: '12px 0' }}>
              {f.images.map((img) => (
                <AuthImage key={img.id} imageId={img.id} path={`/feedback-images/${img.id}/file`} height={110} />
              ))}
            </Space>
          )}

          <h2 className="panel-sub">Phản hồi ({f.replies.length})</h2>
          {f.replies.length === 0 && <p className="muted">Chưa có phản hồi. Quản trị hệ thống sẽ trả lời tại đây.</p>}
          <div className="fb-thread">
            {f.replies.map((r) => (
              <div key={r.id} className={`fb-reply${r.fromAuthor ? ' mine' : ''}`}>
                <div className="fb-reply-meta">
                  <b>{r.author.fullName}</b>
                  {!r.fromAuthor && <Tag color="blue">Quản trị</Tag>}
                  <span className="muted">{formatDateTime(r.createdAt)}</span>
                </div>
                <div className="fb-body">{r.content}</div>
              </div>
            ))}
          </div>

          {f.canReply && (
            <Flex gap={8} align="flex-end" className="mt-12">
              <Input.TextArea
                autoSize={{ minRows: 2, maxRows: 6 }}
                maxLength={5000}
                aria-label="Nội dung phản hồi"
                placeholder={canAdmin ? 'Viết phản hồi...' : 'Trả lời thêm...'}
                value={text}
                onChange={(e) => setText(e.target.value)}
              />
              <Button type="primary" icon={<SendOutlined />} loading={sending} disabled={!text.trim()} onClick={send}>
                Gửi
              </Button>
            </Flex>
          )}
        </div>
      )}
    </Drawer>
  );
}
