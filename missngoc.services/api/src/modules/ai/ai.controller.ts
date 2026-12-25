import { Body, Controller, Get, HttpCode, Post, Put, Query } from '@nestjs/common';
import { ApiBearerAuth, ApiTags } from '@nestjs/swagger';
import { PMS } from '@missngoc/core';
import type { AuthUser } from '../../common/auth-user';
import { CurrentUser, RequirePermissions } from '../../common/decorators';
import { AiService } from './ai.service';
import { AiSettingsUpdateDto, AiUsageQueryDto, ChatRequestDto } from './ai.dto';
import { assistantEngineName } from './assistant-engine';

@ApiTags('ai')
@ApiBearerAuth()
@Controller()
export class AiController {
  constructor(private readonly ai: AiService) {}

  /** Mọi người dùng: nút Trợ lý AI có hiện và dùng được không */
  @Get('assistant/status')
  status() {
    return this.ai.status();
  }

  @Post('assistant/chat')
  @HttpCode(200)
  chat(@CurrentUser() user: AuthUser, @Body() body: ChatRequestDto) {
    return this.ai.chat(user, body.messages);
  }

  @Get('ai/usage')
  @RequirePermissions(PMS.SYS_AD)
  usage(@Query() q: AiUsageQueryDto) {
    return this.ai.usage(q.month);
  }

  @Get('ai/settings')
  @RequirePermissions(PMS.SYS_AD)
  async settings() {
    const s = await this.ai.settings();
    return {
      enabled: s.enabled,
      monthlyBudgetUsd: Number(s.monthlyBudgetUsd),
      // Chỉ cho biết đang dùng engine nào, không bao giờ trả khoá API
      assistantEngine: assistantEngineName(),
      gradingEngine: process.env.GRADING_ENGINE ?? 'mock',
    };
  }

  @Put('ai/settings')
  @RequirePermissions(PMS.SYS_AD)
  async updateSettings(@Body() body: AiSettingsUpdateDto) {
    const s = await this.ai.updateSettings(body);
    return { enabled: s.enabled, monthlyBudgetUsd: Number(s.monthlyBudgetUsd), assistantEngine: assistantEngineName(), gradingEngine: process.env.GRADING_ENGINE ?? 'mock' };
  }

  @Post('ai/test')
  @HttpCode(200)
  @RequirePermissions(PMS.SYS_AD)
  test(@CurrentUser() user: AuthUser) {
    return this.ai.testConnection(user);
  }
}
