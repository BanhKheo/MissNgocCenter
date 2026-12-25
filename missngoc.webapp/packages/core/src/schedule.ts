/** Lịch học cố định trong tuần: thứ học (1 = thứ 2 ... 7 = chủ nhật) và giờ bắt đầu, kết thúc dạng HH:mm */

export const WEEKDAY_LABEL: Record<number, string> = { 1: 'T2', 2: 'T3', 3: 'T4', 4: 'T5', 5: 'T6', 6: 'T7', 7: 'CN' };

const HH_MM = /^([01]\d|2[0-3]):[0-5]\d$/;

export const isHourMinute = (v: string) => HH_MM.test(v);

/** Thứ liền nhau gộp bằng gạch nối, còn lại nối bằng " + ": [6, 7] → "T7-CN", [2, 4] → "T3 + T5" */
function formatDays(days: number[]): string {
  const sorted = [...new Set(days)].filter((d) => d >= 1 && d <= 7).sort((a, b) => a - b);
  const groups: number[][] = [];
  for (const d of sorted) {
    const last = groups[groups.length - 1];
    if (last && d === last[last.length - 1] + 1) last.push(d);
    else groups.push([d]);
  }
  return groups.map((g) => (g.length === 1 ? WEEKDAY_LABEL[g[0]] : `${WEEKDAY_LABEL[g[0]]}-${WEEKDAY_LABEL[g[g.length - 1]]}`)).join(' + ');
}

/** "19:30" → "19h30" */
const hourLabel = (t: string) => t.replace(':', 'h');

/** Chuỗi hiển thị của lịch học, ví dụ "T3 + T5 (18h00-19h30)". Chưa có lịch thì trả chuỗi rỗng */
export function formatSchedule(days: number[] | null | undefined, start?: string | null, end?: string | null): string {
  if (!days || days.length === 0) return '';
  const d = formatDays(days);
  return start && end ? `${d} (${hourLabel(start)}-${hourLabel(end)})` : d;
}
