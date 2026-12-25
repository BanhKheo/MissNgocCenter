import { describe, expect, it } from 'vitest';
import { filledBubbles } from './bubbles';

describe('số ô được tô theo tiến độ', () => {
  it('chưa có bài nào thì không tô', () => {
    expect(filledBubbles(0, 0, 10)).toBe(0);
    expect(filledBubbles(0, 30, 10)).toBe(0);
  });
  it('mới chấm một bài vẫn thấy một ô', () => expect(filledBubbles(1, 100, 10)).toBe(1));
  it('còn một bài chưa chấm thì chưa tô kín', () => expect(filledBubbles(99, 100, 10)).toBe(9));
  it('chấm hết thì tô kín', () => expect(filledBubbles(30, 30, 10)).toBe(10));
});
