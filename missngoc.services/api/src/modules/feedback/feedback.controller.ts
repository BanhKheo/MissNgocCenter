import { Body, Controller, Get, HttpCode, Param, ParseUUIDPipe, Patch, Post, Query, StreamableFile, UploadedFile, UseInterceptors } from '@nestjs/common';
import { FileInterceptor } from '@nestjs/platform-express';
import { ApiBearerAuth, ApiConsumes, ApiTags } from '@nestjs/swagger';
import { PMS } from '@missngoc/core';
import type { AuthUser } from '../../common/auth-user';
import { CurrentUser, RequirePermissions } from '../../common/decorators';
import { MAX_UPLOAD_BYTES } from '../../common/images';
import { FeedbackCreateRequestDto, FeedbackFilterRequestDto, FeedbackReplyRequestDto, FeedbackStatusRequestDto } from './feedback.dto';
import { FeedbackService } from './feedback.service';

// Mọi nhân sự đã đăng nhập đều gửi và xem được góp ý; chỉ quản trị hệ thống (SYS.AD) đổi trạng thái
@ApiTags('feedback')
@ApiBearerAuth()
@Controller()
export class FeedbackController {
  constructor(private readonly feedback: FeedbackService) {}

  @Get('feedback')
  list(@CurrentUser() user: AuthUser, @Query() q: FeedbackFilterRequestDto) {
    return this.feedback.list(user, q);
  }

  @Get('feedback/unread-count')
  async unread(@CurrentUser() user: AuthUser) {
    return { count: await this.feedback.unreadCount(user.id) };
  }

  @Get('feedback/:id')
  get(@CurrentUser() user: AuthUser, @Param('id', ParseUUIDPipe) id: string) {
    return this.feedback.get(user, id);
  }

  @Post('feedback')
  create(@CurrentUser() user: AuthUser, @Body() body: FeedbackCreateRequestDto) {
    return this.feedback.create(user, body);
  }

  @Post('feedback/:id/replies')
  reply(@CurrentUser() user: AuthUser, @Param('id', ParseUUIDPipe) id: string, @Body() body: FeedbackReplyRequestDto) {
    return this.feedback.reply(user, id, body.content);
  }

  @Patch('feedback/:id/status')
  @RequirePermissions(PMS.SYS_AD)
  setStatus(@CurrentUser() user: AuthUser, @Param('id', ParseUUIDPipe) id: string, @Body() body: FeedbackStatusRequestDto) {
    return this.feedback.setStatus(user, id, body.status);
  }

  @Post('feedback/:id/images')
  @ApiConsumes('multipart/form-data')
  @UseInterceptors(FileInterceptor('file', { limits: { fileSize: MAX_UPLOAD_BYTES } }))
  addImage(@CurrentUser() user: AuthUser, @Param('id', ParseUUIDPipe) id: string, @UploadedFile() file: Express.Multer.File | undefined) {
    return this.feedback.addImage(user, id, file);
  }

  @Get('feedback-images/:id/file')
  @HttpCode(200)
  async image(@Param('id', ParseUUIDPipe) id: string) {
    const img = await this.feedback.readImage(id);
    return new StreamableFile(img.stream, { type: img.mimeType, length: img.size, disposition: 'inline' });
  }
}
