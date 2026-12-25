import ExcelJS from 'exceljs';
import type { AiTables, Matrix } from './ai-answer';

/** Tiêu đề cột đúng như file Excel mẫu và prompt mẫu; không đổi vì AI và bộ đọc đều dựa vào đây */
export const INFO_HEADER = ['Mục', 'Giá trị'];
export const STRUCTURE_HEADER = ['Phần', 'Loại', 'Câu từ', 'Câu đến', 'Điểm phần', 'Đọc đáp án ở đâu', 'Không phân biệt dấu', 'Hai chỗ ghi đáp án'];
export const ANSWER_HEADER = ['Mã đề', 'Phần', 'Câu', 'Đáp án đúng', ...Array.from({ length: 12 }, (_, i) => `Cách viết đúng khác ${i + 1}`)];

/** Prompt mẫu gửi kèm file Word đề và file Excel mẫu cho Gemini hoặc ChatGPT */
export function buildAiPrompt(examTitle: string): string {
  return `Bạn là trợ lý soạn đáp án cho phần mềm chấm bài kiểm tra bằng ảnh của trung tâm tiếng Anh.
Tôi gửi kèm: (1) đề kiểm tra "${examTitle}" (file Word, phần ĐÁP ÁN ở cuối đề), (2) file Excel mẫu.

Hãy điền file Excel mẫu theo đúng đề và trả lại file .xlsx: giữ nguyên tên các sheet "Thông tin", "Cấu trúc", "Đáp án"
và giữ nguyên dòng tiêu đề cột. Nếu không tạo được file, hãy trả lời bằng 3 bảng markdown có đúng các tiêu đề cột như sau
(không thêm bớt cột, không gộp ô):

Bảng THÔNG TIN: | ${INFO_HEADER.join(' | ')} |
- Điểm tối đa | 10
- Số trang ảnh mỗi học sinh | số trang giấy có chữ học sinh viết cần chụp để chấm (học sinh làm hết vào 1 trang thì ghi 1)
- Kiểu phiếu | "Viết tay" (học sinh viết chữ cái / từ vào chỗ trống, ô, bảng) hoặc "Khoanh trên đề" (chỉ khoanh đáp án trên đề)
- Chữ cái lựa chọn | các chữ cái của câu trắc nghiệm, VD ABCD

Bảng CẤU TRÚC: | ${STRUCTURE_HEADER.join(' | ')} |
- Mỗi dòng là một phần của đề, theo thứ tự trên đề.
- Phần: tên phần như trên đề, ngắn gọn (VD "Part 1", "Part 2").
- Loại: "Trắc nghiệm" (chọn A/B/C/D) hoặc "Điền từ" (viết từ, chính tả / nghe viết, dịch, chia dạng từ, điền chỗ trống...).
  Một phần trên đề có cả câu trắc nghiệm và câu phải viết thì tách thành 2 dòng CÙNG tên phần.
- Câu từ / Câu đến: số câu IN TRÊN GIẤY. Phần đánh số lại từ 1 thì ghi 1. VD Part 3 câu 1–15 trắc nghiệm, câu 16–20 viết
  → 2 dòng "Part 3": 1–15 và 16–20.
- Điểm phần: điểm của phần theo đề (VD "2.5 điểm" → 2.5). Phần bị tách 2 dòng thì chia điểm theo số câu
  (VD phần 5 điểm, 20 câu: 15 câu trắc nghiệm = 3.75, 5 câu viết = 1.25). Tổng điểm các dòng phải bằng 10.
- Đọc đáp án ở đâu: chỉ ghi khi đề bắt học sinh ghi đáp án ở chỗ khác câu hỏi (bảng ô, khung trả lời cuối trang...),
  VD "học sinh ghi đáp án vào bảng ô WRITE YOUR PART 3 ANSWERS IN THE BOXES BELOW". Còn lại để trống.
- Không phân biệt dấu: ghi "Có" nếu phần đó chấp nhận tiếng Việt viết không dấu; mặc định để trống.
- Hai chỗ ghi đáp án: để trống. Chỉ ghi "Lấy ô" khi học sinh vừa khoanh ở câu hỏi vừa chép vào bảng ô và lấy bảng ô làm chuẩn.

Bảng ĐÁP ÁN: | ${ANSWER_HEADER.join(' | ')} |
- Mỗi câu một dòng, đủ mọi câu của mọi phần. Mã đề: để trống nếu đề chỉ có một mã đề.
- Phần: đúng tên phần ở bảng CẤU TRÚC. Câu: số câu in trên giấy.
- Đáp án đúng: trắc nghiệm ghi MỘT chữ cái (câu có nhiều đáp án đúng ghi A/B). Câu viết ghi đáp án chính.
- Cách viết đúng khác 1, 2...: từ 1 hoặc vài đáp án trong đề, hãy TỰ TẠO mọi đáp án đúng có thể có của câu viết, mỗi ô MỘT cách.
  Hết ô thì ghi tiếp vào ô cuối, ngăn cách bằng dấu | (VD eight hours|8 hours). Cần có:
  + Cách viết khác: hoa / thường, gạch nối, khoảng trắng. VD T-shirt → t-shirt, tshirt, T shirt, t shirt.
  + Viết tắt và viết đầy đủ. VD mustn't litter → must not litter.
  + Đáp án tiếng Việt: có dấu và không dấu, các cách nói tương đương. VD phong cảnh → cảnh quan, phong canh, canh quan; rừng → khu rừng.
  + Từ đồng nghĩa đúng nghĩa trong ngữ cảnh, ở MỌI phần kể cả phần nghe / chính tả. VD picture → photo, photograph; fridge → refrigerator.
  Không đưa vào từ khác nghĩa hoặc sai từ loại so với đáp án gốc. Câu trắc nghiệm không dùng các cột này.
- Lấy đáp án theo phần ĐÁP ÁN trong đề. Phần nghe / chính tả (dictation): đáp án theo đúng thứ tự danh sách đọc cho học sinh
  nghe (audio list), không lấy theo thứ tự của phần khác.
- Phần dịch: ghi đáp án theo chiều đề yêu cầu (Anh → Việt thì đáp án tiếng Việt, Việt → Anh thì đáp án tiếng Anh).
- Không thêm giải thích, không thêm dòng ghi chú vào các bảng.
Kiểm tra lại trước khi trả: số dòng bảng ĐÁP ÁN = tổng số câu ở bảng CẤU TRÚC; tổng Điểm phần = 10.`;
}

