import { AxiosError, AxiosHeaders, type AxiosResponse } from 'axios';
import { beforeEach, describe, expect, it, vi } from 'vitest';

// Hàng chờ giữ trạng thái trong module: nạp lại module = tải lại trang. IndexedDB vẫn còn như trên trình duyệt thật.
async function openPage(userId: string | null) {
  vi.resetModules();
  const client = await import('../api/client');
  const { store, loggedIn } = await import('../store');
  const queue = await import('./photoQueue');
  const db = await import('./photoDb');
  if (userId) {
    const profile = { id: userId, username: userId, fullName: userId, role: 'STAFF', permissions: [], mustChangePassword: false };
    store.dispatch(loggedIn({ accessToken: 't', profile }));
  }
  const upload = vi.spyOn(client, 'upload').mockResolvedValue({});
  return { ...queue, db, upload, store };
}

const photo = (userId = 'u1', studentId = 's1') => ({ userId, examId: 'e1', studentId, studentName: 'An', blob: new Blob(['anh']) });

const serverError = (status: number, message = 'lỗi') =>
  new AxiosError('x', 'ERR', undefined, undefined, { status, data: { message }, headers: {}, config: { headers: new AxiosHeaders() }, statusText: '' } as AxiosResponse);

describe('hàng chờ ảnh bài làm', () => {
  beforeEach(async () => {
    vi.restoreAllMocks();
    const { db } = await openPage(null);
    for (const p of await db.all()) await db.remove(p.id);
  });

  it('ảnh còn sau khi tải lại trang và tải lên đúng một lần', async () => {
    await (await openPage('u1')).enqueuePhoto(photo());

    const page = await openPage('u1');
    await page.flushPhotos();
    await page.flushPhotos();
    expect(page.upload).toHaveBeenCalledTimes(1);
    expect(page.upload.mock.calls[0][0]).toBe('/exams/e1/submissions/s1/images');
    expect(await page.db.all()).toHaveLength(0);
  });

  it('hai lượt tải chạy cùng lúc không gửi trùng ảnh', async () => {
    const page = await openPage('u1');
    await page.enqueuePhoto(photo());
    await Promise.all([page.flushPhotos(), page.flushPhotos()]);
    expect(page.upload).toHaveBeenCalledTimes(1);
  });

  it('người khác đăng nhập trên cùng máy không tải hộ ảnh', async () => {
    await (await openPage('u1')).enqueuePhoto(photo('u1'));

    const other = await openPage('u2');
    await other.flushPhotos();
    expect(other.upload).not.toHaveBeenCalled();
    expect(await other.db.all()).toHaveLength(1);
  });

  it.each([401, 408, 429, 502, 503, 504])('lỗi %i: giữ ảnh để thử lại', async (status) => {
    const page = await openPage('u1');
    await page.enqueuePhoto(photo());
    page.upload.mockRejectedValueOnce(serverError(status));
    await page.flushPhotos();
    expect((await page.db.all())[0].error).toBeUndefined();

    await page.flushPhotos();
    expect(page.upload).toHaveBeenCalledTimes(2);
    expect(await page.db.all()).toHaveLength(0);
  });

  it('máy chủ từ chối: giữ ảnh kèm lỗi, không tự thử lại, ảnh sau vẫn được tải', async () => {
    const page = await openPage('u1');
    await page.enqueuePhoto(photo('u1', 's1'));
    await page.enqueuePhoto(photo('u1', 's2'));
    page.upload.mockRejectedValueOnce(serverError(400, 'Bài đã lưu trữ'));
    await page.flushPhotos();
    await page.flushPhotos();

    expect(page.upload).toHaveBeenCalledTimes(2);
    const left = await page.db.all();
    expect(left.map((p) => [p.studentId, p.error])).toEqual([['s1', 'Bài đã lưu trữ']]);
  });

  it('ảnh đã tới máy chủ từ lần trước thì coi như xong', async () => {
    const page = await openPage('u1');
    await page.enqueuePhoto(photo());
    page.upload.mockRejectedValueOnce(serverError(409, 'Ảnh này đã tải lên cho học sinh này'));
    await page.flushPhotos();
    expect(await page.db.all()).toHaveLength(0);
  });

  it('trình duyệt không cho lưu: ảnh vẫn nằm trong bộ nhớ và tải được', async () => {
    const page = await openPage('u1');
    vi.spyOn(page.db, 'add').mockRejectedValue(new Error('không cho lưu'));
    await page.enqueuePhoto(photo());
    await page.flushPhotos();
    expect(page.upload).toHaveBeenCalledTimes(1);
  });
});
