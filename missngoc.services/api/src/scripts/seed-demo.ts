/**
 * Dữ liệu mẫu để chạy thử: lớp "Starters 3", 5 học sinh khớp bộ ảnh poc-samples/datasets/starters3,
 * bài kiểm tra 10 câu A–D với đáp án B B C D A B C D A B. Chạy lại nhiều lần không tạo trùng.
 *   npm run db:demo
 */
import { PrismaClient } from '@prisma/client';
import { ROLE_NAME } from '@missngoc/core';
import { hashPassword } from '../modules/auth/password';
import { loadEnv } from './load-env';
import { seedGrading } from './seed-grading';
import { seedSupport } from './seed-support';

const CLASS_NAME = 'Starters 3';
const EXAM_TITLE = 'Starters 3 – Unit test';
const KEY = ['B', 'B', 'C', 'D', 'A', 'B', 'C', 'D', 'A', 'B'];
// Tên hư cấu, trùng tên viết trên 5 ảnh mẫu
const STUDENTS = [
  { code: 'S3-01', name: 'Nguyễn Minh Anh' },
  { code: 'S3-02', name: 'Trần Gia Bảo' },
  { code: 'S3-03', name: 'Lê Khánh Linh' },
  { code: 'S3-04', name: 'Phạm Quốc Huy' },
  { code: 'S3-05', name: 'Võ Ngọc Hân' },
];

// ───────── Dữ liệu trung tâm mẫu: nhiều lớp, giáo viên, học sinh, bài kiểm tra ─────────
// Toàn bộ là tên hư cấu. Tài khoản giáo viên chỉ để chạy thử trên máy dev, mật khẩu in ở cuối lệnh.
const DEMO_PASSWORD = 'Demo@12345';
const TEACHERS = [
  { username: 'gv.hung', fullName: 'Nguyễn Văn Hùng' },
  { username: 'gv.mai', fullName: 'Lê Thị Mai' },
  { username: 'gv.vinh', fullName: 'Phạm Quang Vinh' },
  { username: 'gv.ha', fullName: 'Hoàng Thu Hà' },
];
// Thứ học: 1 = thứ 2 ... 7 = chủ nhật
const CENTER_CLASSES = [
  { code: 'IE22', name: 'IELTS 2.2', level: 'IELTS', teacher: 'gv.hung', days: [6, 7], start: '19:30', end: '21:00', students: 12, status: 'ACTIVE' as const, exams: ['Điểm T7 14/11', 'Điểm CN 22/11'] },
  { code: 'KIDS-06', name: 'Kids 06', level: 'Kids', teacher: 'gv.mai', days: [2, 4], start: '19:30', end: '21:00', students: 6, status: 'ACTIVE' as const, exams: ['Điểm T3 17/11', 'Điểm T5 19/11'] },
  { code: 'CAMBRIDGE', name: 'Cambridge', level: 'Cambridge', teacher: 'gv.vinh', days: [2, 4], start: '18:00', end: '19:30', students: 7, status: 'ACTIVE' as const, exams: ['Điểm T3 10/11', 'Điểm T5 19/11'] },
  { code: 'KIDS-05', name: 'Kids 05', level: 'Kids', teacher: 'gv.mai', days: [2, 4], start: '18:00', end: '19:30', students: 10, status: 'ACTIVE' as const, exams: ['Điểm T3 17/11'] },
  { code: 'KIDS-K04', name: 'Kids K04', level: 'Kids', teacher: 'gv.hung', days: [6, 7], start: '18:00', end: '19:30', students: 7, status: 'ACTIVE' as const, exams: ['Điểm T7 21/11'] },
  { code: 'KIDS-K03', name: 'Kids K03', level: 'Kids', teacher: 'gv.hung', days: [2, 4], start: '18:00', end: '19:30', students: 1, status: 'ARCHIVED' as const, exams: [] as string[] },
  { code: 'KIDS-K02', name: 'Kids K02', level: 'Kids', teacher: 'gv.ha', days: [6, 7], start: '18:00', end: '19:30', students: 2, status: 'ARCHIVED' as const, exams: [] as string[] },
  // Lớp có bài kiểm tra 50 câu và đủ trạng thái chấm bài, xem seed-grading.ts (đặt cuối để mã học sinh các lớp trên không đổi)
  { code: 'LOP6', name: 'Lớp 6', level: 'Kids', teacher: 'gv.mai', days: [5], start: '18:00', end: '19:30', students: 49, status: 'ACTIVE' as const, exams: [] as string[] },
];

