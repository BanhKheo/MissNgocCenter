import { PictureOutlined, PlusOutlined, SearchOutlined } from '@ant-design/icons';
import { Badge, Button, Card, Flex, Input, Pagination, Select, Table, Tabs, Tag } from 'antd';
import { useEffect, useState } from 'react';
import { useFeedback } from '../../api/queries';
import { FEEDBACK_STATUS_LABEL, FEEDBACK_TYPE_LABEL, type FeedbackRow, type FeedbackStatus, type FeedbackType } from '../../api/types';
import { LOAD_FAILED_TEXT, QueryError } from '../../components/LoadError';
import { MobileCards } from '../../components/MobileCards';
import { PageHeader } from '../../components/PageHeader';
import { useIsMobile } from '../../hooks/useIsMobile';
import { formatDateTime } from '../../utils/format';
import { FeedbackDrawer } from './FeedbackDrawer';
import { FeedbackFormModal } from './FeedbackFormModal';
import { STATUS_COLOR } from './statusColor';
import { clickableRow } from '../../utils/rowProps';

/** Góp ý & báo lỗi: nhân sự gửi lỗi hoặc đề xuất cho quản trị hệ thống, xem phản hồi */
export function FeedbackPage() {
  const isMobile = useIsMobile();
  const [scope, setScope] = useState<'mine' | 'all'>('mine');
  const [keywordInput, setKeywordInput] = useState('');
  const [keyword, setKeyword] = useState('');
  const [status, setStatus] = useState<FeedbackStatus | undefined>();
  const [type, setType] = useState<FeedbackType | undefined>();
  const [page, setPage] = useState(1);
  const [creating, setCreating] = useState(false);
  const [openId, setOpenId] = useState<string | null>(null);

  const list = useFeedback({ page, pageSize: 20, scope, keyword: keyword || undefined, status, type });
  const unread = list.data?.unreadCount ?? 0;

  // Đổi bộ lọc thì về trang 1
  useEffect(() => setPage(1), [scope, keyword, status, type]);

  return (
    <div>
      <PageHeader
        title="Góp ý & báo lỗi"
        subtitle="Báo lỗi hoặc đề xuất chỗ cần sửa cho quản trị hệ thống, kèm ảnh minh hoạ. Khi có phản hồi bạn sẽ nhận thông báo."
        actions={
          <Button type="primary" icon={<PlusOutlined />} onClick={() => setCreating(true)}>
            Thêm mới
          </Button>
        }
      />
      <QueryError query={list} what="danh sách góp ý" />
      <Card styles={{ body: { padding: '0 24px 16px' } }}>
        <Tabs
          activeKey={scope}
          onChange={(k) => setScope(k as 'mine' | 'all')}
          items={[
            {
              key: 'mine',
              label: (
                <Badge dot={unread > 0} offset={[6, 0]}>
                  Góp ý của tôi
                </Badge>
              ),
            },
            { key: 'all', label: 'Cả trung tâm' },
          ]}
        />
        <Flex gap={12} wrap className="toolbar">
          <Input
            allowClear
            style={{ flex: '1 1 320px', minWidth: 220 }}
            aria-label="Tìm tiêu đề, nội dung, người gửi..."
            placeholder="Tìm tiêu đề, nội dung, người gửi..."
            value={keywordInput}
            onChange={(e) => setKeywordInput(e.target.value)}
            onPressEnter={() => setKeyword(keywordInput.trim())}
          />
          <Select<FeedbackStatus>
            allowClear
            aria-label="Lọc theo trạng thái"
            placeholder="Mọi trạng thái"
            style={{ width: 190 }}
            value={status}
            onChange={setStatus}
            options={(Object.keys(FEEDBACK_STATUS_LABEL) as FeedbackStatus[]).map((s) => ({ value: s, label: FEEDBACK_STATUS_LABEL[s] }))}
          />
          <Select<FeedbackType>
            allowClear
            aria-label="Lọc theo loại"
            placeholder="Mọi loại"
            style={{ width: 170 }}
            value={type}
            onChange={setType}
            options={(Object.keys(FEEDBACK_TYPE_LABEL) as FeedbackType[]).map((t) => ({ value: t, label: FEEDBACK_TYPE_LABEL[t] }))}
          />
          <Button type="text" className="btn-soft" icon={<SearchOutlined />} onClick={() => setKeyword(keywordInput.trim())}>
            Tìm kiếm
          </Button>
        </Flex>
        {isMobile ? (
          <MobileCards<FeedbackRow>
            label="Danh sách góp ý"
            items={list.data?.items ?? []}
            loading={list.isLoading}
            rowKey={(r) => r.id}
            onOpen={(r) => setOpenId(r.id)}
            empty={list.isLoadingError ? LOAD_FAILED_TEXT : scope === 'mine' ? 'Bạn chưa gửi góp ý nào' : 'Chưa có góp ý nào'}
            render={(r) => ({
              title: (
                <>
                  {r.unread && <span className="fb-dot" role="img" aria-label="Có phản hồi mới" style={{ display: 'inline-block', marginRight: 8 }} />}
                  {r.title}
                </>
              ),
              meta: `${scope === 'all' ? `${r.author.fullName} · ` : ''}${formatDateTime(r.createdAt)}`,
              tags: (
                <>
                  <Tag>{FEEDBACK_TYPE_LABEL[r.type]}</Tag>
                  <Tag color={STATUS_COLOR[r.status]}>{FEEDBACK_STATUS_LABEL[r.status]}</Tag>
                </>
              ),
            })}
            footer={<Pagination simple align="center" className="mt-12" current={page} pageSize={20} total={list.data?.total ?? 0} onChange={setPage} hideOnSinglePage />}
          />
        ) : (
        <Table<FeedbackRow>
          rowKey="id"
          loading={list.isLoading}
          dataSource={list.data?.items ?? []}
          scroll={{ x: true }}
          locale={{ emptyText: list.isLoadingError ? LOAD_FAILED_TEXT : scope === 'mine' ? 'Bạn chưa gửi góp ý nào. Bấm "Thêm mới" để gửi.' : 'Chưa có góp ý nào' }}
          pagination={{ current: page, pageSize: 20, total: list.data?.total ?? 0, onChange: setPage, hideOnSinglePage: true, showSizeChanger: false }}
          onRow={(r) => clickableRow(() => setOpenId(r.id))}
          columns={[
            {
              title: 'Tiêu đề',
              key: 'title',
              render: (_: unknown, r) => (
                <div className="fb-title-cell">
                  <div className="fb-title">
                    {r.unread && <span className="fb-dot" role="img" aria-label="Có phản hồi mới" />}
                    <span className="fb-title-text">{r.title}</span>
                    {r.imageCount > 0 && <PictureOutlined className="muted" aria-label="Có ảnh" />}
                  </div>
                  <div className="fb-preview">
                    {scope === 'all' && <b>{r.author.fullName}: </b>}
                    {r.content}
                  </div>
                </div>
              ),
            },
            { title: 'Loại', dataIndex: 'type', width: 120, render: (v: FeedbackType) => FEEDBACK_TYPE_LABEL[v] },
            {
              title: 'Trạng thái',
              dataIndex: 'status',
              width: 130,
              render: (v: FeedbackStatus) => <Tag color={STATUS_COLOR[v]}>{FEEDBACK_STATUS_LABEL[v]}</Tag>,
            },
            { title: 'Ngày gửi', dataIndex: 'createdAt', width: 150, render: (v: string) => formatDateTime(v) },
            {
              title: 'Phản hồi gần nhất',
              dataIndex: 'lastReplyAt',
              width: 170,
              render: (v: string | null) => (v ? formatDateTime(v) : <span className="muted">—</span>),
            },
          ]}
        />
        )}
      </Card>

      <FeedbackFormModal open={creating} onClose={() => setCreating(false)} onCreated={(id) => { setScope('mine'); setOpenId(id); }} />
      <FeedbackDrawer id={openId} onClose={() => setOpenId(null)} />
    </div>
  );
}
