import { ArrowRightOutlined, CalendarOutlined, DeleteOutlined, PlusOutlined, SaveOutlined, SyncOutlined } from '@ant-design/icons';
import { useQueryClient } from '@tanstack/react-query';
import { Alert, App, Button, Card, Checkbox, DatePicker, Flex, Pagination, Segmented, Space, Table, Tag, TimePicker } from 'antd';
import dayjs, { type Dayjs } from 'dayjs';
import { useEffect, useMemo, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { formatSchedule, RoutePaths, WEEKDAY_LABEL } from '@missngoc/core';
import { del, errorMessage, patch, post } from '../../api/client';
import { qk, useSessions } from '../../api/queries';
import type { ClassRow, SessionRow } from '../../api/types';
import { RowAction } from '../../components/buttons';
import { LOAD_FAILED_TEXT } from '../../components/LoadError';
import { MobileCards } from '../../components/MobileCards';
import { useIsMobile } from '../../hooks/useIsMobile';
import { clickableRow } from '../../utils/rowProps';

const HH_MM = 'HH:mm';
const DAY_NAMES = ['Thứ 2', 'Thứ 3', 'Thứ 4', 'Thứ 5', 'Thứ 6', 'Thứ 7', 'Chủ nhật'];
const DAY_OPTIONS = DAY_NAMES.map((label, i) => ({ value: i + 1, label }));
const toTime = (hhmm: string | null) => (hhmm ? dayjs(`2000-01-01 ${hhmm}`) : null);

/** "2026-11-25T00:00:00.000Z" → "2026-11-25": ngày học là ngày, không phụ thuộc múi giờ máy xem */
const ymd = (iso: string) => iso.slice(0, 10);
const weekdayOf = (iso: string) => WEEKDAY_LABEL[dayjs(ymd(iso)).day() || 7];
const dmy = (iso: string) => ymd(iso).split('-').reverse().join('/');

/**
 * Tab Lịch học: lịch cố định trong tuần (thứ + giờ), tạo các buổi học theo lịch, và danh sách buổi.
 * Điểm danh từng buổi mở ở trang buổi học.
 */
export function ClassScheduleTab({ cls, canEditSchedule, canManageSessions }: { cls: ClassRow; canEditSchedule: boolean; canManageSessions: boolean }) {
  const navigate = useNavigate();
  const isMobile = useIsMobile();
  const [page, setPage] = useState(1);
  const { message } = App.useApp();
  const queryClient = useQueryClient();
  const sessions = useSessions(cls.id);
  const [days, setDays] = useState<number[]>(cls.scheduleDays);
  const [hours, setHours] = useState<[Dayjs, Dayjs] | null>(null);
  const [order, setOrder] = useState<'recent' | 'number'>('recent');
  const [extraDate, setExtraDate] = useState<Dayjs | null>(null);
  const [busy, setBusy] = useState<string | null>(null);

  // Lịch đã lưu của lớp là giá trị ban đầu của biểu mẫu; đổi lớp hoặc lưu xong thì lấy lại
  useEffect(() => {
    setDays(cls.scheduleDays);
    const s = toTime(cls.scheduleStart);
    const e = toTime(cls.scheduleEnd);
    setHours(s && e ? [s, e] : null);
  }, [cls.id, cls.scheduleDays, cls.scheduleStart, cls.scheduleEnd]);

  const refresh = () => {
    void queryClient.invalidateQueries({ queryKey: qk.sessions(cls.id) });
    void queryClient.invalidateQueries({ queryKey: ['classes', cls.id, 'gradebook'] });
    void queryClient.invalidateQueries({ queryKey: qk.class(cls.id) });
  };

  const run = async (key: string, fn: () => Promise<void>) => {
    setBusy(key);
    try {
      await fn();
    } catch (err) {
      message.error(errorMessage(err));
    } finally {
      setBusy(null);
    }
  };

  const saveSchedule = () =>
    run('save', async () => {
      await patch(`/classes/${cls.id}`, {
        scheduleDays: days,
        scheduleStart: hours ? hours[0].format(HH_MM) : null,
        scheduleEnd: hours ? hours[1].format(HH_MM) : null,
      });
      message.success('Đã lưu lịch học');
      refresh();
    });

  const generate = (mode: 'create' | 'sync') =>
    run(mode, async () => {
      const r = await post<{ created: number; removed: number }>(`/classes/${cls.id}/sessions/generate`, { mode });
      message.success(r.created || r.removed ? `Đã tạo ${r.created} buổi${r.removed ? `, xoá ${r.removed} buổi ngoài lịch` : ''}` : 'Không có buổi nào cần tạo thêm');
      refresh();
    });

  const addExtra = () =>
    run('extra', async () => {
      if (!extraDate) return;
      await post(`/classes/${cls.id}/sessions`, { date: extraDate.format('YYYY-MM-DD') });
      message.success('Đã thêm buổi học');
      setExtraDate(null);
      refresh();
    });

  const removeSession = (s: SessionRow) =>
    run(`del-${s.id}`, async () => {
      await del(`/class-sessions/${s.id}`);
      message.success(`Đã xoá buổi ${s.number}`);
      refresh();
    });

  const today = dayjs().format('YYYY-MM-DD');
  const rows = useMemo(() => {
    const list = [...(sessions.data ?? [])];
    // "Gần nhất trước": sắp theo số ngày cách hôm nay (buổi vừa học và buổi sắp tới xen kẽ), không dồn hết buổi tương lai lên đầu
    if (order === 'recent') {
      const day = (iso: string) => Date.parse(`${ymd(iso)}T00:00:00Z`);
      const now = Date.parse(`${today}T00:00:00Z`);
      return list.sort((a, b) => Math.abs(day(a.date) - now) - Math.abs(day(b.date) - now) || a.date.localeCompare(b.date));
    }
    return list.sort((a, b) => a.number - b.number);
  }, [sessions.data, order, today]);
  const nextId = (sessions.data ?? []).filter((s) => ymd(s.date) >= today).sort((a, b) => a.date.localeCompare(b.date))[0]?.id;

  const saved = formatSchedule(cls.scheduleDays, cls.scheduleStart, cls.scheduleEnd);
  const dirty =
    days.slice().sort().join() !== cls.scheduleDays.slice().sort().join() ||
    (hours?.[0].format(HH_MM) ?? null) !== cls.scheduleStart ||
    (hours?.[1].format(HH_MM) ?? null) !== cls.scheduleEnd;

  return (
    <div>
      <Card styles={{ body: { padding: 20 } }} className="mb-16">
        <Flex gap={8} wrap align="baseline" className="mb-12">
          <b>Lịch cố định trong tuần</b>
          <span className="muted">{saved ? `Hiện tại: ${saved}` : 'Chưa có: chọn các thứ học và giờ học rồi bấm "Lưu lịch"'}</span>
        </Flex>
        {dirty && canEditSchedule && <Alert type="info" showIcon title='Lịch đang sửa chưa lưu. Bấm "Lưu lịch" để các lần tạo buổi sau dùng lịch mới.' className="mb-12" />}
        <Checkbox.Group value={days} onChange={(v) => setDays(v as number[])} disabled={!canEditSchedule} className="schedule-days">
          {DAY_OPTIONS.map((o) => (
            <Checkbox key={o.value} value={o.value}>
              {o.label}
            </Checkbox>
          ))}
        </Checkbox.Group>
        <Flex gap={12} wrap align="center" justify="space-between" className="mt-16">
          <Space>
            <span>Giờ học (dùng chung cho các thứ)</span>
            <TimePicker.RangePicker
              format={HH_MM}
              minuteStep={5}
              needConfirm={false}
              disabled={!canEditSchedule}
              value={hours}
              onChange={(v) => setHours(v && v[0] && v[1] ? [v[0], v[1]] : null)}
              placeholder={['Bắt đầu', 'Kết thúc']}
            />
          </Space>
          {canEditSchedule && (
            <Button type="primary" icon={<SaveOutlined />} loading={busy === 'save'} disabled={!dirty} onClick={saveSchedule}>
              Lưu lịch
            </Button>
          )}
        </Flex>
      </Card>

      {canManageSessions && (
        <Flex gap={12} wrap align="center" justify="space-between" className="mb-16">
          <Space wrap>
            <Button type="primary" icon={<CalendarOutlined />} loading={busy === 'create'} disabled={!saved} onClick={() => generate('create')}>
              Tạo buổi theo lịch
            </Button>
            <Button icon={<SyncOutlined />} loading={busy === 'sync'} disabled={!saved} onClick={() => generate('sync')}>
              Cập nhật buổi tương lai theo lịch
            </Button>
          </Space>
          <Space>
            <DatePicker aria-label="Ngày của buổi học thêm" value={extraDate} onChange={setExtraDate} format="DD/MM/YYYY" placeholder="Thêm buổi học" style={{ width: 170 }} />
            <Button icon={<PlusOutlined />} disabled={!extraDate} loading={busy === 'extra'} onClick={addExtra}>
              Tạo
            </Button>
          </Space>
        </Flex>
      )}

      <Flex justify="flex-end" className="mb-12">
        <Segmented
          value={order}
          onChange={(v) => {
            setOrder(v as 'recent' | 'number');
            setPage(1);
          }}
          options={[
            { label: 'Gần nhất trước', value: 'recent' },
            { label: 'Theo số buổi', value: 'number' },
          ]}
        />
      </Flex>
      {isMobile ? (
        <MobileCards<SessionRow>
          label="Danh sách buổi học"
          items={rows.slice((page - 1) * 15, page * 15)}
          loading={sessions.isLoading}
          rowKey={(s) => s.id}
          onOpen={(s) => navigate(RoutePaths.classSession(cls.id, s.id))}
          empty={sessions.isLoadingError ? LOAD_FAILED_TEXT : 'Chưa có buổi học. Chọn lịch rồi bấm Tạo buổi theo lịch.'}
          render={(s) => ({
            title: (
              <>
                {weekdayOf(s.date)} {dmy(s.date)}
                {s.id === nextId && (
                  <Tag color="blue" className="ml-8">
                    {ymd(s.date) === today ? 'Hôm nay' : 'Buổi tới'}
                  </Tag>
                )}
              </>
            ),
            meta: `Buổi ${s.number}${s.note ? ` · ${s.note}` : ''}`,
            tags: (
              <>
                {ymd(s.date) > today ? <Tag>Dự kiến</Tag> : <Tag color="green">Đã học</Tag>}
                <Tag>{s.attendanceCount > 0 ? `Điểm danh ${s.attendanceCount}/${cls.studentCount}` : 'Chưa điểm danh'}</Tag>
                {s.exams.map((e) => (
                  <Tag key={e.id} color="blue">
                    KT: {e.title}
                  </Tag>
                ))}
              </>
            ),
          })}
          footer={<Pagination simple align="center" className="mt-12" current={page} pageSize={15} total={rows.length} onChange={setPage} hideOnSinglePage />}
        />
      ) : (
      <Table<SessionRow>
        rowKey="id"
        loading={sessions.isLoading}
        locale={{ emptyText: sessions.isLoadingError ? LOAD_FAILED_TEXT : undefined }}
        dataSource={rows}
        pagination={{ pageSize: 15, hideOnSinglePage: true }}
        scroll={{ x: true }}
        onRow={(r) => clickableRow(() => navigate(RoutePaths.classSession(cls.id, r.id)))}
        columns={[
          { title: '#', dataIndex: 'number', width: 70 },
          {
            title: 'Ngày học',
            key: 'date',
            render: (_: unknown, s: SessionRow) => (
              <>
                <span className="muted">{weekdayOf(s.date)}</span> <b>{dmy(s.date)}</b>
                {s.id === nextId && (
                  <Tag color="blue" className="ml-8">
                    {ymd(s.date) === today ? 'Hôm nay' : 'Buổi tới'}
                  </Tag>
                )}
              </>
            ),
          },
          {
            title: 'Trạng thái',
            key: 'state',
            width: 140,
            render: (_: unknown, s: SessionRow) => (ymd(s.date) > today ? <Tag>Dự kiến</Tag> : <Tag color="green">Đã học</Tag>),
          },
          {
            title: 'Điểm danh',
            key: 'att',
            width: 140,
            render: (_: unknown, s: SessionRow) => (s.attendanceCount > 0 ? `${s.attendanceCount}/${cls.studentCount}` : <span className="muted">Chưa ghi nhận</span>),
          },
          {
            title: 'Bài kiểm tra',
            key: 'exams',
            render: (_: unknown, s: SessionRow) =>
              s.exams.length ? (
                s.exams.map((e) => (
                  <Tag key={e.id} color="blue">
                    {e.title}
                  </Tag>
                ))
              ) : (
                <span className="muted">—</span>
              ),
          },
          { title: 'Ghi chú', dataIndex: 'note', render: (v: string | null) => v ?? <span className="muted">—</span> },
          {
            title: <span className="sr-only">Thao tác</span>,
            key: 'actions',
            width: 130,
            render: (_: unknown, s: SessionRow) => (
              <Space size={0} onClick={(ev) => ev.stopPropagation()}>
                <RowAction icon={<CalendarOutlined />} label="Điểm danh buổi này" onClick={() => navigate(RoutePaths.classSession(cls.id, s.id))} />
                <RowAction
                  isRender={canManageSessions}
                  danger
                  icon={<DeleteOutlined />}
                  label="Xoá buổi"
                  confirm={{ title: `Xoá buổi ${s.number}?`, description: 'Điểm danh và bài tập của buổi này cũng bị xoá.', okText: 'Xoá' }}
                  onClick={() => removeSession(s)}
                />
                <RowAction icon={<ArrowRightOutlined className="cell-link" />} label="Mở buổi học" onClick={() => navigate(RoutePaths.classSession(cls.id, s.id))} />
              </Space>
            ),
          },
        ]}
      />
      )}
    </div>
  );
}