const HO = ['Nguyễn', 'Trần', 'Lê', 'Phạm', 'Hoàng', 'Vũ', 'Đặng', 'Bùi', 'Đỗ', 'Ngô', 'Dương', 'Lý'];
const DEM = ['Minh', 'Gia', 'Ngọc', 'Khánh', 'Bảo', 'Thanh', 'Quốc', 'Thu', 'Hải', 'Anh', 'Tuấn', 'Mai'];
const TEN = ['Anh', 'Bảo', 'Chi', 'Dũng', 'Hân', 'Huy', 'Khoa', 'Linh', 'Nam', 'Phúc', 'Quân', 'Trang', 'Vy', 'Yến', 'An', 'Đạt'];
// Cứ 48 học sinh thì bộ tên lặp lại, nên dịch từng cột để học sinh sau không trùng tên học sinh trước
const fakeName = (i: number) => {
  const k = Math.floor(i / 48);
  return `${HO[(i + k * 5) % HO.length]} ${DEM[(i * 5 + 3 + k * 7) % DEM.length]} ${TEN[(i * 7 + 1 + k * 3) % TEN.length]}`;
};

/** "Điểm T3 17/11" → ngày 17/11 của năm 2026 */
function examDateFromTitle(title: string): Date {
  const m = title.match(/(\d{1,2})\/(\d{1,2})$/);
  return m ? new Date(Date.UTC(2026, Number(m[2]) - 1, Number(m[1]))) : new Date();
}

async function seedCenter(prisma: PrismaClient) {
  const teacherRole = await prisma.role.findUnique({ where: { name: ROLE_NAME.Teacher } });
  if (!teacherRole) throw new Error('Chưa có vai trò TEACHER. Chạy trước: npm run db:setup');
  const passwordHash = await hashPassword(DEMO_PASSWORD);
  const teacherIds = new Map<string, string>();
  for (const t of TEACHERS) {
    const u = await prisma.user.upsert({
      where: { username: t.username },
      update: { fullName: t.fullName },
      create: { username: t.username, fullName: t.fullName, passwordHash, roleId: teacherRole.id, mustChangePassword: true },
    });
    teacherIds.set(t.username, u.id);
  }

  let studentNo = 0;
  let studentTotal = 0;
  let examTotal = 0;
  let sessionTotal = 0;
  for (const c of CENTER_CLASSES) {
    const data = {
      name: c.name,
      level: c.level,
      teacherId: teacherIds.get(c.teacher),
      scheduleDays: c.days,
      scheduleStart: c.start,
      scheduleEnd: c.end,
      status: c.status,
      startDate: new Date(Date.UTC(2026, 8, 1)),
    };
    const cls = await prisma.class.upsert({ where: { code: c.code }, update: data, create: { code: c.code, ...data } });

    for (let i = 0; i < c.students; i++) {
      studentNo += 1;
      const code = `DM${String(studentNo).padStart(3, '0')}`;
      const student = await prisma.student.upsert({
        where: { studentCode: code },
        update: { fullName: fakeName(studentNo) },
        create: { studentCode: code, fullName: fakeName(studentNo) },
      });
      const enrolled = await prisma.enrollment.findFirst({ where: { classId: cls.id, studentId: student.id, leftAt: null } });
      if (!enrolled) await prisma.enrollment.create({ data: { classId: cls.id, studentId: student.id } });
      studentTotal += 1;
    }

    for (const title of c.exams) {
      const exam =
        (await prisma.exam.findFirst({ where: { classId: cls.id, title } })) ??
        (await prisma.exam.create({
          data: { classId: cls.id, title, examDate: examDateFromTitle(title), questionCount: KEY.length, options: 'ABCD', maxScore: 10 },
        }));
      const key = await prisma.answerKey.upsert({
        where: { examId_versionCode: { examId: exam.id, versionCode: '' } },
        update: {},
        create: { examId: exam.id, versionCode: '' },
      });
      await prisma.answerKeyItem.deleteMany({ where: { answerKeyId: key.id } });
      await prisma.answerKeyItem.createMany({ data: KEY.map((correct, i) => ({ answerKeyId: key.id, questionNo: i + 1, correct: [correct], points: 1 })) });
      examTotal += 1;
    }

    // Buổi học theo lịch từ đầu khoá đến cuối năm; buổi đã qua có điểm danh và bài tập
    if (c.status === 'ACTIVE') {
      const dates: Date[] = [];
      for (let d = new Date(Date.UTC(2026, 8, 1)); d <= new Date(Date.UTC(2026, 11, 31)); d = new Date(d.getTime() + 86400000)) {
        if (c.days.includes(d.getUTCDay() || 7)) dates.push(d);
      }
      await prisma.classSession.createMany({ data: dates.map((date) => ({ classId: cls.id, date })), skipDuplicates: true });
      const sessions = await prisma.classSession.findMany({ where: { classId: cls.id }, orderBy: { date: 'asc' } });
      const enrolled = await prisma.enrollment.findMany({ where: { classId: cls.id, leftAt: null }, orderBy: { joinedAt: 'asc' } });
      const todayVn = new Date(Date.now() + 7 * 3600 * 1000).toISOString().slice(0, 10);
      const rows = sessions
        .filter((ses) => ses.date.toISOString().slice(0, 10) < todayVn)
        .flatMap((ses, si) =>
          enrolled.map((en, ei) => {
            const n = (ei * 7 + si * 3) % 10;
            return { sessionId: ses.id, studentId: en.studentId, status: n === 0 ? 'K' : n === 1 ? 'P' : 'O', homework: (ei + si) % 6 === 0 ? 'ND' : 'D' };
          }),
        );
      await prisma.attendance.createMany({ data: rows, skipDuplicates: true });
      sessionTotal += sessions.length;
    }
  }

  // Lớp Starters 3 của bộ mẫu ban đầu cũng có mã lớp, giáo viên và lịch học (thứ 4 + thứ 6)
  await prisma.class.updateMany({
    where: { name: CLASS_NAME, code: null },
    data: { code: 'ST3', teacherId: teacherIds.get('gv.mai'), scheduleDays: [3, 5], scheduleStart: '19:30', scheduleEnd: '21:00' },
  });

  await seedGrading(prisma, teacherIds);
  await seedSupport(prisma, teacherIds);

  console.log(`Trung tâm mẫu: ${CENTER_CLASSES.length} lớp, ${studentTotal} học sinh, ${examTotal} bài kiểm tra, ${sessionTotal} buổi học, ${TEACHERS.length} giáo viên`);
  console.log(`Giáo viên đăng nhập thử: ${TEACHERS.map((t) => t.username).join(', ')} · mật khẩu ${DEMO_PASSWORD} (phải đổi ở lần đầu)`);
}

