import { describe, expect, it } from 'vitest';
import { parseKeyString } from './answerKeyGrid';

describe('parseKeyString', () => {
  const choice = (...correct: string[]) => ({ kind: 'choice', correct });

  it('đọc dạng có số câu, gồm câu điền từ', () => {
    const r = parseKeyString('1.C 2. eight hours', 3, 'ABCD');
    expect(r[0]).toMatchObject(choice('C'));
    expect(r[1]).toMatchObject({ kind: 'text', correct: ['eight hours'] });
    expect(r[2]).toBeNull();
  });

  it('đọc dạng "1A 2B" và "ABCD"', () => {
    expect(parseKeyString('1A 2B', 2, 'ABCD')).toEqual([choice('A'), choice('B')]);
    expect(parseKeyString('abd', 3, 'ABCD')).toEqual([choice('A'), choice('B'), choice('D')]);
  });

  it('bỏ câu ngoài số câu và chữ ngoài bộ lựa chọn', () => {
    expect(parseKeyString('1A 9B', 2, 'ABCD')).toEqual([choice('A'), null]);
    expect(parseKeyString('1E', 1, 'ABCD')).toEqual([null]);
  });
});
