/**
 * Dữ liệu mẫu cho mục "Góp ý & báo lỗi" và "Trợ lý AI" (lượt dùng, chi phí).
 * Tên và nội dung hư cấu. Chạy lại không tạo trùng: đã có dữ liệu thì bỏ qua. Được gọi từ seed-demo.ts.
 */
import { PrismaClient } from '@prisma/client';
import { mkdir, writeFile } from 'fs/promises';
import { dirname, join, resolve } from 'path';
import sharp from 'sharp';
import { estimateCostUsd } from '../modules/ai/ai-pricing';

function rng(seed: number) {
  let a = seed >>> 0;
  return () => {
    a = (a + 0x6d2b79f5) >>> 0;
    let t = a;
    t = Math.imul(t ^ (t >>> 15), t | 1);
    t ^= t + Math.imul(t ^ (t >>> 7), t | 61);
    return ((t ^ (t >>> 14)) >>> 0) / 4294967296;
  };
}

/** Thời điểm theo giờ Việt Nam */
const vn = (y: number, m: number, d: number, h = 9, min = 0) => new Date(Date.UTC(y, m - 1, d, h - 7, min));

type Item = {
  by: string;
  type: 'BUG' | 'SUGGESTION';
  title: string;
  content: string;
  status: 'NEW' | 'IN_PROGRESS' | 'DONE' | 'REJECTED';
  at: Date;
  reply?: { text: string; at: Date };
  /** true: người gửi chưa xem phản hồi (hiện chấm xanh) */
  unread?: boolean;
  image?: boolean;
};

const FEEDBACKS: Item[] = [
  {
    by: 'gv.hung',
    type: 'BUG',
    title: 'Hệ thống không nhận một số định dạng ảnh và lỗi khi chấm ảnh chụp ngang',
    content:
      'Có hai vấn đề khi dùng chức năng chấm bài bằng ảnh: Một số định dạng ảnh bị server từ chối khi tải lên. Em mong hệ thống hỗ trợ đa dạng định dạng phổ biến (ảnh chụp từ iPhone). Ảnh chụp ngang đôi khi bị đọc lệch dòng nên điểm sai.',
    status: 'DONE',
    at: vn(2026, 11, 17, 13, 40),
    reply: { text: 'Đã xử lý: hệ thống tự xoay ảnh theo hướng chụp và nén lại trước khi chấm. Ảnh HEIC hãy chụp bằng nút "Chụp bài" trên web để tự chuyển sang JPEG.', at: vn(2026, 11, 17, 19, 0) },
    unread: true,
  },
  {
    by: 'gv.mai',
    type: 'SUGGESTION',
    title: 'Thêm nút Sửa cho bài kiểm tra (hệ số, ngày kiểm tra)',
    content:
      'Hiện ở danh sách bài kiểm tra, giáo viên chỉ có nút mở bài, chưa có chức năng chỉnh sửa. Khi nhập nhầm hệ số hoặc ngày kiểm tra, giáo viên phải xoá bài rồi tạo lại và mất hết điểm.',
    status: 'DONE',
    at: vn(2026, 11, 10, 15, 15),
    reply: { text: 'Đã thêm nút Sửa trong trang bài kiểm tra (Cài đặt > Sửa thông tin bài). Điểm đã chấm vẫn được giữ.', at: vn(2026, 11, 10, 20, 34) },
    unread: true,
    image: true,
  },
  {
    by: 'gv.vinh',
    type: 'SUGGESTION',
    title: 'Đề xuất lược bỏ các nút bấm và tính năng thừa ở màn hình Chấm bài / Đáp án',
    content:
      '- Ở màn hình quản lý điểm: lược bỏ nút "Ngân hàng câu hỏi" và các phần chấm điểm thủ công, vì quy trình hiện tại đã được giải quyết hoàn toàn thông qua thao tác chấm bằng ảnh.\n- Màn hình Đáp án: gộp các nút nhập thành một nhóm cho gọn.',
    status: 'DONE',
    at: vn(2026, 11, 2, 19, 25),
    reply: { text: 'Cảm ơn góp ý. Đã gọn lại giao diện, các nút nhập đáp án nay nằm chung một hàng trên tab Đáp án.', at: vn(2026, 11, 3, 11, 22) },
    image: true,
  },
  {
    by: 'gv.ha',
    type: 'BUG',
    title: 'Không tạo được buổi học vào ngày lễ',
    content: 'Lớp Kids K02 nghỉ lễ nhưng em muốn dạy bù vào Chủ nhật. Khi thêm buổi học vào ngày đó hệ thống báo trùng với buổi đã có.',
    status: 'IN_PROGRESS',
    at: vn(2026, 11, 24, 8, 30),
    reply: { text: 'Đã ghi nhận. Em gửi giúp anh mã lớp và ngày cụ thể để anh kiểm tra nhé.', at: vn(2026, 11, 24, 10, 5) },
    unread: true,
  },
  {
    by: 'gv.hung',
    type: 'SUGGESTION',
    title: 'Cho phép xuất điểm danh của lớp ra Excel',
    content: 'Cuối tháng em cần gửi bảng điểm danh cho phụ huynh. Mong có nút xuất Excel ở tab Lịch học hoặc sổ điểm.',
    status: 'NEW',
    at: vn(2026, 11, 26, 16, 45),
  },
  {
    by: 'gv.mai',
    type: 'BUG',
    title: 'Tìm học sinh không gõ dấu vẫn ra kết quả',
    content: 'Khi gõ "nguyen" thì ra cả những bạn tên Nguyễn lẫn Nguyên. Có cần phân biệt không?',
    status: 'REJECTED',
    at: vn(2026, 11, 5, 9, 10),
    reply: { text: 'Đây là chủ ý: tìm không dấu để gõ nhanh trên điện thoại. Hệ thống sẽ xếp tên khớp chính xác lên trước.', at: vn(2026, 11, 5, 14, 20) },
  },
];

