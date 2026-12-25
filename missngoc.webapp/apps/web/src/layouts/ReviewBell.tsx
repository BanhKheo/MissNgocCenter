import { BellOutlined } from '@ant-design/icons';
import { Badge, Button, Empty, Popover } from 'antd';
import { useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { RoutePaths } from '@missngoc/core';
import { useExams } from '../api/queries';
import { pressable } from '../utils/rowProps';

/** Chuông: các bài kiểm tra đang mở còn câu AI không chắc, chờ người duyệt */
export function ReviewBell() {
  const navigate = useNavigate();
  const [open, setOpen] = useState(false);
  const exams = useExams({ page: 1, pageSize: 100, status: 'OPEN' });
  const toReview = (exams.data?.items ?? []).filter((e) => e.counts.NEEDS_REVIEW > 0);
  const total = toReview.reduce((sum, e) => sum + e.counts.NEEDS_REVIEW, 0);

  const go = (id: string) => {
    setOpen(false);
    navigate(RoutePaths.examReview(id));
  };

  const content = toReview.length ? (
    <div className="bell-list">
      {toReview.map((e) => (
        <div key={e.id} className="bell-item" {...pressable(() => go(e.id))}>
          <div>
            <b>{e.title}</b>
            <div className="cell-sub">{e.class.name}</div>
          </div>
          <span className="bell-count">{e.counts.NEEDS_REVIEW} bài</span>
        </div>
      ))}
    </div>
  ) : (
    <Empty image={Empty.PRESENTED_IMAGE_SIMPLE} description="Không có bài nào cần duyệt" />
  );

  return (
    <Popover trigger="click" placement="bottomRight" title="Bài cần duyệt" content={content} open={open} onOpenChange={setOpen}>
      <Badge count={total} overflowCount={9} offset={[-4, 4]}>
        <Button className="hdr-btn" icon={<BellOutlined />} aria-label={total ? `Bài cần duyệt: ${total}` : 'Bài cần duyệt'} />
      </Badge>
    </Popover>
  );
}
