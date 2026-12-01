import { ArrowRightOutlined, EditOutlined } from '@ant-design/icons';
import { Space, Table, Tag } from 'antd';
import { useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { RoutePaths } from '@missngoc/core';
import type { useExams } from '../../api/queries';
import type { ExamRow } from '../../api/types';
import { AddButton, RowAction } from '../../components/buttons';
import { LOAD_FAILED_TEXT } from '../../components/LoadError';
import { MobileCards } from '../../components/MobileCards';
import { useIsMobile } from '../../hooks/useIsMobile';
import { formatDate } from '../../utils/format';
import { clickableRow } from '../../utils/rowProps';
import { ExamFormModal } from '../exams/ExamFormModal';

/** Tab Kiểm tra của lớp: danh sách bài, tạo và sửa bài */
export function ClassExamsTab({ classId, exams, canExam }: { classId: string; exams: ReturnType<typeof useExams>; canExam: boolean }) {
  const navigate = useNavigate();
  const isMobile = useIsMobile();
  const [examForm, setExamForm] = useState(false);
  const [editExam, setEditExam] = useState<ExamRow | null>(null);

  return (
    <>
      <AddButton isRender={canExam} text="Tạo bài kiểm tra" className="mb-16" onClick={() => setExamForm(true)} />
      {isMobile ? (
        <MobileCards<ExamRow>
          label="Danh sách bài kiểm tra của lớp"
          items={exams.data?.items ?? []}
          loading={exams.isLoading}
          rowKey={(e) => e.id}
          onOpen={(e) => navigate(RoutePaths.examDetail(e.id))}
          empty={exams.isLoadingError ? LOAD_FAILED_TEXT : 'Lớp chưa có bài kiểm tra'}
          render={(e) => ({
            title: e.title,
            meta: `${formatDate(e.examDate)}${e.category ? ` · ${e.category.name}` : ''} · tối đa ${e.maxScore}`,
            tags: (
              <>
                <Tag>
                  Đã chấm {e.counts.GRADED}/{e.counts.total}
                </Tag>
                {e.gradingMode === 'MANUAL' && <Tag color="purple">Nhập điểm tay</Tag>}
                {e.status === 'OPEN' ? <Tag color="cyan">Đang mở</Tag> : <Tag>Đã lưu trữ</Tag>}
              </>
            ),
          })}
        />
      ) : (
      <Table
        rowKey="id"
        loading={exams.isLoading}
        locale={{ emptyText: exams.isLoadingError ? LOAD_FAILED_TEXT : undefined }}
        dataSource={exams.data?.items}
        pagination={false}
        scroll={{ x: true }}
        onRow={(r) => clickableRow(() => navigate(RoutePaths.examDetail(r.id)))}
        columns={[
          {
            title: 'Tên bài kiểm tra',
            dataIndex: 'title',
            render: (v: string, e) => (
              <>
                <b>{v}</b>
                {e.gradingMode === 'MANUAL' && <Tag color="purple" className="ml-8">Nhập điểm tay</Tag>}
              </>
            ),
          },
          ...(isMobile ? [] : [{ title: 'Loại bài', key: 'category', width: 140, render: (_: unknown, e: ExamRow) => e.category?.name ?? '—' }]),
          { title: 'Ngày kiểm tra', dataIndex: 'examDate', width: 140, render: (v: string) => formatDate(v) },
          ...(isMobile ? [] : [{ title: 'Điểm tối đa', dataIndex: 'maxScore', width: 120 }]),
          { title: 'Đã chấm', key: 'graded', width: 110, render: (_: unknown, e: ExamRow) => `${e.counts.GRADED} / ${e.counts.total}` },
          {
            title: 'Trạng thái',
            dataIndex: 'status',
            width: 130,
            render: (v: ExamRow['status']) => (v === 'OPEN' ? <Tag color="cyan">Đang mở</Tag> : <Tag>Đã lưu trữ</Tag>),
          },
          {
            title: <span className="sr-only">Thao tác</span>,
            key: 'go',
            width: 100,
            render: (_: unknown, e: ExamRow) => (
              <Space size={0} onClick={(ev) => ev.stopPropagation()}>
                <RowAction isRender={canExam} icon={<EditOutlined />} label="Sửa bài kiểm tra" onClick={() => setEditExam(e)} />
                <RowAction icon={<ArrowRightOutlined className="cell-link" />} label="Mở bài kiểm tra" onClick={() => navigate(RoutePaths.examDetail(e.id))} />
              </Space>
            ),
          },
        ]}
      />
      )}

      <ExamFormModal open={examForm} value={null} defaultClassId={classId} onClose={() => setExamForm(false)} onSaved={(e) => navigate(RoutePaths.examDetail(e.id))} />
      <ExamFormModal open={!!editExam} value={editExam} onClose={() => setEditExam(null)} onSaved={() => void exams.refetch()} />
    </>
  );
}