const HEAD_FILL: ExcelJS.Fill = { type: 'pattern', pattern: 'solid', fgColor: { argb: 'FF1F4E78' } };

function styleHeader(ws: ExcelJS.Worksheet, widths: number[]) {
  const row = ws.getRow(1);
  row.font = { bold: true, color: { argb: 'FFFFFFFF' } };
  row.eachCell((cell) => {
    cell.fill = HEAD_FILL;
    cell.alignment = { vertical: 'middle', wrapText: true };
  });
  widths.forEach((w, i) => (ws.getColumn(i + 1).width = w));
  ws.views = [{ state: 'frozen', ySplit: 1 }];
}

/** File Excel mẫu: Hướng dẫn (kèm prompt), Thông tin (điền sẵn), Cấu trúc và Đáp án (chỉ có tiêu đề) */
export async function buildAiTemplate(exam: { title: string; maxScore: number; options: string }): Promise<Buffer> {
  const wb = new ExcelJS.Workbook();

  const guide = wb.addWorksheet('Hướng dẫn');
  guide.getColumn(1).width = 140;
  const steps = [
    `SOẠN ĐÁP ÁN BẰNG AI — ${exam.title}`,
    '',
    '1. Mở Gemini hoặc ChatGPT, dán nguyên đoạn prompt bên dưới.',
    '2. Gửi kèm file Excel này và file Word đề kiểm tra (có phần ĐÁP ÁN).',
    '3. Tải file Excel AI trả về (hoặc copy các bảng AI trả lời), vào phần mềm: tab Đáp án → Soạn đáp án bằng AI → nhập file / dán bảng.',
    '4. Kiểm tra lại cấu trúc, điểm từng phần và đáp án trên màn hình rồi bấm "Lưu đáp án".',
    '',
    'PROMPT MẪU',
    buildAiPrompt(exam.title),
  ];
  steps.forEach((t, i) => {
    const cell = guide.getCell(i + 1, 1);
    cell.value = t;
    cell.alignment = { wrapText: true, vertical: 'top' };
    if (i === 0 || t === 'PROMPT MẪU') cell.font = { bold: true, size: 13 };
  });

  const info = wb.addWorksheet('Thông tin');
  info.addRow(INFO_HEADER);
  info.addRows([
    ['Tên bài', exam.title],
    ['Điểm tối đa', exam.maxScore],
    ['Số trang ảnh mỗi học sinh', 1],
    ['Kiểu phiếu', 'Viết tay'],
    ['Chữ cái lựa chọn', exam.options],
  ]);
  styleHeader(info, [32, 40]);

  const structure = wb.addWorksheet('Cấu trúc');
  structure.addRow(STRUCTURE_HEADER);
  styleHeader(structure, [14, 14, 10, 10, 12, 44, 18, 18]);

  const answers = wb.addWorksheet('Đáp án');
  answers.addRow(ANSWER_HEADER);
  styleHeader(answers, [10, 14, 8, 24, ...Array.from({ length: 12 }, () => 22)]);

  return Buffer.from(await wb.xlsx.writeBuffer());
}

function cellText(v: ExcelJS.CellValue): string {
  if (v === null || v === undefined) return '';
  if (typeof v === 'object') {
    if ('richText' in v) return v.richText.map((t) => t.text).join('');
    if ('result' in v) return cellText((v.result ?? null) as ExcelJS.CellValue);
    if ('text' in v) return String(v.text);
    if (v instanceof Date) return '';
    return '';
  }
  return String(v).trim();
}

/** Đọc ba sheet "Thông tin", "Cấu trúc", "Đáp án" của file Excel AI trả về thành các bảng thô */
export async function tablesFromWorkbook(buffer: Buffer): Promise<AiTables> {
  const wb = new ExcelJS.Workbook();
  await wb.xlsx.load(buffer as unknown as ExcelJS.Buffer);
  const fold = (s: string) =>
    s
      .normalize('NFD')
      .replace(/[̀-ͯ]/g, '')
      .replace(/đ/g, 'd')
      .toLowerCase()
      .trim();
  const matrixOf = (name: string): Matrix | undefined => {
    const ws = wb.worksheets.find((w) => fold(w.name) === fold(name));
    if (!ws) return undefined;
    const rows: Matrix = [];
    ws.eachRow({ includeEmpty: false }, (row) => {
      const cells: string[] = [];
      for (let c = 1; c <= row.cellCount; c++) cells.push(cellText(row.getCell(c).value));
      if (cells.some((x) => x !== '')) rows.push(cells);
    });
    return rows.length ? rows : undefined;
  };
  return { info: matrixOf('Thông tin'), structure: matrixOf('Cấu trúc'), answers: matrixOf('Đáp án') };
}
