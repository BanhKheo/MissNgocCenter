import { describe, expect, it } from 'vitest';
import { greetingOf } from './greeting';

describe('lời chào của Trợ lý AI', () => {
  it('theo giờ trong ngày', () => {
    expect([2, 4, 10, 11, 12, 13, 17, 18, 23].map((h) => greetingOf(h))).toEqual(
      ['tối', 'sáng', 'sáng', 'trưa', 'trưa', 'chiều', 'chiều', 'tối', 'tối'].map((p) => `Chào buổi ${p}!`),
    );
  });
  it('gọi bằng tên, không gọi cả họ', () => expect(greetingOf(20, 'Nguyễn Tấn Khánh ')).toBe('Chào buổi tối, Khánh!'));
  it('không có tên thì chỉ chào', () => expect(greetingOf(8, '  ')).toBe('Chào buổi sáng!'));
});
