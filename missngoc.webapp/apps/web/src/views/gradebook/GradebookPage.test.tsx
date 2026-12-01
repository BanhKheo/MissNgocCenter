import { screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { PMS } from '@missngoc/core';
import * as client from '../../api/client';
import { queryClient } from '../../api/queryClient';
import { loginAs, renderApp } from '../../test/render';
import { GradebookPage } from './GradebookPage';

const color = { fill: '#fff', font: '#000' };
const column = (key: string, kind: string, title: string, extra = {}) => ({ key, kind, title, width: 10, header: color, ...extra });
const row = (key: string, name: string, cells = {}) => ({ key, studentId: key, inClass: true, cells: { fullName: { value: name }, ...cells } });

const gradebook = {
  title: 'Sổ điểm',
  subtitle: '',
  columns: [
    column('fullName', 'fullName', 'Họ tên'),
    column('att:b1', 'attendance', '01/09', { sessionId: 'b1' }),
    column('score:m', 'score', 'Miệng', { examId: 'm', gradingMode: 'MANUAL', maxScore: 10, weight: 1 }),
    column('score:a', 'score', 'Unit 1', { examId: 'a', gradingMode: 'AI', maxScore: 10, weight: 1 }),
  ],
  rows: [
    row('an', 'An', { 'att:b1': { value: 'X' }, 'score:a': { value: 8, submissionId: 'sub1' } }),
    row('binh', 'Bình', { 'att:b1': { value: null } }),
  ],
  attendanceCodes: [
    { code: 'X', label: 'Có mặt', present: true },
    { code: 'P', label: 'Vắng có phép', present: false },
  ],
  homeworkCodes: [],
  lowScore: { below: 5, ...color },
};

const cell = (name: string) => screen.findByRole('button', { name });
const AN_ATT = 'An · 01/09: X';
/** Chờ hộp nhập mở và đã nhận focus */
async function openDialog(name: string) {
  const dialog = await screen.findByRole('dialog', { name });
  await waitFor(() => expect(dialog.contains(document.activeElement)).toBe(true));
}
const open = () =>
  renderApp(<GradebookPage />, [{ path: '/exams/:id/review/:sub', element: <p>Trang duyệt</p> }, { path: '/classes/:id', element: <p>Trang lớp</p> }], { path: '/classes/:id/gradebook', at: '/classes/c1/gradebook' });

describe('Sổ điểm bằng bàn phím', () => {
  beforeEach(() => {
    vi.restoreAllMocks();
    queryClient.clear();
    vi.spyOn(client, 'get').mockImplementation(async (url) => {
      if (url === '/classes/c1/gradebook') return structuredClone(gradebook) as never;
      return (url === '/classes/c1' ? { id: 'c1', name: 'Lớp A' } : []) as never;
    });
    loginAs([PMS.ATT_USER]);
  });

  it('chỉ một ô nằm trong thứ tự Tab, phím mũi tên sang ô khác', async () => {
    const user = userEvent.setup();
    open();
    const first = await cell(AN_ATT);
    expect(document.querySelectorAll('[data-gb][tabindex="0"]')).toHaveLength(1);
    first.focus();

    await user.keyboard('{ArrowDown}');
    expect(document.activeElement).toBe(await cell('Bình · 01/09: chưa có'));
    await user.keyboard('{ArrowRight}');
    expect(document.activeElement).toBe(await cell('Bình · Miệng: chưa có'));
    await user.keyboard('{ArrowRight}'); // Bình chưa có bài Unit 1: không có ô để sang
    expect(document.activeElement).toBe(await cell('Bình · Miệng: chưa có'));
    expect(document.querySelectorAll('[data-gb][tabindex="0"]')).toHaveLength(1);
  });

  it('Enter mở hộp chọn, Esc đóng và trả focus về ô', async () => {
    const user = userEvent.setup();
    const put = vi.spyOn(client, 'put').mockResolvedValue({});
    open();
    (await cell(AN_ATT)).focus();
    await user.keyboard('{Enter}');
    await openDialog('An · 01/09');

    await user.keyboard('{Escape}');
    await waitFor(async () => expect(document.activeElement).toBe(await cell(AN_ATT)));
    expect(put).not.toHaveBeenCalled();
  });

  it('chọn mã bằng bàn phím thì lưu một lần, hộp đóng hẳn và focus về ô', async () => {
    const user = userEvent.setup();
    const put = vi.spyOn(client, 'put').mockResolvedValue({});
    open();
    (await cell(AN_ATT)).focus();
    await user.keyboard('{Enter}');
    await openDialog('An · 01/09');
    await user.keyboard('{Tab}{Enter}');

    await waitFor(() => expect(put).toHaveBeenCalledTimes(1));
    expect(put).toHaveBeenCalledWith('/class-sessions/b1/attendance', { items: [{ studentId: 'an', status: 'P' }] });
    await waitFor(() => expect((document.activeElement as HTMLElement).dataset).toMatchObject({ row: 'an', col: 'att:b1' }));
    expect(document.querySelector('[aria-expanded="true"][data-gb]')).toBeNull();
  });

  it('nhập điểm tay rồi Enter để lưu', async () => {
    const user = userEvent.setup();
    const put = vi.spyOn(client, 'put').mockResolvedValue({});
    open();
    (await cell('Bình · Miệng: chưa có')).focus();
    await user.keyboard('{Enter}');
    await openDialog('Bình · Miệng');
    await user.keyboard('7{Enter}');
    await waitFor(() => expect(put).toHaveBeenCalledWith('/exams/m/scores/binh', { score: 7, absent: undefined }));
    expect(put).toHaveBeenCalledTimes(1);
  });

  it('ô AI đã chấm mở trang duyệt bằng Enter', async () => {
    const user = userEvent.setup();
    open();
    (await cell('An · Unit 1: 8')).focus();
    await user.keyboard('{Enter}');
    expect(await screen.findByText('Trang duyệt')).toBeTruthy();
  });

  it('không có quyền sửa thì ô điểm danh không bấm được', async () => {
    loginAs([PMS.RPT_USER]);
    open();
    await cell('An · Unit 1: 8');
    expect(screen.queryByRole('button', { name: AN_ATT })).toBeNull();
  });
});
