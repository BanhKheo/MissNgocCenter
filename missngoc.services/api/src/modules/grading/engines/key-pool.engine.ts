import { isQuotaError } from './fallback.engine';
import { NonRetryableExtractionError, type AnswerExtractor, type ExtractInput, type ExtractResult } from './types';

/** Lỗi do key chứ không do bài: sai key, key bị khoá, tài khoản Claude hết credit */
export function isKeyError(err: unknown): boolean {
  return /\b(401|403)\b|api.?key|authentication|permission|credit balance/i.test((err as Error)?.message ?? '');
}

/** "key1, key2,key3" → ["key1", "key2", "key3"], bỏ key trống và key trùng */
export function parseKeys(value: string | undefined): string[] {
  return [...new Set((value ?? '').split(',').map((k) => k.trim()).filter(Boolean))];
}

/**
 * Một engine chạy với nhiều API key, ví dụ GEMINI_API_KEY=key1,key2,key3.
 * Các bài chia lần lượt cho từng key, để không key nào chạm giới hạn mỗi phút quá sớm.
 * Key hết lượt (429) hoặc hỏng (sai key, hết credit) được nghỉ, bài đó chuyển sang key kế tiếp.
 * Lỗi do chính bài (ảnh hỏng, trả sai định dạng, mất mạng) thì báo ngay, không gọi thử các key khác.
 */
export class KeyPoolExtractor implements AnswerExtractor {
  readonly name: string;
  readonly model: string;
  private readonly restUntil: number[];
  private next = 0;

  constructor(
    private readonly keys: AnswerExtractor[],
    private readonly cooldownMs: number,
    private readonly now: () => number = Date.now,
  ) {
    this.name = keys[0].name;
    this.model = keys[0].model;
    this.restUntil = keys.map(() => 0);
  }

  async extract(input: ExtractInput): Promise<ExtractResult> {
    const start = this.next;
    this.next = (this.next + 1) % this.keys.length;
    const rotated = this.keys.map((_, i) => (start + i) % this.keys.length);
    const ready = rotated.filter((i) => this.restUntil[i] <= this.now());
    // Key nào cũng đang nghỉ thì vẫn thử lần lượt, biết đâu đã có lượt lại
    const order = ready.length > 0 ? ready : rotated;
    const errors: string[] = [];
    let quota = false;
    for (const i of order) {
      try {
        const res = await this.keys[i].extract(input);
        this.restUntil[i] = 0;
        return res;
      } catch (err) {
        if (!isQuotaError(err) && !isKeyError(err)) throw err;
        if (isQuotaError(err)) quota = true;
        this.restUntil[i] = this.now() + this.cooldownMs;
        errors.push(`key ${i + 1}/${this.keys.length}: ${(err as Error).message}`);
      }
    }
    // Có key hết lượt thì để hàng đợi thử lại sau (và engine dự phòng nhận bài); mọi key đều hỏng thì thử lại cũng vô ích
    const message = errors.join(' | ');
    throw quota ? new Error(message) : new NonRetryableExtractionError(message);
  }
}
