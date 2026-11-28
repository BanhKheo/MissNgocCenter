import { BadRequestException, ForbiddenException, Injectable, NotFoundException } from '@nestjs/common';
import { Prisma } from '@prisma/client';
import { PMS } from '@missngoc/core';
import type { AuthUser } from '../../common/auth-user';
import { ImageRejectedError, MAX_UPLOAD_BYTES, normalizeImage } from '../../common/images';
import { paged, skipTake } from '../../common/pagination';
import { StorageService } from '../../common/storage/storage.service';
import { PrismaService } from '../../prisma/prisma.service';
import type { FeedbackCreateRequestDto, FeedbackFilterRequestDto, FeedbackStatusName } from './feedback.dto';

const MAX_IMAGES = 5;
const isAdmin = (user: AuthUser) => user.permissions.includes(PMS.SYS_AD);

@Injectable()
export class FeedbackService {
  constructor(
    private readonly prisma: PrismaService,
    private readonly storage: StorageService,
  ) {}

  /** Chấm "có phản hồi mới": quản trị phản hồi sau lần người gửi xem gần nhất */
  private unread(f: { authorId: string; lastReplyAt: Date | null; authorSeenAt: Date | null }, userId: string) {
    return f.authorId === userId && !!f.lastReplyAt && (!f.authorSeenAt || f.authorSeenAt < f.lastReplyAt);
  }

  async list(user: AuthUser, q: FeedbackFilterRequestDto) {
    const kw = q.keyword?.trim();
    const where: Prisma.FeedbackWhereInput = {
      ...(q.scope === 'all' ? {} : { authorId: user.id }),
      ...(q.status ? { status: q.status } : {}),
      ...(q.type ? { type: q.type } : {}),
      ...(kw
        ? {
            OR: [
              { title: { contains: kw, mode: 'insensitive' } },
              { content: { contains: kw, mode: 'insensitive' } },
              { author: { fullName: { contains: kw, mode: 'insensitive' } } },
            ],
          }
        : {}),
    };
    const [rows, total, unreadCount] = await Promise.all([
      this.prisma.feedback.findMany({
        where,
        orderBy: { createdAt: 'desc' },
        ...skipTake(q),
        include: { author: { select: { id: true, fullName: true } }, _count: { select: { images: true, replies: true } } },
      }),
      this.prisma.feedback.count({ where }),
      this.unreadCount(user.id),
    ]);
    const res = paged(
      rows.map((f) => ({
        id: f.id,
        type: f.type,
        title: f.title,
        content: f.content,
        status: f.status,
        author: f.author,
        imageCount: f._count.images,
        replyCount: f._count.replies,
        createdAt: f.createdAt,
        lastReplyAt: f.lastReplyAt,
        unread: this.unread(f, user.id),
      })),
      total,
      q,
    );
    return { ...res, unreadCount };
  }

  /** Số góp ý của chính người dùng đang có phản hồi chưa xem */
  async unreadCount(userId: string): Promise<number> {
    const mine = await this.prisma.feedback.findMany({
      where: { authorId: userId, lastReplyAt: { not: null } },
      select: { lastReplyAt: true, authorSeenAt: true },
    });
    return mine.filter((f) => !f.authorSeenAt || f.authorSeenAt < f.lastReplyAt!).length;
  }

