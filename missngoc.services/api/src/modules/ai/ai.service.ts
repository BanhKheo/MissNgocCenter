import { BadGatewayException, ForbiddenException, Injectable } from '@nestjs/common';
import type { AuthUser } from '../../common/auth-user';
import { PrismaService } from '../../prisma/prisma.service';
import { AI_FEATURE, AI_FEATURE_LABEL, estimateCostUsd } from './ai-pricing';
import { askAssistant, assistantEngineName, type ChatMessage } from './assistant-engine';

const VN_OFFSET_MS = 7 * 3600 * 1000;
/** Nhà cung cấp hay trả lỗi dạng chuỗi JSON {"error":{"message":...}}: lấy câu báo thật cho dễ đọc */
function readableError(err: unknown): string {
  const raw = (err as Error)?.message ?? String(err);
  try {
    const parsed = JSON.parse(raw) as { error?: { message?: string } };
    if (parsed?.error?.message) return parsed.error.message;
  } catch {
    // không phải JSON
  }
  return raw;
}

const round = (n: number, d = 4) => Math.round(n * 10 ** d) / 10 ** d;

/** Tháng "YYYY-MM" theo giờ Việt Nam và khoảng thời gian [from, to) của tháng đó */
function monthRange(month?: string) {
  const now = new Date(Date.now() + VN_OFFSET_MS);
  const [y, m] = month ? month.split('-').map(Number) : [now.getUTCFullYear(), now.getUTCMonth() + 1];
  return {
    month: `${y}-${String(m).padStart(2, '0')}`,
    from: new Date(Date.UTC(y, m - 1, 1) - VN_OFFSET_MS),
    to: new Date(Date.UTC(y, m, 1) - VN_OFFSET_MS),
  };
}

export interface RecordUsage {
  userId?: string | null;
  feature: string;
  model: string;
  inputTokens?: number;
  outputTokens?: number;
  ok?: boolean;
  error?: string | null;
}

@Injectable()
export class AiService {
  constructor(private readonly prisma: PrismaService) {}

  settings() {
    return this.prisma.aiSettings.upsert({ where: { id: 'default' }, update: {}, create: { id: 'default' } });
  }

  async updateSettings(body: { enabled?: boolean; monthlyBudgetUsd?: number }) {
    await this.settings();
    return this.prisma.aiSettings.update({ where: { id: 'default' }, data: { enabled: body.enabled, monthlyBudgetUsd: body.monthlyBudgetUsd } });
  }

  /** Ghi một lần gọi AI. Không bao giờ làm hỏng việc chính: lỗi ghi chỉ bị bỏ qua. */
  async record(u: RecordUsage): Promise<void> {
    const inputTokens = u.inputTokens ?? 0;
    const outputTokens = u.outputTokens ?? 0;
    try {
      await this.prisma.aiUsage.create({
        data: {
          userId: u.userId ?? null,
          feature: u.feature,
          model: u.model,
          inputTokens,
          outputTokens,
          costUsd: estimateCostUsd(u.model, inputTokens, outputTokens),
          ok: u.ok ?? true,
          error: u.error?.slice(0, 500) ?? null,
        },
      });
    } catch {
      // bỏ qua
    }
  }

  private async spentThisMonth(): Promise<number> {
    const { from, to } = monthRange();
    const sum = await this.prisma.aiUsage.aggregate({ where: { createdAt: { gte: from, lt: to } }, _sum: { costUsd: true } });
    return Number(sum._sum.costUsd ?? 0);
  }

  /** AI tắt hoặc đã chạm ngân sách tháng thì chặn; ngân sách 0 là không giới hạn */
  async assertAvailable(): Promise<void> {
    const s = await this.settings();
    if (!s.enabled) throw new ForbiddenException('Trợ lý AI đang tắt. Quản trị viên bật lại ở mục Trợ lý AI > Cài đặt');
    const budget = Number(s.monthlyBudgetUsd);
    if (budget > 0 && (await this.spentThisMonth()) >= budget) {
      throw new ForbiddenException('Đã chạm ngân sách AI của tháng này, AI tạm dừng đến đầu tháng sau');
    }
  }

  /** Trạng thái cho mọi người dùng: nút Trợ lý AI có hiện và dùng được không */
  async status() {
    const s = await this.settings();
    const budget = Number(s.monthlyBudgetUsd);
    const spent = budget > 0 ? await this.spentThisMonth() : 0;
    return { enabled: s.enabled, paused: s.enabled && budget > 0 && spent >= budget, engine: assistantEngineName() };
  }

