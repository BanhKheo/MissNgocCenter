import { ClaudeExtractor } from './claude.engine';
import { FallbackExtractor } from './fallback.engine';
import { GeminiExtractor } from './gemini.engine';
import { KeyPoolExtractor, parseKeys } from './key-pool.engine';
import { MockExtractor } from './mock.engine';
import type { AnswerExtractor, EngineName } from './types';

/** Một key thì tạo engine thường; nhiều key ngăn bằng dấu phẩy thì xoay vòng giữa các key */
function withKeys(value: string | undefined, make: (apiKey?: string) => AnswerExtractor, cooldownMs: number): AnswerExtractor {
  const keys = parseKeys(value);
  if (keys.length <= 1) return make(keys[0]);
  return new KeyPoolExtractor(keys.map(make), cooldownMs);
}

function createOne(name: string, cooldownMs: number): AnswerExtractor {
  switch (name as EngineName) {
    case 'claude':
      return withKeys(process.env.ANTHROPIC_API_KEY, (apiKey) => new ClaudeExtractor({ apiKey }), cooldownMs);
    case 'gemini':
      return withKeys(process.env.GEMINI_API_KEY, (apiKey) => new GeminiExtractor({ apiKey }), cooldownMs);
    case 'mock':
      return new MockExtractor();
    default:
      throw new Error(`GRADING_ENGINE không hợp lệ: ${name}. Chọn một trong: claude, gemini, mock`);
  }
}

/**
 * Chọn engine theo GRADING_ENGINE. Đổi engine không phải sửa code.
 * Ghi nhiều engine ngăn bằng dấu phẩy (ví dụ gemini,claude) thì engine đầu lỗi hoặc hết lượt sẽ chuyển sang engine sau.
 * GEMINI_API_KEY, ANTHROPIC_API_KEY cũng nhận nhiều key ngăn bằng dấu phẩy: key hết lượt thì chuyển sang key khác.
 */
export function createExtractor(name: string | undefined = process.env.GRADING_ENGINE): AnswerExtractor {
  const names = (name ?? 'mock')
    .split(',')
    .map((n) => n.trim().toLowerCase())
    .filter(Boolean);
  const minutes = Number(process.env.FALLBACK_COOLDOWN_MINUTES ?? 15);
  const cooldownMs = (Number.isFinite(minutes) ? minutes : 15) * 60_000;
  if (names.length <= 1) return createOne(names[0] ?? 'mock', cooldownMs);
  return new FallbackExtractor(
    names.map((n) => createOne(n, cooldownMs)),
    cooldownMs,
  );
}
