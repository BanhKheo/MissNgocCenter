/** Số ô được tô: có bài đã chấm thì ít nhất một ô, chưa chấm hết thì không tô kín */
export function filledBubbles(value: number, total: number, count: number): number {
  if (total <= 0 || value <= 0) return 0;
  if (value >= total) return count;
  return Math.min(count - 1, Math.max(1, Math.round((value / total) * count)));
}
