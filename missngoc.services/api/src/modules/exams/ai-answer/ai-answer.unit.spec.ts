import assert from 'node:assert/strict';
import { describe, it } from 'node:test';
import ExcelJS from 'exceljs';
import { buildAiAnswer, parseTablesFromText } from './ai-answer';
import { buildAiTemplate, tablesFromWorkbook } from './ai-answer.template';

/** So khớp một phần: mọi khoá của `expected` phải bằng trong `actual` */
function partial(actual: unknown, expected: Record<string, unknown>) {
  const a = actual as Record<string, unknown>;
  for (const [k, v] of Object.entries(expected)) assert.deepEqual(a[k], v, `khoá ${k}`);
}

const SAMPLE = `Đây là kết quả:

Bảng THÔNG TIN: | Mục | Giá trị |
|---|---|
| Điểm tối đa | 10 |
| Số trang ảnh mỗi học sinh | 2 |
| Kiểu phiếu | Viết tay |
| Chữ cái lựa chọn | ABCD |

Bảng CẤU TRÚC:
| Phần | Loại | Câu từ | Câu đến | Điểm phần | Đọc đáp án ở đâu | Không phân biệt dấu | Hai chỗ ghi đáp án |
|---|---|---|---|---|---|---|---|
| Part 1 | Điền từ | 1 | 3 | 4 | | | |
| Part 2 | Trắc nghiệm | 1 | 3 | 3 | | | |
| Part 3 | Trắc nghiệm | 1 | 2 | 1.5 | bảng ô cuối trang | | Lấy ô |
| Part 3 | Điền từ | 3 | 4 | 1.5 | | Có | |

Bảng ĐÁP ÁN:
| Mã đề | Phần | Câu | Đáp án đúng | Cách viết đúng khác 1 | Cách viết đúng khác 2 |
|---|---|---|---|---|---|
| | Part 1 | 1 | decorate | Decorate | |
| | Part 1 | 2 | eight hours | 8 hours|eight hour | |
| | Part 1 | 3 | custom | | |
| | Part 2 | 1 | B | | |
| | Part 2 | 2 | A/B | | |
| | Part 2 | 3 | D | | |
| | Part 3 | 1 | C | | |
| | Part 3 | 2 | A | | |
| | Part 3 | 3 | phong cảnh | cảnh quan | |
| | Part 3 | 4 | rừng | | |
`;

describe('parseTablesFromText + buildAiAnswer', () => {
  const result = buildAiAnswer(parseTablesFromText(SAMPLE));

  it('đọc đủ ba bảng và không có lỗi', () => {
    assert.deepEqual(result.errors, []);
    assert.equal(result.questionCount, 10);
    partial(result.info, { maxScore: 10, pages: 2, sheetType: 'Viết tay', options: 'ABCD' });
  });

  it('đánh số liên tục toàn bài theo thứ tự các dòng cấu trúc', () => {
    assert.deepEqual(result.parts.map((p) => [p.name, p.firstQ, p.lastQ]), [
      ['Part 1', 1, 3],
      ['Part 2', 4, 6],
      ['Part 3', 7, 8],
      ['Part 3', 9, 10],
    ]);
  });

  it('phần tách hai dòng cùng tên: đáp án gắn đúng dòng theo khoảng câu và loại', () => {
    const items = result.keys[0].items;
    partial(items.find((i) => i.q === 7), { kind: 'choice', correct: ['C'] });
    partial(items.find((i) => i.q === 9), { kind: 'text' });
  });

  it('ô cuối chứa dấu | thì tách thành nhiều cách viết đúng', () => {
    const q2 = result.keys[0].items.find((i) => i.q === 2)!;
    assert.deepEqual(q2.correct, ['eight hours', '8 hours', 'eight hour']);
  });

  it('câu nhiều đáp án đúng ghi A/B', () => {
    assert.deepEqual(result.keys[0].items.find((i) => i.q === 5)!.correct, ['A', 'B']);
  });

  it('"Không phân biệt dấu" thêm bản không dấu của đáp án tiếng Việt', () => {
    const q9 = result.keys[0].items.find((i) => i.q === 9)!;
    for (const x of ['phong cảnh', 'phong canh', 'cảnh quan', 'canh quan']) assert.ok((q9.correct).includes(x), `thiếu ${x}`);
    assert.deepEqual(result.keys[0].items.find((i) => i.q === 1)!.correct, ['decorate']);
  });

  it('điểm từng câu cộng lại đúng bằng điểm phần', () => {
    const sum = (from: number, to: number) => Math.round(result.keys[0].items.filter((i) => i.q >= from && i.q <= to).reduce((s, i) => s + i.points, 0) * 1000) / 1000;
    assert.equal(sum(1, 3), 4);
    assert.equal(sum(4, 6), 3);
    assert.equal(sum(1, 10), 10);
  });

  it('cách đọc phiếu nêu số câu hệ thống và chỗ đọc đáp án', () => {
    assert.ok(result.layoutHint.includes('Số trang ảnh mỗi học sinh: 2'), 'Số trang ảnh mỗi học sinh: 2');
    assert.ok(result.layoutHint.includes('câu 7–8 của hệ thống'), 'câu 7–8 của hệ thống');
    assert.ok(result.layoutHint.includes('bảng ô cuối trang'), 'bảng ô cuối trang');
  });
});

describe('chia điểm không chia hết', () => {
  it('10 điểm cho 3 câu vẫn cộng lại đúng 10', () => {
    const t = parseTablesFromText(`| Phần | Loại | Câu từ | Câu đến | Điểm phần |
| P1 | Trắc nghiệm | 1 | 3 | 10 |
| Mã đề | Phần | Câu | Đáp án đúng |
| | P1 | 1 | A |
| | P1 | 2 | B |
| | P1 | 3 | C |`);
    const r = buildAiAnswer(t);
    assert.deepEqual(r.errors, []);
    assert.equal(Math.round(r.keys[0].items.reduce((s, i) => s + i.points, 0) * 1000) / 1000, 10);
  });
});