  async chat(user: AuthUser, messages: ChatMessage[]) {
    if (messages[messages.length - 1].role !== 'user') throw new ForbiddenException('Tin cuối phải là câu hỏi của người dùng');
    await this.assertAvailable();
    try {
      const reply = await askAssistant(messages);
      await this.record({ userId: user.id, feature: AI_FEATURE.ASSISTANT_CHAT, model: reply.model, inputTokens: reply.inputTokens, outputTokens: reply.outputTokens });
      return { reply: reply.text || 'Trợ lý chưa có câu trả lời, bạn thử hỏi lại nhé.', model: reply.model };
    } catch (err) {
      const message = readableError(err);
      await this.record({ userId: user.id, feature: AI_FEATURE.ASSISTANT_CHAT, model: assistantEngineName(), ok: false, error: message });
      throw new BadGatewayException(`Không gọi được trợ lý AI: ${message.slice(0, 200)}`);
    }
  }

  /** Gọi thử một câu ngắn để biết khoá API và đường truyền còn dùng được */
  async testConnection(user: AuthUser) {
    await this.assertAvailable();
    const engine = assistantEngineName();
    try {
      const reply = await askAssistant([{ role: 'user', content: 'Trả lời đúng một chữ: OK' }]);
      await this.record({ userId: user.id, feature: AI_FEATURE.CONNECTION_TEST, model: reply.model, inputTokens: reply.inputTokens, outputTokens: reply.outputTokens });
      return { ok: true, engine, model: reply.model, mock: reply.model === 'mock' };
    } catch (err) {
      const message = readableError(err);
      await this.record({ userId: user.id, feature: AI_FEATURE.CONNECTION_TEST, model: engine, ok: false, error: message });
      return { ok: false, engine, model: null, mock: false, error: message.slice(0, 300) };
    }
  }

  async usage(monthParam?: string) {
    const { month, from, to } = monthRange(monthParam);
    const [s, rows] = await Promise.all([
      this.settings(),
      this.prisma.aiUsage.findMany({
        where: { createdAt: { gte: from, lt: to } },
        select: { userId: true, feature: true, costUsd: true, ok: true, createdAt: true },
      }),
    ]);
    const userIds = [...new Set(rows.map((r) => r.userId).filter((x): x is string => !!x))];
    const users = await this.prisma.user.findMany({ where: { id: { in: userIds } }, select: { id: true, fullName: true } });
    const nameOf = new Map(users.map((u) => [u.id, u.fullName]));

    const byUser = new Map<string, { userId: string | null; fullName: string; questions: number; calls: number; costUsd: number }>();
    const byFeature = new Map<string, { feature: string; label: string; calls: number; errors: number; costUsd: number }>();
    const byDay = new Map<string, { date: string; calls: number; costUsd: number }>();
    let spent = 0;
    let errors = 0;
    let questions = 0;
    for (const r of rows) {
      const cost = Number(r.costUsd);
      spent += cost;
      if (!r.ok) errors += 1;
      const isChat = r.feature === AI_FEATURE.ASSISTANT_CHAT;
      if (isChat) questions += 1;

      const uKey = r.userId ?? '';
      const u = byUser.get(uKey) ?? { userId: r.userId, fullName: r.userId ? (nameOf.get(r.userId) ?? 'Tài khoản đã xoá') : 'Hệ thống', questions: 0, calls: 0, costUsd: 0 };
      u.calls += 1;
      u.costUsd += cost;
      if (isChat) u.questions += 1;
      byUser.set(uKey, u);

      const f = byFeature.get(r.feature) ?? { feature: r.feature, label: AI_FEATURE_LABEL[r.feature] ?? r.feature, calls: 0, errors: 0, costUsd: 0 };
      f.calls += 1;
      f.costUsd += cost;
      if (!r.ok) f.errors += 1;
      byFeature.set(r.feature, f);

      const day = new Date(r.createdAt.getTime() + VN_OFFSET_MS).toISOString().slice(0, 10);
      const d = byDay.get(day) ?? { date: day, calls: 0, costUsd: 0 };
      d.calls += 1;
      d.costUsd += cost;
      byDay.set(day, d);
    }

    const budget = Number(s.monthlyBudgetUsd);
    return {
      month,
      enabled: s.enabled,
      budgetUsd: budget,
      spentUsd: round(spent),
      percent: budget > 0 ? Math.min(100, Math.round((spent / budget) * 100)) : null,
      paused: s.enabled && budget > 0 && spent >= budget,
      calls: rows.length,
      chatQuestions: questions,
      activeUsers: userIds.length,
      errors,
      byUser: [...byUser.values()].map((u) => ({ ...u, costUsd: round(u.costUsd) })).sort((a, b) => b.costUsd - a.costUsd),
      byFeature: [...byFeature.values()].map((f) => ({ ...f, costUsd: round(f.costUsd) })).sort((a, b) => b.costUsd - a.costUsd),
      byDay: [...byDay.values()].map((d) => ({ ...d, costUsd: round(d.costUsd) })).sort((a, b) => a.date.localeCompare(b.date)),
    };
  }
}
