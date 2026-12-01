/** Thời gian gõ một chữ của TypedText (ms) */
export const TYPE_STEP = 34;

/** Lời chào theo giờ trong ngày, gọi bằng tên (từ cuối của họ tên người Việt) */
export function greetingOf(hour: number, fullName?: string): string {
  const part = hour < 4 ? 'tối' : hour < 11 ? 'sáng' : hour < 13 ? 'trưa' : hour < 18 ? 'chiều' : 'tối';
  const name = fullName?.trim().split(/\s+/).pop();
  return name ? `Chào buổi ${part}, ${name}!` : `Chào buổi ${part}!`;
}
