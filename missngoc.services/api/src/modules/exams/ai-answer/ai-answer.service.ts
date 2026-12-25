import { BadRequestException, ConflictException, Injectable } from '@nestjs/common';
import { Prisma } from '@prisma/client';
import { AccessService } from '../../../common/access/access.service';
import type { AuthUser } from '../../../common/auth-user';
import { PrismaService } from '../../../prisma/prisma.service';
import { AnswerKeysService } from '../services/answer-keys.service';
import { buildAiAnswer, parseTablesFromText, type AiAnswerResult, type AiTables, type Matrix } from './ai-answer';
import { buildAiPrompt, buildAiTemplate, tablesFromWorkbook } from './ai-answer.template';

const MAX_TEXT = 300_000;
const MAX_ROWS = 2000;
const MAX_COLS = 40;
const MAX_CELL = 2000;

/** Bảng gửi lên từ trình duyệt là dữ liệu không tin cậy: giới hạn kích thước và ép mọi ô thành chuỗi */
function cleanMatrix(m: unknown): Matrix | undefined {
  if (m === undefined || m === null) return undefined;
  if (!Array.isArray(m) || m.length > MAX_ROWS) throw new BadRequestException('Bảng dữ liệu không hợp lệ');
  return m.map((row) => {
    if (!Array.isArray(row) || row.length > MAX_COLS) throw new BadRequestException('Bảng dữ liệu không hợp lệ');
    return row.map((c) => String(c ?? '').slice(0, MAX_CELL));
  });
}

export function cleanTables(t: unknown): AiTables {
  const o = (t ?? {}) as Record<string, unknown>;
  return { info: cleanMatrix(o.info), structure: cleanMatrix(o.structure), answers: cleanMatrix(o.answers) };
}

@Injectable()
export class AiAnswerService {
  constructor(
    private readonly prisma: PrismaService,
    private readonly access: AccessService,
    private readonly keys: AnswerKeysService,
  ) {}

  private async aiExam(actor: AuthUser, examId: string) {
    const exam = await this.access.assertExam(actor, examId);
    if (exam.gradingMode === 'MANUAL') throw new BadRequestException('Bài nhập điểm tay không có đáp án');
    return exam;
  }

  async prompt(actor: AuthUser, examId: string) {
    const exam = await this.aiExam(actor, examId);
    return { prompt: buildAiPrompt(exam.title) };
  }

  async template(actor: AuthUser, examId: string) {
    const exam = await this.aiExam(actor, examId);
    const buffer = await buildAiTemplate({ title: exam.title, maxScore: Number(exam.maxScore), options: exam.options });
    return { buffer, fileName: `Mau dap an AI - ${exam.title}.xlsx` };
  }

  /** Đọc file Excel AI trả về hoặc chữ dán vào, kiểm tra và trả bản xem trước. Chưa lưu gì. */
  async parse(actor: AuthUser, examId: string, file: { buffer: Buffer; originalname: string } | undefined, text: string | undefined) {
    await this.aiExam(actor, examId);
    let tables: AiTables;
    if (file) {
      if (!file.originalname.toLowerCase().endsWith('.xlsx')) throw new BadRequestException('Chỉ nhận file .xlsx. Với file khác, hãy copy các bảng rồi dán vào ô bên dưới');
      try {
        tables = await tablesFromWorkbook(file.buffer);
      } catch {
        throw new BadRequestException('Không đọc được file Excel. Hãy mở file bằng Excel, lưu lại dạng .xlsx rồi thử lại, hoặc dán các bảng vào ô bên dưới');
      }
    } else if (text && text.trim()) {
      if (text.length > MAX_TEXT) throw new BadRequestException('Nội dung dán quá dài');
      tables = parseTablesFromText(text);
    } else {
      throw new BadRequestException('Chưa có file hoặc nội dung để đọc');
    }
    if (!tables.info && !tables.structure && !tables.answers) {
      throw new BadRequestException('Không tìm thấy bảng nào. Cần các bảng có dòng tiêu đề: "Mục | Giá trị", "Phần | Loại | Câu từ | …", "Mã đề | Phần | Câu | Đáp án đúng | …"');
    }
    return { tables, result: buildAiAnswer(tables) };
  }

  /** Dựng lại kết quả từ các bảng (không tin kết quả trình duyệt gửi) rồi lưu: thông tin bài, các phần của đề, đáp án mọi mã đề */
  async apply(actor: AuthUser, examId: string, tablesInput: unknown) {
    const exam = await this.aiExam(actor, examId);
    const result: AiAnswerResult = buildAiAnswer(cleanTables(tablesInput));
    if (result.errors.length > 0) throw new BadRequestException(result.errors.slice(0, 8).join('. '));

    const shapeChanges = result.questionCount !== exam.questionCount || result.info.options !== exam.options;
    if (shapeChanges) {
      const graded = await this.prisma.submissionAnswer.count({ where: { submission: { examId } } });
      if (graded > 0) throw new ConflictException('Bài đã có kết quả chấm, không đổi được số câu hoặc bộ lựa chọn. Chỉ nhập đáp án có cùng số câu và bộ lựa chọn hiện tại');
    }
    const saved = await this.keys.replaceAll(actor, examId, {
      keys: result.keys,
      exam: {
        maxScore: result.info.maxScore,
        options: result.info.options,
        questionCount: result.questionCount,
        layoutHint: result.layoutHint,
        structure: result.parts as unknown as Prisma.InputJsonValue,
      },
    });
    return { saved: true, questionCount: result.questionCount, warnings: result.warnings, ...saved };
  }
}
