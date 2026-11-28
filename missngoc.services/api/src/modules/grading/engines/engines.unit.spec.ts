import { test } from 'node:test';
import assert from 'node:assert/strict';
import { compactToSheet, parseCompactAnswer } from './compact';
import { FallbackExtractor } from './fallback.engine';
import { KeyPoolExtractor, parseKeys } from './key-pool.engine';
import { buildPrompt } from './prompt';
import { NonRetryableExtractionError, type AnswerExtractor, type ExtractInput, type ExtractResult } from './types';

const input: ExtractInput = { images: [{ data: Buffer.from('anh'), mimeType: 'image/jpeg' }], questionCount: 2, options: ['A', 'B', 'C', 'D'] };

const okResult = (model: string): ExtractResult => ({
  sheet: { studentNameRead: null, versionCodeRead: null, answers: [] },
  raw: {},
  model,
  usage: {},
});

/** Engine giả: chạy lần lượt các hành vi đã cho, đếm số lần được gọi */
function fakeEngine(name: string, behaviours: (Error | 'ok')[]): AnswerExtractor & { calls: number } {
  return {
    name,
    model: `${name}-model`,
    calls: 0,
    async extract() {
      const b = behaviours[Math.min(this.calls++, behaviours.length - 1)];
      if (b === 'ok') return okResult(`${name}-model`);
      throw b;
    },
  };
}

test('fallback: Gemini hết lượt thì chuyển sang engine sau, Gemini được nghỉ rồi thử lại sau', async () => {
  let now = 0;
  const gemini = fakeEngine('gemini', [new Error('Gemini API 429: Rate limit exceeded (limit: 20 requests per day)'), 'ok']);
  const claude = fakeEngine('claude', ['ok']);
  const chain = new FallbackExtractor([gemini, claude], 15 * 60_000, () => now);

  const first = await chain.extract(input);
  assert.equal(first.engine, 'claude');
  assert.equal(first.model, 'claude-model');

  // Đang nghỉ: bài sau đi thẳng engine sau, không gọi Gemini
  now = 5 * 60_000;
  assert.equal((await chain.extract(input)).engine, 'claude');
  assert.equal(gemini.calls, 1);

  // Hết giờ nghỉ: thử Gemini lại
  now = 16 * 60_000;
  assert.equal((await chain.extract(input)).engine, 'gemini');
  assert.equal(gemini.calls, 2);
});

test('fallback: mọi engine đều lỗi thì báo đủ lý do; có lỗi tạm thời thì để hàng đợi thử lại', async () => {
  const bad = new FallbackExtractor(
    [fakeEngine('gemini', [new NonRetryableExtractionError('ảnh hỏng')]), fakeEngine('claude', [new NonRetryableExtractionError('ảnh hỏng')])],
    60_000,
  );
  await assert.rejects(bad.extract(input), (err: Error) => err instanceof NonRetryableExtractionError && /gemini: ảnh hỏng \| claude: ảnh hỏng/.test(err.message));

  const busy = new FallbackExtractor(
    [fakeEngine('gemini', [new Error('Gemini API 503: overloaded')]), fakeEngine('claude', [new NonRetryableExtractionError('Claude API: sai key')])],
    60_000,
  );
  await assert.rejects(busy.extract(input), (err: Error) => !(err instanceof NonRetryableExtractionError) && /503/.test(err.message));
});

