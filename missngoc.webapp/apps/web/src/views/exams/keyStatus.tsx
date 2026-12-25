import { Tag } from 'antd';
import type { ExamRow } from '../../api/types';

/** Nhãn tình trạng đáp án của bài kiểm tra */
export function keyStatus(e: ExamRow) {
  if (e.gradingMode === 'MANUAL') return <Tag color="purple">Nhập điểm tay</Tag>;
  if (e.answerKeys.length === 0) return <Tag color="red">Chưa có đáp án</Tag>;
  if (e.answerKeys.some((k) => !k.complete)) return <Tag color="orange">Đáp án thiếu câu</Tag>;
  return <Tag color="green">{e.answerKeys.length > 1 ? `${e.answerKeys.length} mã đề` : 'Có đáp án'}</Tag>;
}
