import { ArrowRightOutlined, SearchOutlined } from '@ant-design/icons';
import { Card, Flex, Input, Pagination, Select, Table, Tag } from 'antd';
import { useEffect, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { PMS, RoutePaths } from '@missngoc/core';
import { useClassOptions, useExams } from '../../api/queries';
import type { ExamRow } from '../../api/types';
import { AddButton, RowAction } from '../../components/buttons';
import { LOAD_FAILED_TEXT, QueryError } from '../../components/LoadError';
import { MobileCards } from '../../components/MobileCards';
import { PageHeader } from '../../components/PageHeader';
import { useIsMobile } from '../../hooks/useIsMobile';
import { useCan } from '../../store';
import { formatDate } from '../../utils/format';
import { ExamFormModal } from './ExamFormModal';
import { clickableRow } from '../../utils/rowProps';

export function keyStatus(e: ExamRow) {
  if (e.gradingMode === 'MANUAL') return <Tag color="purple">Nhập điểm tay</Tag>;
  if (e.answerKeys.length === 0) return <Tag color="red">Chưa có đáp án</Tag>;
  if (e.answerKeys.some((k) => !k.complete)) return <Tag color="orange">Đáp án thiếu câu</Tag>;
  return <Tag color="green">{e.answerKeys.length > 1 ? `${e.answerKeys.length} mã đề` : 'Có đáp án'}</Tag>;
}

export function ExamListPage() {
  const navigate = useNavigate();
  const isMobile = useIsMobile();
  const canCreate = useCan(PMS.EXAM_AD);
  const classes = useClassOptions();
  const [page, setPage] = useState(1);
  const [classId, setClassId] = useState<string | undefined>();
  const [text, setText] = useState('');
  const [keyword, setKeyword] = useState('');
  const [status, setStatus] = useState<'OPEN' | 'ARCHIVED'>('OPEN');
  const [formOpen, setFormOpen] = useState(false);
  const exams = useExams({ page, pageSize: 20, classId, keyword: keyword || undefined, status });

  // Gõ xong 300 ms mới tìm, không gọi API mỗi phím
  useEffect(() => {
    const t = window.setTimeout(() => {
      setKeyword(text.trim());
      setPage(1);
    }, 300);
    return () => window.clearTimeout(t);
  }, [text]);

  return (
    <div>
      <PageHeader title="Bài kiểm tra" actions={<AddButton isRender={canCreate} text="Tạo bài kiểm tra" onClick={() => setFormOpen(true)} />} />
      <QueryError query={exams} what="danh sách bài kiểm tra" />
      <Flex gap={12} wrap className="toolbar">
        <Input
          allowClear
          size="large"
          prefix={<SearchOutlined />}
          aria-label="Tìm theo tên bài kiểm tra..."
          placeholder="Tìm theo tên bài kiểm tra..."
          style={{ flex: '1 1 320px', maxWidth: 560 }}
          value={text}
          onChange={(e) => setText(e.target.value)}
        />
        <Select
          allowClear
          size="large"
          placeholder="Tất cả lớp"
          style={{ minWidth: 220 }}
          value={classId}
          onChange={(v) => {
            setClassId(v);
            setPage(1);
          }}
          showSearch={{ optionFilterProp: 'label' }}
          options={(classes.data ?? []).map((c) => ({ value: c.id, label: c.label }))}
        />
        <Select
          size="large"
          value={status}
          style={{ minWidth: 170 }}
          onChange={(v) => {
            setStatus(v);
            setPage(1);
          }}
          options={[
            { label: 'Đang mở', value: 'OPEN' },
            { label: 'Đã lưu trữ', value: 'ARCHIVED' },
          ]}
        />
      </Flex>
      {isMobile ? (
        <MobileCards<ExamRow>
          label="Danh sách bài kiểm tra"
          items={exams.data?.items ?? []}
          loading={exams.isLoading}
          rowKey={(e) => e.id}
          onOpen={(e) => navigate(RoutePaths.examDetail(e.id))}
          empty={exams.isLoadingError ? LOAD_FAILED_TEXT : 'Không có bài kiểm tra nào phù hợp bộ lọc'}
          render={(e) => ({
            title: e.title,
            meta: `${e.class.name} · ${formatDate(e.examDate)} · ${e.questionCount} câu`,
            tags: (
              <>
                <Tag>
                  Đã chấm {e.counts.GRADED}/{e.counts.total - e.counts.ABSENT}
                </Tag>
                {e.counts.NEEDS_REVIEW > 0 && <Tag color="gold">{e.counts.NEEDS_REVIEW} cần duyệt</Tag>}
                {keyStatus(e)}
              </>
            ),
          })}
          footer={<Pagination simple align="center" className="mt-12" current={page} pageSize={20} total={exams.data?.total ?? 0} onChange={setPage} hideOnSinglePage />}
        />
      ) : (
      <Card styles={{ body: { padding: 8 } }}>
        <Table<ExamRow>
          rowKey="id"
          loading={exams.isLoading}
          locale={{ emptyText: exams.isLoadingError ? LOAD_FAILED_TEXT : undefined }}
          dataSource={exams.data?.items}
          onRow={(r) => clickableRow(() => navigate(RoutePaths.examDetail(r.id)))}
          pagination={{ current: page, pageSize: 20, total: exams.data?.total, onChange: setPage, hideOnSinglePage: true }}
          scroll={{ x: true }}
          columns={[
            {
              title: 'Tên bài kiểm tra',
              dataIndex: 'title',
              render: (v: string, e) => (
                <>
                  <b>{v}</b>
                  <div className="cell-sub">
                    {e.class.name} · {e.questionCount} câu
                  </div>
                </>
              ),
            },
            { title: 'Ngày kiểm tra', dataIndex: 'examDate', width: 140, render: (v: string) => formatDate(v) },
            ...(isMobile
              ? []
              : [
                  { title: 'Điểm tối đa', dataIndex: 'maxScore', width: 120 },
                  { title: 'Đáp án', key: 'keys', width: 160, render: (_: unknown, e: ExamRow) => keyStatus(e) },
                ]),
            {
              title: 'Đã chấm',
              key: 'progress',
              width: isMobile ? 110 : 190,
              render: (_: unknown, e: ExamRow) => {
                const total = e.counts.total - e.counts.ABSENT;
                return (
                  <div>
                    {e.counts.GRADED} / {total}
                    {e.counts.NEEDS_REVIEW > 0 && (
                      <Tag color="gold" className="ml-8">
                        {e.counts.NEEDS_REVIEW} cần duyệt
                      </Tag>
                    )}
                  </div>
                );
              },
            },
            {
              title: '',
              key: 'go',
              width: 60,
              render: (_: unknown, e: ExamRow) => (
                <RowAction icon={<ArrowRightOutlined className="cell-link" />} label="Mở bài kiểm tra" onClick={() => navigate(RoutePaths.examDetail(e.id))} />
              ),
            },
          ]}
        />
      </Card>
      )}
      <ExamFormModal open={formOpen} value={null} defaultClassId={classId} onClose={() => setFormOpen(false)} onSaved={(e) => navigate(RoutePaths.examDetail(e.id))} />
    </div>
  );
}