test('key pool: chia bài lần lượt cho từng key; key hết lượt được nghỉ, bài chuyển sang key khác', async () => {
  let now = 0;
  const k1 = fakeEngine('gemini', ['ok', new Error('Gemini API 429: Resource exhausted'), 'ok']);
  const k2 = fakeEngine('gemini', ['ok']);
  const k3 = fakeEngine('gemini', ['ok']);
  const pool = new KeyPoolExtractor([k1, k2, k3], 15 * 60_000, () => now);

  // Xoay vòng: mỗi bài một key
  for (let i = 0; i < 3; i++) await pool.extract(input);
  assert.deepEqual([k1.calls, k2.calls, k3.calls], [1, 1, 1]);

  // Key 1 hết lượt: bài đó chuyển sang key 2, key 1 được nghỉ
  await pool.extract(input);
  assert.deepEqual([k1.calls, k2.calls, k3.calls], [2, 2, 1]);
  for (let i = 0; i < 3; i++) await pool.extract(input);
  assert.equal(k1.calls, 2);

  // Hết giờ nghỉ: key 1 nhận bài lại
  now = 16 * 60_000;
  for (let i = 0; i < 3; i++) await pool.extract(input);
  assert.equal(k1.calls, 3);
});

test('key pool: lỗi do bài thì không thử key khác; mọi key hết lượt thì engine dự phòng nhận bài', async () => {
  const k1 = fakeEngine('gemini', [new NonRetryableExtractionError('Gemini trả về JSON không hợp lệ')]);
  const k2 = fakeEngine('gemini', ['ok']);
  await assert.rejects(new KeyPoolExtractor([k1, k2], 60_000).extract(input), NonRetryableExtractionError);
  assert.equal(k2.calls, 0);

  // Sai key thì bỏ qua key đó
  const bad = fakeEngine('claude', [new NonRetryableExtractionError('Claude API: 401 invalid x-api-key')]);
  const good = fakeEngine('claude', ['ok']);
  assert.equal((await new KeyPoolExtractor([bad, good], 60_000).extract(input)).model, 'claude-model');

  const tired = () => fakeEngine('gemini', [new Error('Gemini API 429: quota exceeded')]);
  const chain = new FallbackExtractor([new KeyPoolExtractor([tired(), tired()], 60_000), fakeEngine('claude', ['ok'])], 60_000);
  assert.equal((await chain.extract(input)).engine, 'claude');
});

test('parseKeys: tách theo dấu phẩy, bỏ khoảng trắng, key trống và key trùng', () => {
  assert.deepEqual(parseKeys(' a, b,,a , c '), ['a', 'b', 'c']);
  assert.deepEqual(parseKeys(undefined), []);
});

test('compact: đọc mã ngắn của từng câu, chuỗi sai cú pháp thành unclear', () => {
  assert.deepEqual(parseCompactAnswer('12A'), { q: 12, choice: 'A', status: 'clear' });
  assert.deepEqual(parseCompactAnswer('12 b?'), { q: 12, choice: 'B', status: 'unclear' });
  assert.deepEqual(parseCompactAnswer('12?'), { q: 12, choice: null, status: 'unclear' });
  assert.deepEqual(parseCompactAnswer('12-'), { q: 12, choice: null, text: null, status: 'blank' });
  assert.deepEqual(parseCompactAnswer('12*'), { q: 12, choice: null, text: null, status: 'multiple' });
  assert.deepEqual(parseCompactAnswer('5=eight hours'), { q: 5, choice: null, text: 'eight hours', status: 'clear' });
  assert.deepEqual(parseCompactAnswer('5?=creativty'), { q: 5, choice: null, text: 'creativty', status: 'unclear' });
  assert.deepEqual(parseCompactAnswer('12AB'), { q: 12, choice: null, status: 'unclear' });
  assert.equal(parseCompactAnswer('A'), null);

  const sheet = compactToSheet({ versionCodeRead: '', answers: ['1A', 'rác', '2-'] });
  assert.equal(sheet.studentNameRead, null);
  assert.equal(sheet.versionCodeRead, null);
  assert.deepEqual(sheet.answers.map((a) => a.q), [1, 2]);
});

test('prompt: không còn yêu cầu đọc tên học sinh, trả mỗi câu một chuỗi ngắn', () => {
  const p = buildPrompt({ images: [], questionCount: 20, options: ['A', 'B', 'C', 'D'] });
  assert.doesNotMatch(p, /studentNameRead/);
  assert.match(p, /exactly 20 short strings/);
});
