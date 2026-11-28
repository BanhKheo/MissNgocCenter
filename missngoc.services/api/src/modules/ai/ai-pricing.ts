/** Các tính năng có gọi AI, dùng làm khoá trong bảng ai_usages */
export const AI_FEATURE = {
  GRADE_SHEET: 'grade_sheet',
  ASSISTANT_CHAT: 'assistant_chat',
  CONNECTION_TEST: 'connection_test',
} as const;

export const AI_FEATURE_LABEL: Record<string, string> = {
  [AI_FEATURE.GRADE_SHEET]: 'Đọc phiếu trả lời (chấm bằng ảnh)',
  [AI_FEATURE.ASSISTANT_CHAT]: 'Hỏi trợ lý AI',
  [AI_FEATURE.CONNECTION_TEST]: 'Kiểm tra kết nối',
};

// Giá USD cho 1 triệu token (đầu vào, đầu ra). Chỉ là ước tính để theo dõi ngân sách; hoá đơn thật nằm ở nhà cung cấp.
const PRICES: { match: RegExp; input: number; output: number }[] = [
  { match: /haiku/i, input: 1, output: 5 },
  { match: /sonnet/i, input: 3, output: 15 },
  { match: /opus|fable/i, input: 5, output: 25 },
  { match: /gemini.*flash/i, input: 0.3, output: 2.5 },
  { match: /gemini/i, input: 1.25, output: 10 },
];

/** Chi phí ước tính (USD) của một lần gọi. Engine mock và model lạ tính 0. */
export function estimateCostUsd(model: string, inputTokens: number, outputTokens: number): number {
  const p = PRICES.find((x) => x.match.test(model));
  if (!p) return 0;
  return (inputTokens * p.input + outputTokens * p.output) / 1_000_000;
}
