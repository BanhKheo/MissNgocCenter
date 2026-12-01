import { describe, expect, it } from 'vitest';
import { fold, matches } from './text';

describe('tìm không dấu', () => {
  it('bỏ dấu, chữ hoa và chữ đ', () => {
    expect(fold('Nguyễn Đức Anh')).toBe('nguyen duc anh');
    expect(fold('ĐỖ THỊ ƯỚC')).toBe('do thi uoc');
  });

  it('khớp tên hoặc mã, có dấu hay không dấu', () => {
    expect(matches('duc', 'Nguyễn Đức Anh', 'HS01')).toBe(true);
    expect(matches('Đức', 'Nguyen Duc Anh')).toBe(true);
    expect(matches(' hs01 ', 'Nguyễn Đức Anh', 'HS01')).toBe(true);
    expect(matches('lan', 'Nguyễn Đức Anh', 'HS01')).toBe(false);
  });

  it('từ khoá rỗng thì khớp mọi dòng', () => {
    expect(matches('  ', 'An')).toBe(true);
  });
});