async function shotImage(title: string): Promise<Buffer> {
  const svg =
    `<svg xmlns="http://www.w3.org/2000/svg" width="720" height="420"><rect width="100%" height="100%" fill="#f8fafc"/>` +
    `<rect x="0" y="0" width="720" height="48" fill="#1d4ed8"/><text x="20" y="31" font-size="20" fill="#fff" font-family="Arial">Ms Ngoc</text>` +
    `<text x="30" y="110" font-size="22" font-weight="bold" font-family="Arial">${title.replace(/[<>&"']/g, '')}</text>` +
    `<rect x="30" y="140" width="660" height="40" rx="8" fill="#fff" stroke="#cbd5e1"/><rect x="30" y="200" width="660" height="40" rx="8" fill="#fff" stroke="#cbd5e1"/>` +
    `<rect x="30" y="260" width="200" height="40" rx="8" fill="#2563eb"/><circle cx="660" cy="350" r="26" fill="#dc2626"/></svg>`;
  return sharp(Buffer.from(svg)).jpeg({ quality: 70 }).toBuffer();
}

async function seedFeedback(prisma: PrismaClient, userId: Map<string, string>, adminId: string) {
  if ((await prisma.feedback.count()) > 0) return 0;
  const uploadRoot = resolve(process.env.UPLOAD_DIR ?? './data/uploads');
  for (const f of FEEDBACKS) {
    const authorId = userId.get(f.by);
    if (!authorId) continue;
    const row = await prisma.feedback.create({
      data: {
        authorId,
        type: f.type,
        title: f.title,
        content: f.content,
        status: f.status,
        createdAt: f.at,
        lastReplyAt: f.reply?.at ?? null,
        // Chưa xem phản hồi: authorSeenAt trước lần phản hồi; đã xem: sau lần phản hồi
        authorSeenAt: f.reply ? (f.unread ? null : new Date(f.reply.at.getTime() + 3600_000)) : f.at,
        replies: f.reply ? { create: { authorId: adminId, content: f.reply.text, createdAt: f.reply.at } } : undefined,
      },
    });
    if (f.image) {
      const data = await shotImage(f.title.slice(0, 40));
      const rel = ['feedback', row.id, `${row.id}.jpg`].join('/');
      const abs = join(uploadRoot, rel);
      await mkdir(dirname(abs), { recursive: true });
      await writeFile(abs, data);
      await prisma.feedbackImage.create({ data: { feedbackId: row.id, filePath: rel, mimeType: 'image/jpeg', sizeBytes: data.length } });
    }
  }
  return FEEDBACKS.length;
}

