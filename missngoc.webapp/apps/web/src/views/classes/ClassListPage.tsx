import { ArrowRightOutlined, CalendarOutlined, DeleteOutlined, UndoOutlined } from '@ant-design/icons';
import { App, Button, Card, Flex, Input, Pagination, Select, Space, Table, Tag } from 'antd';
import { useEffect, useState } from 'react';
import { useNavigate, useSearchParams } from 'react-router-dom';
import { formatSchedule, PMS, RoutePaths } from '@missngoc/core';
import { errorMessage, patch } from '../../api/client';
import { useClasses, useUserOptions } from '../../api/queries';
import type { ClassRow } from '../../api/types';
import { AddButton, RowAction } from '../../components/buttons';
import { MobileCards } from '../../components/MobileCards';
import { LOAD_FAILED_TEXT, QueryError } from '../../components/LoadError';
import { PageHeader } from '../../components/PageHeader';
import { useIsMobile } from '../../hooks/useIsMobile';
import { useCan } from '../../store';
import { ClassFormModal } from './ClassFormModal';
import { clickableRow } from '../../utils/rowProps';

type StatusFilter = 'ACTIVE' | 'ARCHIVED' | undefined;

export function ClassListPage() {
  const navigate = useNavigate();
  const { message } = App.useApp();
  const isMobile = useIsMobile();
  const canEdit = useCan(PMS.CLS_AD);
  const canPickTeacher = useCan(PMS.CLS_AD, PMS.USER_AD);
  const [page, setPage] = useState(1);
  const [params] = useSearchParams();
  const urlKeyword = params.get('keyword') ?? '';
  const [text, setText] = useState(urlKeyword);
  const [keyword, setKeyword] = useState(urlKeyword);
  const [teacherId, setTeacherId] = useState<string | undefined>();
  const [status, setStatus] = useState<StatusFilter>();
  const [todayOnly, setTodayOnly] = useState(false);
  const [formOpen, setFormOpen] = useState(false);
  const teachers = useUserOptions(canPickTeacher);
  const classes = useClasses({ page, pageSize: 20, keyword: keyword || undefined, status: status ?? 'ALL', teacherId, todayOnly: todayOnly || undefined });

  // Ô tìm kiếm trên đầu trang đưa từ khoá vào địa chỉ: ?keyword=...
  useEffect(() => setText(urlKeyword), [urlKeyword]);

  // Gõ xong 300 ms mới tìm, không gọi API mỗi phím
  useEffect(() => {
    const t = window.setTimeout(() => {
      setKeyword(text.trim());
      setPage(1);
    }, 300);
    return () => window.clearTimeout(t);
  }, [text]);

  const setArchived = async (c: ClassRow, archived: boolean) => {
    try {
      await patch(`/classes/${c.id}`, { status: archived ? 'ARCHIVED' : 'ACTIVE' });
      message.success(archived ? `Đã lưu trữ lớp ${c.name}` : `Đã mở lại lớp ${c.name}`);
      void classes.refetch();
    } catch (err) {
      message.error(errorMessage(err));
    }
  };

  return (
    <div>
      <PageHeader title="Quản lý lớp học" actions={<AddButton isRender={canEdit} text="Thêm lớp học" onClick={() => setFormOpen(true)} />} />
      <QueryError query={classes} what="danh sách lớp" />
      <Flex gap={12} wrap className="toolbar">
        <Input
          allowClear
          size="large"
          aria-label="Tìm theo mã lớp, tên lớp, giáo viên..."
          placeholder="Tìm theo mã lớp, tên lớp, giáo viên..."
          style={{ flex: '1 1 320px', maxWidth: 640 }}
          value={text}
          onChange={(e) => setText(e.target.value)}
        />
        {canPickTeacher && (
          <Select
            allowClear
            size="large"
            placeholder="Tất cả giáo viên"
            style={{ minWidth: 210 }}
            value={teacherId}
            onChange={(v) => {
              setTeacherId(v);
              setPage(1);
            }}
            showSearch={{ optionFilterProp: 'label' }}
            options={(teachers.data ?? []).map((u) => ({ value: u.id, label: u.label }))}
          />
        )}
        <Select
          allowClear
          size="large"
          placeholder="Tất cả trạng thái"
          style={{ minWidth: 190 }}
          value={status}
          onChange={(v: StatusFilter) => {
            setStatus(v);
            setPage(1);
          }}
          options={[
            { label: 'Đang hoạt động', value: 'ACTIVE' },
            { label: 'Đã kết thúc', value: 'ARCHIVED' },
          ]}
        />
        <Button
          size="large"
          icon={<CalendarOutlined />}
          type={todayOnly ? 'primary' : 'default'}
          className={todayOnly ? undefined : 'btn-outline-primary'}
          onClick={() => {
            setTodayOnly((v) => !v);
            setPage(1);
          }}
        >
          Có lịch học hôm nay
        </Button>
      </Flex>
      {isMobile ? (
        <MobileCards<ClassRow>
          label="Danh sách lớp học"
          items={classes.data?.items ?? []}
          loading={classes.isLoading}
          rowKey={(c) => c.id}
          onOpen={(c) => navigate(RoutePaths.classDetail(c.id))}
          empty={classes.isLoadingError ? LOAD_FAILED_TEXT : 'Không có lớp nào phù hợp bộ lọc'}
          render={(c) => ({
            title: c.name,
            meta: (
              <>
                {[c.code, c.teacher?.fullName].filter(Boolean).join(' · ') || 'Chưa có giáo viên'}
                {formatSchedule(c.scheduleDays, c.scheduleStart, c.scheduleEnd) && <br />}
                {formatSchedule(c.scheduleDays, c.scheduleStart, c.scheduleEnd)}
              </>
            ),
            tags: (
              <>
                {c.status === 'ACTIVE' ? <Tag color="green">Đang hoạt động</Tag> : <Tag color="blue">Đã kết thúc</Tag>}
                <Tag>{c.studentCount} học sinh</Tag>
              </>
            ),
          })}
          footer={<Pagination simple align="center" className="mt-12" current={page} pageSize={20} total={classes.data?.total ?? 0} onChange={setPage} hideOnSinglePage />}
        />
      ) : (
      <Card styles={{ body: { padding: 8 } }}>
        <Table<ClassRow>
          rowKey="id"
          loading={classes.isLoading}
          locale={{ emptyText: classes.isLoadingError ? LOAD_FAILED_TEXT : undefined }}
          dataSource={classes.data?.items}
          onRow={(r) => clickableRow(() => navigate(RoutePaths.classDetail(r.id)))}
          pagination={{ current: page, pageSize: 20, total: classes.data?.total, onChange: setPage, hideOnSinglePage: true }}
          scroll={{ x: true }}
          columns={[
            ...(isMobile ? [] : [{ title: 'Mã lớp', dataIndex: 'code', width: 130, render: (v: string | null) => v ?? <span className="muted">—</span> }]),
            { title: 'Tên lớp', dataIndex: 'name' },
            ...(isMobile
              ? []
              : [
                  {
                    title: 'Giáo viên',
                    key: 'teacher',
                    render: (_: unknown, c: ClassRow) => (c.teacher ? <span className="cell-link">{c.teacher.fullName}</span> : <span className="muted">—</span>),
                  },
                  {
                    title: 'Lịch học',
                    key: 'schedule',
                    render: (_: unknown, c: ClassRow) => formatSchedule(c.scheduleDays, c.scheduleStart, c.scheduleEnd) || <span className="muted">—</span>,
                  },
                ]),
            { title: 'Sĩ số', dataIndex: 'studentCount', width: 90 },
            {
              title: 'Trạng thái',
              dataIndex: 'status',
              width: 160,
              render: (v: ClassRow['status']) => (v === 'ACTIVE' ? <Tag color="green">Đang hoạt động</Tag> : <Tag color="blue">Đã kết thúc</Tag>),
            },
            {
              title: '',
              key: 'actions',
              width: 100,
              render: (_: unknown, c: ClassRow) => (
                <Space size={0} onClick={(ev) => ev.stopPropagation()}>
                  <RowAction icon={<ArrowRightOutlined className="cell-link" />} label="Mở lớp" onClick={() => navigate(RoutePaths.classDetail(c.id))} />
                  {c.status === 'ACTIVE' ? (
                    <RowAction
                      isRender={canEdit}
                      danger
                      icon={<DeleteOutlined />}
                      label="Lưu trữ lớp"
                      confirm={{ title: `Lưu trữ lớp ${c.name}?`, description: 'Lớp chuyển sang "Đã kết thúc", điểm và học sinh vẫn được giữ.', okText: 'Lưu trữ' }}
                      onClick={() => setArchived(c, true)}
                    />
                  ) : (
                    <RowAction isRender={canEdit} icon={<UndoOutlined />} label="Mở lại lớp" onClick={() => setArchived(c, false)} />
                  )}
                </Space>
              ),
            },
          ]}
        />
      </Card>
      )}
      <ClassFormModal open={formOpen} value={null} onClose={() => setFormOpen(false)} onSaved={(c) => { void classes.refetch(); navigate(RoutePaths.classDetail(c.id)); }} />
    </div>
  );
}
