import { parseKeyAnswer, splitTextAnswers, type KeyAnswer, type QuestionKind } from '@missngoc/core';

/** Lưới đáp án của một mã đề: đọc chuỗi dán vào, so sánh đã sửa chưa */

/** Một câu trong lưới: trắc nghiệm giữ các chữ đúng, điền từ giữ nguyên chuỗi đang gõ */
export interface Cell {
  kind: QuestionKind;
  correct: string[];
  text: string;
}

export const emptyCell = (kind: QuestionKind): Cell => ({ kind, correct: [], text: '' });

export const fromAnswer = (a: KeyAnswer): Cell =>
  a.kind === 'text' ? { kind: 'text', correct: [], text: a.correct.join(' / ') } : { kind: 'choice', correct: a.correct, text: '' };

/** Câu điền từ: mỗi cách viết đúng một ô, lưu chung một chuỗi ngăn bằng " / " */
export const partsOf = (text: string) => (text === '' ? [''] : text.split(' / '));
export const joinParts = (parts: string[]) => parts.join(' / ');

export const isFilled = (c: Cell) => (c.kind === 'text' ? splitTextAnswers(c.text).length > 0 : c.correct.length > 0);

/** Dạng gọn của lưới để so sánh "đã sửa chưa lưu" */
export const fingerprint = (grid: Cell[]) => JSON.stringify(grid.map((c) => (c.kind === 'text' ? ['t', splitTextAnswers(c.text)] : ['c', c.correct])));

/** Đọc chuỗi đáp án dán vào: "1.C 2.D 5. twice 8. eight hours", "1A 2B 3C" hoặc "ABCDA..." */
export function parseKeyString(text: string, count: number, options: string): (KeyAnswer | null)[] {
  const out: (KeyAnswer | null)[] = Array.from({ length: count }, () => null);
  // Số câu có dấu . : ) phía sau thì cắt theo số câu, đọc được cả câu điền từ. Câu ngoài số câu của bài thì bỏ qua.
  const numbered = [...text.matchAll(/(?:^|[\s,;])(\d+)\s*[.:)]/g)];
  if (numbered.length > 0) {
    numbered.forEach((m, i) => {
      const q = Number(m[1]);
      const end = i + 1 < numbered.length ? numbered[i + 1].index : text.length;
      // Đáp án không xuống dòng: cắt ở cuối dòng để không dính chữ của phần sau
      const raw = text.slice(m.index + m[0].length, end).split(/\r?\n/)[0].replace(/[,;]\s*$/, '');
      const parsed = parseKeyAnswer(raw, options);
      if (q >= 1 && q <= count && !('error' in parsed)) out[q - 1] = parsed;
    });
    return out;
  }
  const t = text.toUpperCase();
  const pairs = [...t.matchAll(/(\d+)\s*[.:)-]?\s*([A-E](?:\s*[,/]\s*[A-E])*)/g)];
  if (pairs.length > 0) {
    for (const m of pairs) {
      const q = Number(m[1]);
      const letters = m[2].split(/[,/\s]+/).filter((l) => options.includes(l));
      if (q >= 1 && q <= count && letters.length) out[q - 1] = { kind: 'choice', correct: letters };
    }
    return out;
  }
  const letters = t.replace(/[^A-E]/g, '').split('');
  letters.slice(0, count).forEach((l, i) => {
    if (options.includes(l)) out[i] = { kind: 'choice', correct: [l] };
  });
  return out;
}
