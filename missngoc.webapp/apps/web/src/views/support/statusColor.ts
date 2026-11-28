import type { FeedbackStatus } from '../../api/types';

/** Màu nhãn trạng thái góp ý */
export const STATUS_COLOR: Record<FeedbackStatus, string> = { NEW: 'default', IN_PROGRESS: 'blue', DONE: 'green', REJECTED: 'red' };
