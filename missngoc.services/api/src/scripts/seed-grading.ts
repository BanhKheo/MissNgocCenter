/**
 * Dữ liệu mẫu cho trang chấm bài: bài kiểm tra 50 câu của "Lớp 6" (20 câu điền từ + 30 câu trắc nghiệm),
 * và bài làm của học sinh ở đủ các trạng thái (đã chấm, cần duyệt, chờ chấm, lỗi, vắng, chưa có ảnh).
 * Ảnh bài làm là ảnh giả vẽ bằng sharp, đủ để mở trang xem bài. Chạy lại không tạo trùng: bài đã có bài làm thì bỏ qua.
 * Được gọi từ seed-demo.ts.
 */
import { PrismaClient } from '@prisma/client';
import { createHash, randomUUID } from 'crypto';
import { mkdir, writeFile } from 'fs/promises';
import { dirname, join, resolve } from 'path';
import sharp from 'sharp';
import { scoreSubmission, type KeyItem } from '../modules/grading/scoring';

const EXAM_LOP6 = 'Điểm T6 20/11';

// Phần 1 của bài: 20 câu điền từ, mỗi câu có vài cách viết đúng (giống đáp án nhập trên web)
const VOCAB: string[][] = [
  ['decorate', 'Decorate'],
  ['jellied meat', 'Jellied meat', 'jellied-meat', 'jelliedmeat', 'meat jelly', 'Meat jelly', 'aspic', 'Aspic', 'Jellied-meat', 'Jelliedmeat'],
  ['custom', 'Custom'],
  ['peach flower', 'Peach flower', 'peach blossom', 'Peach blossom'],
  ['throw away', 'Throw away', 'throw out', 'Throw out'],
  ['firework', 'Firework', 'fire work', 'Fire work'],
  ['lucky money', 'Lucky money'],
  ['sticky rice cake', 'Sticky rice cake', 'chung cake'],
  ['family reunion', 'Family reunion'],
  ['spring festival', 'Spring festival'],
  ['red envelope', 'Red envelope'],
  ['flower market', 'Flower market'],
  ['lantern', 'Lantern'],
  ['feast', 'Feast'],
  ['tradition', 'Tradition'],
  ['ancestor', 'Ancestor'],
  ['celebrate', 'Celebrate'],
  ['kumquat tree', 'Kumquat tree'],
  ['wish', 'Wish'],
  ['parade', 'Parade'],
];

/** Bộ sinh số giả ngẫu nhiên có hạt giống, để chạy lại cho ra cùng dữ liệu */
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

