import Anthropic from '@anthropic-ai/sdk';
import { GoogleGenAI } from '@google/genai';

export interface ChatMessage {
  role: 'user' | 'assistant';
  content: string;
}

export interface ChatReply {
  text: string;
  model: string;
  inputTokens: number;
  outputTokens: number;
}

export type AssistantEngineName = 'claude' | 'gemini' | 'mock';

const SYSTEM_PROMPT = `Bạn là Trợ lý AI của hệ thống quản lý trung tâm tiếng Anh "Ms Ngoc". Trả lời bằng tiếng Việt, ngắn gọn, đúng việc, nói từng bước khi hướng dẫn thao tác.
Những gì hệ thống làm được:
- Quản lý lớp học: tạo lớp (mã lớp, giáo viên, lịch học theo thứ và giờ), thêm học sinh hoặc nhập từ Excel, tab Lịch học tạo các buổi học theo lịch, mở từng buổi để điểm danh và đánh dấu làm bài tập về nhà.
- Bài kiểm tra: tạo bài, nhập đáp án (trắc nghiệm hoặc điền từ, mỗi câu điền từ có thể có nhiều cách viết đúng), chụp hoặc tải ảnh bài làm, bấm "Chấm bài mới" để AI đọc phiếu và chấm, duyệt các câu AI đọc chưa chắc, xem thống kê câu sai, xuất bảng điểm Excel.
- Sổ điểm của lớp: điểm danh, bài tập, điểm các bài kiểm tra và điểm trung bình theo hệ số loại bài.
- Quản lý nhân sự, vai trò và quyền; nhật ký thao tác; mẫu bảng điểm (chỉ quản trị).
- Góp ý & báo lỗi: gửi lỗi hoặc đề xuất cho quản trị hệ thống, kèm ảnh minh hoạ.
Nếu câu hỏi nằm ngoài hệ thống hoặc bạn không chắc, hãy nói rõ là không chắc và gợi ý hỏi quản trị viên. Không bịa tính năng không có. Không yêu cầu người dùng gửi mật khẩu.`;

/** Chọn engine theo ASSISTANT_ENGINE; không đặt thì dùng khoá API nào đang có (Claude trước, rồi Gemini), không có thì mock */
export function assistantEngineName(): AssistantEngineName {
  const forced = process.env.ASSISTANT_ENGINE?.trim().toLowerCase();
  if (forced === 'claude' || forced === 'gemini' || forced === 'mock') return forced;
  if (process.env.ANTHROPIC_API_KEY?.trim()) return 'claude';
  if (process.env.GEMINI_API_KEY?.trim()) return 'gemini';
  return 'mock';
}

/** Nhiều khoá ngăn bằng dấu phẩy thì lấy khoá đầu */
const firstKey = (v: string | undefined) => v?.split(',')[0]?.trim() ?? '';

export async function askAssistant(messages: ChatMessage[], engine: AssistantEngineName = assistantEngineName()): Promise<ChatReply> {
  if (engine === 'claude') {
    const apiKey = firstKey(process.env.ANTHROPIC_API_KEY);
    if (!apiKey) throw new Error('Thiếu ANTHROPIC_API_KEY');
    const model = process.env.ASSISTANT_MODEL ?? 'claude-haiku-5-5';
    const res = await new Anthropic({ apiKey }).messages.create({ model, max_tokens: 1024, system: SYSTEM_PROMPT, messages });
    const text = res.content
      .map((b) => (b.type === 'text' ? b.text : ''))
      .join('')
      .trim();
    return { text, model: res.model, inputTokens: res.usage.input_tokens, outputTokens: res.usage.output_tokens };
  }
  if (engine === 'gemini') {
    const apiKey = firstKey(process.env.GEMINI_API_KEY);
    if (!apiKey) throw new Error('Thiếu GEMINI_API_KEY');
    const model = process.env.ASSISTANT_MODEL ?? process.env.GEMINI_MODEL ?? 'gemini-3.8-flash';
    const res = await new GoogleGenAI({ apiKey }).models.generateContent({
      model,
      contents: messages.map((m) => ({ role: m.role === 'assistant' ? 'model' : 'user', parts: [{ text: m.content }] })),
      config: { systemInstruction: SYSTEM_PROMPT, maxOutputTokens: 1024 },
    });
    return {
      text: (res.text ?? '').trim(),
      model,
      inputTokens: res.usageMetadata?.promptTokenCount ?? 0,
      outputTokens: res.usageMetadata?.candidatesTokenCount ?? 0,
    };
  }
  const last = messages[messages.length - 1]?.content ?? '';
  return {
    text: `(Chế độ thử, chưa nối AI thật) Bạn hỏi: "${last.slice(0, 200)}". Để trợ lý trả lời thật, quản trị viên điền ANTHROPIC_API_KEY hoặc GEMINI_API_KEY vào .env của API.`,
    model: 'mock',
    inputTokens: 0,
    outputTokens: 0,
  };
}