describe('báo lỗi dễ hiểu', () => {
  const header = '| Phần | Loại | Câu từ | Câu đến | Điểm phần |';
  const ans = '| Mã đề | Phần | Câu | Đáp án đúng |';

  it('thiếu câu trong bảng đáp án', () => {
    const r = buildAiAnswer(parseTablesFromText(`${header}\n| Part 1 | Trắc nghiệm | 1 | 3 | 3 |\n${ans}\n| | Part 1 | 1 | A |\n| | Part 1 | 3 | B |`));
    assert.ok(r.errors.join(' ').includes('thiếu 1 câu: Part 1 câu 2'), 'thiếu 1 câu: Part 1 câu 2');
  });

  it('loại câu sai', () => {
    const r = buildAiAnswer(parseTablesFromText(`${header}\n| Part 1 | Tự luận | 1 | 3 | 3 |\n${ans}\n| | Part 1 | 1 | A |`));
    assert.ok(r.errors.join(' ').includes('Trắc nghiệm'), 'Trắc nghiệm');
  });

  it('chữ cái ngoài bộ lựa chọn', () => {
    const r = buildAiAnswer(parseTablesFromText(`${header}\n| P | Trắc nghiệm | 1 | 1 | 1 |\n${ans}\n| | P | 1 | E |`));
    assert.ok(r.errors.join(' ').includes('không thuộc ABCD'), 'không thuộc ABCD');
  });

  it('câu trùng', () => {
    const r = buildAiAnswer(parseTablesFromText(`${header}\n| P | Trắc nghiệm | 1 | 1 | 1 |\n${ans}\n| | P | 1 | A |\n| | P | 1 | B |`));
    assert.ok(r.errors.join(' ').includes('bị trùng'), 'bị trùng');
  });

  it('thiếu bảng cấu trúc', () => {
    const r = buildAiAnswer(parseTablesFromText(`${ans}\n| | P | 1 | A |`));
    assert.ok(r.errors.join(' ').includes('Thiếu bảng CẤU TRÚC'), 'Thiếu bảng CẤU TRÚC');
  });

  it('tổng điểm khác điểm tối đa chỉ là cảnh báo', () => {
    const r = buildAiAnswer(parseTablesFromText(`${header}\n| P | Trắc nghiệm | 1 | 1 | 9 |\n${ans}\n| | P | 1 | A |`));
    assert.deepEqual(r.errors, []);
    assert.ok(r.warnings.join(' ').includes('Tổng điểm các phần là 9'), 'Tổng điểm các phần là 9');
  });

  it('nhiều mã đề: mỗi mã đề phải đủ câu', () => {
    const r = buildAiAnswer(parseTablesFromText(`${header}\n| P | Trắc nghiệm | 1 | 2 | 2 |\n${ans}\n| 101 | P | 1 | A |\n| 101 | P | 2 | B |\n| 102 | P | 1 | C |`));
    assert.ok(r.errors.join(' ').includes('Mã đề 102 thiếu 1 câu'), 'Mã đề 102 thiếu 1 câu');
    assert.deepEqual(r.keys.map((k) => k.versionCode), ['101', '102']);
  });
});

describe('copy từ Excel (ngăn bằng Tab)', () => {
  it('đọc được bảng ngăn bằng Tab', () => {
    const t = parseTablesFromText('Mục\tGiá trị\nĐiểm tối đa\t8\nKiểu phiếu\tKhoanh trên đề');
    const r = buildAiAnswer(t);
    partial(r.info, { maxScore: 8, sheetType: 'Khoanh trên đề' });
  });
});

describe('file Excel mẫu', () => {
  it('mẫu có đủ 4 sheet, Thông tin điền sẵn; điền thêm rồi đọc lại ra đúng đề', async () => {
    const buf = await buildAiTemplate({ title: 'Điểm T6 20/11', maxScore: 10, options: 'ABCD' });
    const wb = new ExcelJS.Workbook();
    await wb.xlsx.load(buf as unknown as ExcelJS.Buffer);
    assert.deepEqual(wb.worksheets.map((w) => w.name), ['Hướng dẫn', 'Thông tin', 'Cấu trúc', 'Đáp án']);
    // Điền như AI sẽ làm
    wb.getWorksheet('Cấu trúc')!.addRows([
      ['Part 1', 'Điền từ', 1, 2, 5],
      ['Part 2', 'Trắc nghiệm', 1, 2, 5],
    ]);
    wb.getWorksheet('Đáp án')!.addRows([
      ['', 'Part 1', 1, 'apple', 'Apple'],
      ['', 'Part 1', 2, 'eight hours', '8 hours|eight hour'],
      ['', 'Part 2', 1, 'A'],
      ['', 'Part 2', 2, 'C'],
    ]);
    const filled = Buffer.from(await wb.xlsx.writeBuffer());
    const r = buildAiAnswer(await tablesFromWorkbook(filled));
    assert.deepEqual(r.errors, []);
    assert.equal(r.questionCount, 4);
    assert.equal(r.info.maxScore, 10);
    assert.deepEqual(r.keys[0].items[1].correct, ['eight hours', '8 hours', 'eight hour']);
  });

  it('mẫu chưa điền thì báo thiếu cấu trúc và đáp án, không báo nhầm', async () => {
    const buf = await buildAiTemplate({ title: 'X', maxScore: 10, options: 'ABCD' });
    const r = buildAiAnswer(await tablesFromWorkbook(buf));
    assert.ok(r.errors.length > 0);
  });
});
