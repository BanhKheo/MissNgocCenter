import axe from 'axe-core';
import type { ReactElement } from 'react';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { screen } from '@testing-library/react';
import { PMS } from '@missngoc/core';
import * as client from '../api/client';
import { queryClient } from '../api/queryClient';
import type { AnswerKeyGrid, ExamRow } from '../api/types';
import { GradebookSettingsPage } from '../views/admin/GradebookSettingsPage';
import { ChangePasswordPage } from '../views/auth/ChangePasswordPage';
import { LoginPage } from '../views/auth/LoginPage';
import { ClassListPage } from '../views/classes/ClassListPage';
import { AnswerKeyPanel } from '../views/exams/AnswerKeyPanel';
import { loginAs, renderApp } from './render';

/** Lỗi trợ năng WCAG A và AA. Không kiểm tra màu: jsdom không vẽ nên không đo được tương phản */
async function violations(element: ReactElement, ready: () => Promise<unknown>) {
  const { container } = renderApp(element);
  await ready();
  const res = await axe.run(container, { runOnly: ['wcag2a', 'wcag2aa', 'wcag21aa'], rules: { 'color-contrast': { enabled: false } } });
  return res.violations.map((v) => `${v.id}: ${v.nodes.map((n) => n.html.slice(0, 120)).join(' | ')}`);
}

const color = { fill: '#DCE6F7', font: '#14205A' };
const template = {
  title: 'Sổ điểm',
  header: color,
  sessionHeader: color,
  homeworkHeader: color,
  scoreHeader: color,
  scoreColumnFill: '#FFFFFF',
  lowScore: { below: 5, ...color },
  highlightLowAverage: true,
  averageDecimals: 1,
  showStudentCode: true,
  attendanceCodes: [{ code: 'P', label: 'Có mặt', present: true, ...color }],
  homeworkCodes: [{ code: 'D', label: 'Đủ', ...color }],
};
const category = { id: 'k', name: 'Giữa kỳ', weight: 2, headerFill: '#DCE6F7', headerFont: '#14205A', sortOrder: 1, examCount: 2 };

describe('trợ năng (axe)', () => {
  beforeEach(() => {
    vi.restoreAllMocks();
    queryClient.clear();
    vi.spyOn(client, 'get').mockImplementation((async (url: string) => {
      if (url === '/gradebook-template') return template;
      if (url === '/assessment-categories') return [category];
      if (url === '/classes') return { items: [], total: 0 };
      return [];
    }) as typeof client.get);
  });

  it('Đăng nhập', async () => {
    expect(await violations(<LoginPage />, () => screen.findByLabelText('Mật khẩu'))).toEqual([]);
  });

  it('Đổi mật khẩu', async () => {
    loginAs([]);
    expect(await violations(<ChangePasswordPage />, () => screen.findByRole('heading', { level: 1 }))).toEqual([]);
  });

  it('Danh sách lớp: các ô lọc có tên', async () => {
    loginAs([PMS.CLS_AD]);
    expect(await violations(<ClassListPage />, () => screen.findByLabelText('Lọc theo trạng thái'))).toEqual([]);
  });

  it('Cài đặt sổ điểm: ô trong bảng và công tắc có tên', async () => {
    loginAs([PMS.SYS_AD]);
    expect(await violations(<GradebookSettingsPage />, () => screen.findByLabelText('Hiện cột mã học sinh'))).toEqual([]);
  });

  it('Đáp án: mỗi ô nói rõ câu nào', async () => {
    const exam = { id: 'e1', title: 'Unit 1', questionCount: 2, options: 'ABCD', maxScore: 10 } as ExamRow;
    const keys = [
      {
        versionCode: '',
        items: [
          { q: 1, kind: 'choice', correct: ['B'], points: 5 },
          { q: 2, kind: 'text', correct: ['twice'], points: 5 },
        ],
      },
    ] as AnswerKeyGrid[];
    const found = await violations(<AnswerKeyPanel exam={exam} keys={keys} canEdit onSaved={() => undefined} />, () => screen.findByLabelText('Câu 2, đáp án đúng'));
    expect(found).toEqual([]);
    expect(screen.getByRole('button', { name: 'Câu 1, đáp án B' }).getAttribute('aria-pressed')).toBe('true');
  });
});
