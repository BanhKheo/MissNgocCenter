import type { Choice, ExtractedAnswer, ExtractedSheet } from './types';

/**
 * Định dạng gọn AI trả về cho mỗi câu: một chuỗi ngắn thay vì một object JSON, giảm khoảng 3/4 token ra.
 * Số câu đứng đầu để AI tự dò hàng, tránh đọc lệch dòng.
 *   Trắc nghiệm: "12A" chọn rõ · "12A?" không chắc, đoán A · "12?" không đọc được · "12-" bỏ trống · "12*" chọn nhiều ô
 *   Điền từ:     "12=water" rõ · "12?=watr" không chắc · "12?" · "12-" · "12*"
 * Chuỗi sai cú pháp thì thành "unclear" để người duyệt xem; câu thiếu thì normalizeSheet tự bù.
 */
export function parseCompactAnswer(item: string): ExtractedAnswer | null {
  const m = /^\s*(\d+)\s*([\s\S]*)$/.exec(item);
  if (!m) return null;
  const q = Number(m[1]);
  let rest = m[2].trim();
  if (rest === '-') return { q, choice: null, text: null, status: 'blank' };
  if (rest === '*') return { q, choice: null, text: null, status: 'multiple' };

  let unclear = false;
  if (rest.startsWith('?')) {
    unclear = true;
    rest = rest.slice(1).trim();
  }
  if (rest.startsWith('=')) {
    const text = rest.slice(1).trim() || null;
    return { q, choice: null, text, status: unclear || !text ? 'unclear' : 'clear' };
  }
  if (rest.endsWith('?')) {
    unclear = true;
    rest = rest.slice(0, -1).trim();
  }
  const choice = rest.toUpperCase();
  if (!/^[A-E]$/.test(choice)) return { q, choice: null, status: 'unclear' };
  return { q, choice: choice as Choice, status: unclear ? 'unclear' : 'clear' };
}

export interface CompactSheet {
  versionCodeRead: string | null;
  answers: string[];
}

// Không cho AI đọc tên học sinh (bớt token, ít giá trị): studentNameRead luôn null nên không còn cảnh báo lệch tên
export function compactToSheet(raw: CompactSheet): ExtractedSheet {
  return {
    studentNameRead: null,
    versionCodeRead: raw.versionCodeRead || null,
    answers: (raw.answers ?? []).map(parseCompactAnswer).filter((a): a is ExtractedAnswer => a !== null),
  };
}