/** Lượt gọi AI của tháng 10 và tháng 11/2026: chủ yếu đọc phiếu, vài câu hỏi trợ lý, một ít lỗi */
async function seedAiUsage(prisma: PrismaClient, userId: Map<string, string>, adminId: string) {
  if ((await prisma.aiUsage.count()) > 0) return 0;
  const people = [...userId.values(), adminId];
  const r = rng(42);
  const rows: {
    userId: string | null;
    feature: string;
    model: string;
    inputTokens: number;
    outputTokens: number;
    costUsd: number;
    ok: boolean;
    error: string | null;
    createdAt: Date;
  }[] = [];
  const push = (feature: string, model: string, inTok: number, outTok: number, at: Date, uid: string | null, ok = true, error: string | null = null) =>
    rows.push({ userId: uid, feature, model, inputTokens: ok ? inTok : 0, outputTokens: ok ? outTok : 0, costUsd: ok ? estimateCostUsd(model, inTok, outTok) : 0, ok, error, createdAt: at });

  const MODEL = 'claude-sonnet-5-5';
  for (const [month, days, perDay] of [
    [10, 31, 11],
    [11, 27, 7],
  ] as const) {
    for (let d = 1; d <= days; d++) {
      const dow = new Date(Date.UTC(2026, month - 1, d)).getUTCDay();
      const weekend = dow === 0 || dow === 6;
      // Chấm bài tập trung ngày cuối tuần và các buổi kiểm tra
      const n = Math.round(perDay * (weekend ? 1.6 : 0.7) * (0.5 + r()));
      for (let i = 0; i < n; i++) {
        const uid = people[Math.floor(r() * people.length)];
        const bad = r() < 0.05;
        push('grade_sheet', MODEL, 1800 + Math.floor(r() * 900), 500 + Math.floor(r() * 300), vn(2026, month, d, 8 + Math.floor(r() * 13), Math.floor(r() * 60)), uid, !bad, bad ? 'Ảnh quá mờ, AI không đọc được' : null);
      }
      if (r() < 0.35) push('assistant_chat', 'claude-haiku-5-5', 900 + Math.floor(r() * 500), 250 + Math.floor(r() * 250), vn(2026, month, d, 9 + Math.floor(r() * 10), Math.floor(r() * 60)), people[Math.floor(r() * people.length)]);
    }
    push('connection_test', 'claude-haiku-5-5', 30, 5, vn(2026, month, 3, 10), adminId);
  }
  await prisma.aiUsage.createMany({ data: rows });
  await prisma.aiSettings.upsert({ where: { id: 'default' }, update: {}, create: { id: 'default', enabled: true, monthlyBudgetUsd: 5 } });
  return rows.length;
}

export async function seedSupport(prisma: PrismaClient, teacherIds: Map<string, string>) {
  const admin = await prisma.user.findFirst({ where: { role: { name: 'ADMIN' } }, orderBy: { createdAt: 'asc' } });
  if (!admin) {
    console.log('Bỏ qua dữ liệu góp ý và AI: chưa có tài khoản Admin');
    return;
  }
  const feedbacks = await seedFeedback(prisma, teacherIds, admin.id);
  const usages = await seedAiUsage(prisma, teacherIds, admin.id);
  console.log(`Hỗ trợ mẫu: ${feedbacks} góp ý, ${usages} lượt gọi AI`);
}