const hashOf = (s: string) => [...s].reduce((h, c) => (Math.imul(h, 31) + c.charCodeAt(0)) >>> 0, 7);
const escapeXml = (s: string) => s.replace(/[<>&"']/g, (c) => `&#${c.charCodeAt(0)};`);

type Plan = 'GRADED' | 'REVIEW' | 'UPLOADED' | 'FAILED' | 'ABSENT' | 'NO_IMAGE';

/** Vị trí các học sinh không ở trạng thái "đã chấm" trong danh sách lớp, tuỳ sĩ số */
function planFor(j: number, n: number): Plan {
  if (n >= 20) {
    const special: Record<number, Plan> = { 10: 'ABSENT', 17: 'NO_IMAGE', 20: 'REVIEW', 21: 'REVIEW', 33: 'REVIEW', 40: 'FAILED', 44: 'UPLOADED', 45: 'UPLOADED' };
    return special[j] ?? 'GRADED';
  }
  if (n >= 8 && j === 4) return 'ABSENT';
  if (n >= 6 && j === 2) return 'REVIEW';
  if (n >= 6 && j === n - 1) return 'UPLOADED';
  return 'GRADED';
}

/** Viết sai chính tả: đổi chỗ hai chữ liền nhau hoặc bỏ chữ cuối */
function misspell(word: string, r: () => number): string {
  if (word.length < 3) return `${word}x`;
  if (r() < 0.5) {
    const i = 1 + Math.floor(r() * (word.length - 2));
    const swapped = word.slice(0, i) + word[i + 1] + word[i] + word.slice(i + 2);
    if (swapped !== word) return swapped;
  }
  return word.slice(0, -1);
}

/** Ảnh giả của tờ bài làm: tên học sinh, tên bài và các dòng kẻ */
async function sheetImage(title: string, name: string, code: string, page: number): Promise<Buffer> {
  const lines = Array.from({ length: 16 }, (_, i) => `<line x1="40" x2="560" y1="${190 + i * 38}" y2="${190 + i * 38}" stroke="#cbd5e1"/>`).join('');
  const svg =
    `<svg xmlns="http://www.w3.org/2000/svg" width="600" height="840"><rect width="100%" height="100%" fill="#fffdf7"/>` +
    `<text x="40" y="60" font-size="26" font-family="Arial" font-weight="bold">${escapeXml(title)}</text>` +
    `<text x="40" y="110" font-size="22" font-family="Arial">Name: ${escapeXml(name)}</text>` +
    `<text x="40" y="145" font-size="18" font-family="Arial" fill="#475569">${escapeXml(code)} · page ${page}</text>${lines}</svg>`;
  return sharp(Buffer.from(svg)).jpeg({ quality: 70 }).toBuffer();
}

interface ExamLike {
  id: string;
  title: string;
  classId: string;
}

async function seedExamSubmissions(prisma: PrismaClient, exam: ExamLike, key: KeyItem[], reviewerId: string | null, uploadRoot: string): Promise<number> {
  if ((await prisma.submission.count({ where: { examId: exam.id } })) > 0) return 0;
  const enrolled = await prisma.enrollment.findMany({
    where: { classId: exam.classId, leftAt: null },
    include: { student: true },
    orderBy: { student: { studentCode: 'asc' } },
  });
  const seed = hashOf(exam.title + exam.id.slice(0, 4));
  const diffRng = rng(seed);
  // Độ khó từng câu: câu khó thì nhiều học sinh sai, để trang "Thống kê câu sai" có chênh lệch
  const difficulty = new Map(key.map((k) => [k.q, (diffRng() - 0.35) * 0.6]));
  let created = 0;

  for (const [j, en] of enrolled.entries()) {
    const plan = planFor(j, enrolled.length);
    if (plan === 'NO_IMAGE') continue;
    const r = rng(seed + (j + 1) * 977);
    const sub = await prisma.submission.create({
      data: {
        examId: exam.id,
        studentId: en.studentId,
        status: plan === 'GRADED' ? 'GRADED' : plan === 'REVIEW' ? 'NEEDS_REVIEW' : plan,
        studentNameRead: plan === 'ABSENT' ? null : en.student.fullName,
        lastError: plan === 'FAILED' ? 'AI không đọc được ảnh (ảnh bị mờ). Chụp lại rồi bấm Chấm bài mới.' : null,
      },
    });
    created += 1;
    if (plan === 'ABSENT') continue;

    // Ảnh bài làm: có bài 2 trang
    const pages = j % 7 === 3 ? 2 : 1;
    for (let p = 1; p <= pages; p++) {
      const data = await sheetImage(exam.title, en.student.fullName, en.student.studentCode, p);
      const rel = [exam.id, sub.id, `${randomUUID()}.jpg`].join('/');
      const abs = join(uploadRoot, rel);
      await mkdir(dirname(abs), { recursive: true });
      await writeFile(abs, data);
      await prisma.submissionImage.create({
        data: { submissionId: sub.id, filePath: rel, mimeType: 'image/jpeg', sizeBytes: data.length, sha256: createHash('sha256').update(data).digest('hex'), pageNo: p },
      });
    }
    if (plan === 'UPLOADED' || plan === 'FAILED') continue;

    // Bài đã được AI đọc: chữ học sinh viết cho từng câu
    const ability = 0.15 + r() * 0.7;
    const answers = key.map((k) => {
      const p = Math.min(0.97, Math.max(0.04, ability - (difficulty.get(k.q) ?? 0)));
      if (r() < p) return { q: k.q, text: k.kind === 'text' ? k.correct[Math.floor(r() * k.correct.length)] : k.correct[0], blank: false };
      if (r() < 0.12) return { q: k.q, text: null, blank: true };
      if (k.kind === 'text') return { q: k.q, text: misspell(k.correct[0], r), blank: false };
      const others = 'ABCD'.split('').filter((l) => !k.correct.includes(l));
      return { q: k.q, text: others[Math.floor(r() * others.length)], blank: false };
    });

    // Vài câu AI đọc chưa chắc: bài cần duyệt để nguyên, bài đã chấm thì người duyệt đã xác nhận
    const unsure = new Set<number>();
    const wantUnsure = plan === 'REVIEW' ? 2 + Math.floor(r() * 2) : j % 6 === 1 ? 1 + Math.floor(r() * 2) : 0;
    while (unsure.size < wantUnsure) unsure.add(1 + Math.floor(r() * key.length));
    const resolved = plan === 'GRADED' && reviewerId !== null;

    await prisma.submissionAnswer.createMany({
      data: answers.map((a) => ({
        submissionId: sub.id,
        questionNo: a.q,
        detectedChoice: a.text,
        finalChoice: a.text,
        status: a.blank ? ('blank' as const) : unsure.has(a.q) && !a.blank ? ('unclear' as const) : ('clear' as const),
        reviewedById: resolved && unsure.has(a.q) ? reviewerId : null,
        reviewedAt: resolved && unsure.has(a.q) ? new Date() : null,
      })),
    });
    const result = scoreSubmission(
      answers.map((a) => ({ q: a.q, finalChoice: a.text })),
      key,
    );
    const correctQs = result.perQuestion.filter((x) => x.isCorrect).map((x) => x.q);
    await prisma.submissionAnswer.updateMany({ where: { submissionId: sub.id, questionNo: { in: correctQs } }, data: { isCorrect: true } });
    await prisma.submissionAnswer.updateMany({ where: { submissionId: sub.id, questionNo: { notIn: correctQs } }, data: { isCorrect: false } });
    await prisma.result.create({ data: { submissionId: sub.id, correctCount: result.correctCount, score: result.score } });
  }
  return created;
}

/** Bài 50 câu của "Lớp 6" cùng bài làm; rồi thêm bài làm cho các bài 10 câu đã có của các lớp mẫu */
export async function seedGrading(prisma: PrismaClient, teacherIds: Map<string, string>) {
  const uploadRoot = resolve(process.env.UPLOAD_DIR ?? './data/uploads');
  const lop6 = await prisma.class.findUnique({ where: { code: 'LOP6' } });
  if (lop6) {
    const exam =
      (await prisma.exam.findFirst({ where: { classId: lop6.id, title: EXAM_LOP6 } })) ??
      (await prisma.exam.create({
        data: {
          classId: lop6.id,
          title: EXAM_LOP6,
          examDate: new Date(Date.UTC(2026, 10, 20)),
          questionCount: 50,
          options: 'ABCD',
          maxScore: 10,
          layoutHint: 'Phần 1: 20 câu điền từ viết vào dòng kẻ. Phần 2: 30 câu trắc nghiệm, khoanh chữ cái A–D.',
        },
      }));
    const pick = rng(2011);
    const key: KeyItem[] = [
      ...VOCAB.map((correct, i) => ({ q: i + 1, kind: 'text' as const, correct, points: 0.2 })),
      ...Array.from({ length: 30 }, (_, i) => ({ q: 21 + i, kind: 'choice' as const, correct: ['ABCD'[Math.floor(pick() * 4)]], points: 0.2 })),
    ];
    const ak = await prisma.answerKey.upsert({ where: { examId_versionCode: { examId: exam.id, versionCode: '' } }, update: {}, create: { examId: exam.id, versionCode: '' } });
    if ((await prisma.answerKeyItem.count({ where: { answerKeyId: ak.id } })) === 0) {
      await prisma.answerKeyItem.createMany({ data: key.map((k) => ({ answerKeyId: ak.id, questionNo: k.q, kind: k.kind, correct: k.correct, points: k.points })) });
    }
  }

  const exams = await prisma.exam.findMany({
    // Bộ mẫu Starters 3 (ST3) dành cho ảnh thật trong poc-samples nên không thêm bài làm giả
    where: { class: { code: { notIn: ['ST3'] }, NOT: { code: null } }, questionCount: { gt: 0 }, gradingMode: 'AI' },
    include: { class: true, answerKeys: { include: { items: { orderBy: { questionNo: 'asc' } } } } },
  });
  let total = 0;
  let examCount = 0;
  for (const exam of exams) {
    const items = exam.answerKeys[0]?.items;
    if (!items?.length) continue;
    const key: KeyItem[] = items.map((i) => ({ q: i.questionNo, kind: i.kind, correct: i.correct, points: Number(i.points) }));
    const n = await seedExamSubmissions(prisma, exam, key, exam.class.teacherId ?? teacherIds.get('gv.mai') ?? null, uploadRoot);
    if (n > 0) examCount += 1;
    total += n;
  }
  console.log(`Chấm bài mẫu: ${total} bài làm trong ${examCount} bài kiểm tra (bài 50 câu: "${EXAM_LOP6}" của Lớp 6)`);
}
