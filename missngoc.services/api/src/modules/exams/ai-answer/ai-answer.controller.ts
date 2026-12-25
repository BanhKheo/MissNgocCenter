import { Body, Controller, Get, HttpCode, Param, ParseUUIDPipe, Post, UploadedFile, UseInterceptors } from '@nestjs/common';
import { FileInterceptor } from '@nestjs/platform-express';
import { ApiBearerAuth, ApiConsumes, ApiProperty, ApiTags } from '@nestjs/swagger';
import { IsObject } from 'class-validator';
import { PMS } from '@missngoc/core';
import type { AuthUser } from '../../../common/auth-user';
import { CurrentUser, RequirePermissions } from '../../../common/decorators';
import { fileResponse, safeFileName } from '../../../common/files';
import { MAX_IMPORT_BYTES } from '../../imports/workbook';
import { AiAnswerService } from './ai-answer.service';

class AiAnswerApplyRequestDto {
  @ApiProperty({ type: Object, description: 'Ba bảng thô { info, structure, answers } lấy từ kết quả của bước đọc' })
  @IsObject()
  tables: Record<string, unknown>;
}

// Soạn đáp án bằng AI (Gemini, ChatGPT): tải Excel mẫu + prompt, đọc kết quả AI trả về, lưu
@ApiTags('exams')
@ApiBearerAuth()
@Controller('exams/:id/ai-answer')
export class AiAnswerController {
  constructor(private readonly ai: AiAnswerService) {}

  @Get('prompt')
  @RequirePermissions(PMS.EXAM_AD)
  prompt(@CurrentUser() user: AuthUser, @Param('id', ParseUUIDPipe) id: string) {
    return this.ai.prompt(user, id);
  }

  @Get('template')
  @RequirePermissions(PMS.EXAM_AD)
  async template(@CurrentUser() user: AuthUser, @Param('id', ParseUUIDPipe) id: string) {
    const t = await this.ai.template(user, id);
    return fileResponse(t.buffer, safeFileName(t.fileName.replace(/\.xlsx$/i, '')) + '.xlsx');
  }

  /** Đọc file .xlsx (trường "file") hoặc chữ dán vào (trường "text"); chỉ xem trước, chưa lưu */
  @Post('parse')
  @HttpCode(200)
  @RequirePermissions(PMS.EXAM_AD)
  @ApiConsumes('multipart/form-data', 'application/json')
  @UseInterceptors(FileInterceptor('file', { limits: { fileSize: MAX_IMPORT_BYTES } }))
  parse(
    @CurrentUser() user: AuthUser,
    @Param('id', ParseUUIDPipe) id: string,
    @UploadedFile() file: Express.Multer.File | undefined,
    @Body('text') text: string | undefined,
  ) {
    return this.ai.parse(user, id, file, typeof text === 'string' ? text : undefined);
  }

  @Post('apply')
  @HttpCode(200)
  @RequirePermissions(PMS.EXAM_AD)
  apply(@CurrentUser() user: AuthUser, @Param('id', ParseUUIDPipe) id: string, @Body() body: AiAnswerApplyRequestDto) {
    return this.ai.apply(user, id, body.tables);
  }
}