  async get(user: AuthUser, id: string) {
    const f = await this.prisma.feedback.findUnique({
      where: { id },
      include: {
        author: { select: { id: true, fullName: true } },
        images: { orderBy: { createdAt: 'asc' }, select: { id: true } },
        replies: { orderBy: { createdAt: 'asc' }, include: { author: { select: { id: true, fullName: true } } } },
      },
    });
    if (!f) throw new NotFoundException('Không tìm thấy góp ý');
    // Người gửi mở xem thì coi như đã đọc phản hồi
    if (f.authorId === user.id && f.lastReplyAt && (!f.authorSeenAt || f.authorSeenAt < f.lastReplyAt)) {
      await this.prisma.feedback.update({ where: { id }, data: { authorSeenAt: new Date() }, select: { id: true } });
    }
    return {
      id: f.id,
      type: f.type,
      title: f.title,
      content: f.content,
      status: f.status,
      author: f.author,
      createdAt: f.createdAt,
      lastReplyAt: f.lastReplyAt,
      canReply: f.authorId === user.id || isAdmin(user),
      images: f.images,
      replies: f.replies.map((r) => ({ id: r.id, content: r.content, createdAt: r.createdAt, author: r.author, fromAuthor: r.authorId === f.authorId })),
    };
  }

  async create(user: AuthUser, body: FeedbackCreateRequestDto) {
    const f = await this.prisma.feedback.create({
      data: { authorId: user.id, type: body.type, title: body.title, content: body.content, authorSeenAt: new Date() },
    });
    return { id: f.id };
  }

  async reply(user: AuthUser, id: string, content: string) {
    const f = await this.prisma.feedback.findUnique({ where: { id }, select: { authorId: true, status: true } });
    if (!f) throw new NotFoundException('Không tìm thấy góp ý');
    const admin = isAdmin(user);
    if (f.authorId !== user.id && !admin) throw new ForbiddenException('Chỉ người gửi và quản trị viên được phản hồi');
    const now = new Date();
    await this.prisma.$transaction([
      this.prisma.feedbackReply.create({ data: { feedbackId: id, authorId: user.id, content } }),
      this.prisma.feedback.update({
        where: { id },
        // Quản trị phản hồi thì người gửi nhận chấm "phản hồi mới", bài mới gửi chuyển sang đang xử lý
        data: admin && f.authorId !== user.id ? { lastReplyAt: now, status: f.status === 'NEW' ? 'IN_PROGRESS' : undefined } : { authorSeenAt: now },
      }),
    ]);
    return this.get(user, id);
  }

  async setStatus(user: AuthUser, id: string, status: FeedbackStatusName) {
    const f = await this.prisma.feedback.findUnique({ where: { id }, select: { id: true } });
    if (!f) throw new NotFoundException('Không tìm thấy góp ý');
    await this.prisma.feedback.update({ where: { id }, data: { status, lastReplyAt: new Date() } });
    return this.get(user, id);
  }

  async addImage(user: AuthUser, id: string, file: Express.Multer.File | undefined) {
    if (!file) throw new BadRequestException('Chưa có ảnh');
    if (file.size > MAX_UPLOAD_BYTES) throw new BadRequestException('Ảnh quá lớn, tối đa 15 MB');
    const f = await this.prisma.feedback.findUnique({ where: { id }, include: { _count: { select: { images: true } } } });
    if (!f) throw new NotFoundException('Không tìm thấy góp ý');
    if (f.authorId !== user.id && !isAdmin(user)) throw new ForbiddenException('Chỉ người gửi được thêm ảnh');
    if (f._count.images >= MAX_IMAGES) throw new BadRequestException(`Mỗi góp ý tối đa ${MAX_IMAGES} ảnh`);
    let image;
    try {
      image = await normalizeImage(file.buffer);
    } catch (err) {
      if (err instanceof ImageRejectedError) throw new BadRequestException(err.message);
      throw err;
    }
    const filePath = await this.storage.saveImage('feedback', id, image.data);
    const row = await this.prisma.feedbackImage.create({ data: { feedbackId: id, filePath, mimeType: image.mimeType, sizeBytes: image.data.length } });
    return { id: row.id };
  }

  async readImage(imageId: string) {
    const img = await this.prisma.feedbackImage.findUnique({ where: { id: imageId } });
    if (!img) throw new NotFoundException('Không tìm thấy ảnh');
    return { stream: this.storage.stream(img.filePath), mimeType: img.mimeType, size: img.sizeBytes };
  }
}
