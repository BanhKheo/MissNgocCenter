import { screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import * as client from '../../api/client';
import type { AnswerKeyGrid, ExamRow } from '../../api/types';
import { renderApp } from '../../test/render';
import { AnswerKeyPanel } from './AnswerKeyPanel';

const exam = { id: 'e1', title: 'Unit 1', questionCount: 2, options: 'ABCD', maxScore: 10 } as ExamRow;
const key = (versionCode: string, ...letters: string[]) =>
  ({ versionCode, items: letters.map((l, i) => ({ q: i + 1, kind: 'choice', correct: [l], points: 5 })) }) as AnswerKeyGrid;

const cellButton = (question: number, letter: string) => screen.getByRole('button', { name: `Câu ${question}, đáp án ${letter}` });
const isChosen = (question: number, letter: string) => /ant-btn-(primary|color-primary)/.test(cellButton(question, letter).className);

async function pickVersion(user: ReturnType<typeof userEvent.setup>, label: string) {
  await user.click(screen.getByRole('combobox', { name: 'Mã đề' }));
  await user.click(await screen.findByTitle(label));
}

const panel = (...keys: AnswerKeyGrid[]) => <AnswerKeyPanel exam={exam} keys={keys} canEdit onSaved={() => undefined} />;

describe('AnswerKeyPanel', () => {
  beforeEach(() => void vi.restoreAllMocks());

  it('giữ đáp án đã điền khi gõ mã đề mới sau đó', async () => {
    const user = userEvent.setup();
    renderApp(panel(key('101', 'C', 'D')));
    await pickVersion(user, '+ Thêm mã đề mới');
    await user.click(cellButton(1, 'A'));
    await user.click(cellButton(2, 'B'));
    await user.type(screen.getByPlaceholderText('Ví dụ 101'), '102');

    expect(isChosen(1, 'A')).toBe(true);
    expect(isChosen(2, 'B')).toBe(true);
  });

  it('mã đề mới lưu đúng mã và đáp án', async () => {
    const put = vi.spyOn(client, 'put').mockResolvedValue({ rescored: 0, needRegrade: 0 });
    const user = userEvent.setup();
    renderApp(panel(key('101', 'C', 'D')));
    await pickVersion(user, '+ Thêm mã đề mới');
    await user.click(cellButton(1, 'A'));
    await user.click(cellButton(2, 'B'));
    await user.type(screen.getByPlaceholderText('Ví dụ 101'), '102');
    await user.click(screen.getByRole('button', { name: /Lưu đáp án/ }));

    await waitFor(() => expect(put).toHaveBeenCalledTimes(1));
    const [url, body] = put.mock.calls[0];
    expect(url).toBe('/exams/e1/answer-keys/102');
    expect((body as { items: { correct: string[] }[] }).items.map((i) => i.correct)).toEqual([['A'], ['B']]);
  });

  it('không cho mã đề mới ghi đè mã đã có', async () => {
    const put = vi.spyOn(client, 'put').mockResolvedValue({ rescored: 0, needRegrade: 0 });
    const user = userEvent.setup();
    renderApp(panel(key('101', 'C', 'D')));
    await pickVersion(user, '+ Thêm mã đề mới');
    await user.click(cellButton(1, 'A'));
    await user.click(cellButton(2, 'B'));
    await user.type(screen.getByPlaceholderText('Ví dụ 101'), '101');
    await user.click(screen.getByRole('button', { name: /Lưu đáp án/ }));

    expect(await screen.findByText(/Mã đề 101 đã có/)).toBeTruthy();
    expect(put).not.toHaveBeenCalled();
  });

  it('đổi sang mã đề khác vẫn nạp đúng đáp án của mã đó', async () => {
    const user = userEvent.setup();
    renderApp(panel(key('101', 'C', 'D'), key('102', 'A', 'B')));
    expect(isChosen(1, 'C')).toBe(true);
    await pickVersion(user, 'Mã đề 102');
    await waitFor(() => expect(isChosen(1, 'A')).toBe(true));
    expect(isChosen(2, 'B')).toBe(true);
  });

  it('đang sửa dở thì hỏi trước khi đổi mã đề', async () => {
    const user = userEvent.setup();
    renderApp(panel(key('101', 'C', 'D'), key('102', 'A', 'B')));
    await user.click(cellButton(1, 'B'));
    await pickVersion(user, 'Mã đề 102');
    expect(await screen.findByText(/Nếu đổi mã đề bây giờ/)).toBeTruthy();
    await user.click(screen.getByRole('button', { name: 'Ở lại' }));
    expect(isChosen(1, 'B')).toBe(true);
  });
});