async function main() {
  loadEnv();
  const prisma = new PrismaClient();
  try {
    const cls =
      (await prisma.class.findFirst({ where: { name: CLASS_NAME, status: 'ACTIVE' } })) ??
      (await prisma.class.create({ data: { name: CLASS_NAME, level: 'Starters' } }));

    for (const s of STUDENTS) {
      const student = await prisma.student.upsert({
        where: { studentCode: s.code },
        update: { fullName: s.name },
        create: { studentCode: s.code, fullName: s.name },
      });
      const enrolled = await prisma.enrollment.findFirst({ where: { classId: cls.id, studentId: student.id, leftAt: null } });
      if (!enrolled) await prisma.enrollment.create({ data: { classId: cls.id, studentId: student.id } });
    }

    const exam =
      (await prisma.exam.findFirst({ where: { classId: cls.id, title: EXAM_TITLE } })) ??
      (await prisma.exam.create({
        data: {
          classId: cls.id,
          title: EXAM_TITLE,
          examDate: new Date(),
          questionCount: KEY.length,
          options: 'ABCD',
          maxScore: 10,
          layoutHint: "Đề có câu hỏi in sẵn A/B/C/D. Học sinh viết chữ cái trong bảng 'Your answers:' cuối trang, mỗi ô có số câu rồi tới chữ học sinh viết.",
        },
      }));

    const key = await prisma.answerKey.upsert({
      where: { examId_versionCode: { examId: exam.id, versionCode: '' } },
      update: {},
      create: { examId: exam.id, versionCode: '' },
    });
    await prisma.answerKeyItem.deleteMany({ where: { answerKeyId: key.id } });
    await prisma.answerKeyItem.createMany({
      data: KEY.map((correct, i) => ({ answerKeyId: key.id, questionNo: i + 1, correct: [correct], points: 1 })),
    });

    console.log(`Lớp "${CLASS_NAME}": ${STUDENTS.length} học sinh · bài "${EXAM_TITLE}" · đáp án ${KEY.join('')}`);
    await seedCenter(prisma);
  } finally {
    await prisma.$disconnect();
  }
}

main().catch((err) => {
  console.error(err);
  process.exit(1);
});
