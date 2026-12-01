import { PMS } from '@missngoc/core';

/** Các nhóm quyền dùng chung cho menu, đường dẫn và trang: sửa ở đây là đổi ở mọi nơi */
export const VIEW_EXAMS: PMS[] = [PMS.EXAM_AD, PMS.GRD_USER, PMS.RPT_AD, PMS.RPT_USER, PMS.CLS_AD, PMS.ATT_USER];
export const VIEW_CLASSES: PMS[] = [PMS.CLS_AD, PMS.ATT_USER, PMS.EXAM_AD, PMS.GRD_USER, PMS.RPT_AD, PMS.RPT_USER];
export const VIEW_REPORT: PMS[] = [PMS.RPT_AD, PMS.RPT_USER];
/** Xem bài làm đã chấm của một học sinh */
export const VIEW_SUBMISSION: PMS[] = [PMS.GRD_USER, PMS.EXAM_AD, ...VIEW_REPORT];
/** Điểm danh, bài tập, buổi học, điểm nhập tay */
export const EDIT_SESSIONS: PMS[] = [PMS.ATT_USER, PMS.GRD_USER];
/** Chụp và tải ảnh bài làm */
export const CAPTURE: PMS[] = [PMS.GRD_USER];
