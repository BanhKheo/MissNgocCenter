import { BadRequestException, Injectable } from '@nestjs/common';
import { Prisma } from '@prisma/client';
import { AccessService } from '../../../common/access/access.service';
import type { AuthUser } from '../../../common/auth-user';
import { paged, skipTake } from '../../../common/pagination';
import { PrismaService } from '../../../prisma/prisma.service';
import { AuditService } from '../../audit/audit.service';
import type { ClassCreateRequestDto, ClassFilterRequestDto, ClassUpdateRequestDto } from '../dto/class.dto';

const classInclude = {
  teacher: { select: { id: true, fullName: true } },
  _count: { select: { enrollments: { where: { leftAt: null } }, exams: { where: { status: 'OPEN' } } } },
} satisfies Prisma.ClassInclude;

type ClassRow = Prisma.ClassGetPayload<{ include: typeof classInclude }>;

function toResponse(c: ClassRow) {
  return {
    id: c.id,
    code: c.code,
    name: c.name,
    level: c.level,
    scheduleDays: c.scheduleDays,
    scheduleStart: c.scheduleStart,
    scheduleEnd: c.scheduleEnd,
    status: c.status,
    startDate: c.startDate,
    endDate: c.endDate,
    teacher: c.teacher,
    studentCount: c._count.enrollments,
    examCount: c._count.exams,
  };
}

/** Thứ hôm nay theo giờ Việt Nam: 1 = thứ 2 ... 7 = chủ nhật, cùng cách đánh số với lịch học của lớp */
function todayWeekday(): number {
  const vn = new Date(Date.now() + 7 * 3600 * 1000);
  return vn.getUTCDay() || 7;
}

function assertScheduleTimes(start?: string | null, end?: string | null) {
  if (start && end && end <= start) throw new BadRequestException('Giờ kết thúc phải sau giờ bắt đầu');
}

/** Mã lớp trùng: báo lỗi dễ hiểu thay vì lỗi cơ sở dữ liệu */
function mapUniqueError(err: unknown): never {
  if (err instanceof Prisma.PrismaClientKnownRequestError && err.code === 'P2002') throw new BadRequestException('Mã lớp đã tồn tại');
  throw err;
}

@Injectable()
export class ClassesService {
  constructor(
    private readonly prisma: PrismaService,
    private readonly access: AccessService,
    private readonly audit: AuditService,
  ) {}

  async list(user: AuthUser, q: ClassFilterRequestDto) {
    const where: Prisma.ClassWhereInput = {
      ...this.access.classWhere(user),
      ...(q.status === 'ALL' ? {} : { status: q.status ?? 'ACTIVE' }),
      ...(q.teacherId ? { teacherId: q.teacherId } : {}),
      ...(q.todayOnly ? { scheduleDays: { has: todayWeekday() } } : {}),
      ...(q.keyword
        ? {
            OR: [
              { name: { contains: q.keyword, mode: 'insensitive' } },
              { code: { contains: q.keyword, mode: 'insensitive' } },
              { teacher: { fullName: { contains: q.keyword, mode: 'insensitive' } } },
            ],
          }
        : {}),
    };
    const [items, total] = await Promise.all([
      this.prisma.class.findMany({ where, include: classInclude, orderBy: [{ status: 'asc' }, { name: 'asc' }], ...skipTake(q) }),
      this.prisma.class.count({ where }),
    ]);
    return paged(items.map(toResponse), total, q);
  }

  async options(user: AuthUser, keyword?: string) {
    const classes = await this.prisma.class.findMany({
      where: {
        ...this.access.classWhere(user),
        status: 'ACTIVE',
        ...(keyword ? { name: { contains: keyword, mode: 'insensitive' } } : {}),
      },
      select: { id: true, name: true },
      orderBy: { name: 'asc' },
    });
    return classes.map((c) => ({ id: c.id, label: c.name }));
  }

  async get(user: AuthUser, id: string) {
    await this.access.assertClass(user, id);
    const c = await this.prisma.class.findUniqueOrThrow({ where: { id }, include: classInclude });
    return toResponse(c);
  }

  async create(actor: AuthUser, dto: ClassCreateRequestDto) {
    await this.ensureTeacher(dto.teacherId);
    assertScheduleTimes(dto.scheduleStart, dto.scheduleEnd);
    const c = await this.prisma.class
      .create({
        data: {
          code: dto.code || null,
          name: dto.name,
          level: dto.level,
          teacherId: dto.teacherId ?? null,
          scheduleDays: dto.scheduleDays ? [...dto.scheduleDays].sort((a, b) => a - b) : [],
          scheduleStart: dto.scheduleStart ?? null,
          scheduleEnd: dto.scheduleEnd ?? null,
          startDate: dto.startDate ? new Date(dto.startDate) : null,
          endDate: dto.endDate ? new Date(dto.endDate) : null,
        },
        include: classInclude,
      })
      .catch(mapUniqueError);
    await this.audit.log({ actorId: actor.id, action: 'class.create', entity: 'class', entityId: c.id, after: dto });
    return toResponse(c);
  }

  async update(actor: AuthUser, id: string, dto: ClassUpdateRequestDto) {
    const before = await this.access.assertClass(actor, id);
    await this.ensureTeacher(dto.teacherId);
    assertScheduleTimes(dto.scheduleStart ?? before.scheduleStart, dto.scheduleEnd ?? before.scheduleEnd);
    const c = await this.prisma.class
      .update({
        where: { id },
        data: {
          code: dto.code === undefined ? undefined : dto.code || null,
          name: dto.name,
          level: dto.level,
          teacherId: dto.teacherId,
          scheduleDays: dto.scheduleDays ? [...dto.scheduleDays].sort((a, b) => a - b) : undefined,
          scheduleStart: dto.scheduleStart,
          scheduleEnd: dto.scheduleEnd,
          status: dto.status,
          startDate: dto.startDate ? new Date(dto.startDate) : undefined,
          endDate: dto.endDate ? new Date(dto.endDate) : undefined,
        },
        include: classInclude,
      })
      .catch(mapUniqueError);
    await this.audit.log({ actorId: actor.id, action: 'class.update', entity: 'class', entityId: id, before, after: dto });
    return toResponse(c);
  }

  private async ensureTeacher(teacherId: string | null | undefined) {
    if (!teacherId) return;
    const t = await this.prisma.user.findUnique({ where: { id: teacherId } });
    if (!t || t.status !== 'ACTIVE') throw new BadRequestException('Giáo viên không tồn tại hoặc đã bị khoá');
  }
}
