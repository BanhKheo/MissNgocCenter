import { useEffect, useMemo, useSyncExternalStore } from 'react';
import { errorMessage, isRetryable, upload } from '../api/client';
import { qk } from '../api/queries';
import { queryClient } from '../api/queryClient';
import { store } from '../store';
import * as db from './photoDb';

/**
 * Hàng chờ ảnh bài làm khi mạng chập chờn (FR-CAP-09).
 * Ảnh lưu trong IndexedDB nên không mất khi tải lại trang, đóng trình duyệt hay sang trang khác; chạy được trên HTTP.
 * Mỗi ảnh gắn với người chụp: người khác đăng nhập trên cùng máy không thấy và không tải hộ.
 */
export interface QueuedPhoto extends db.StoredPhoto {
  /** Số âm: chỉ nằm trong bộ nhớ vì trình duyệt không cho lưu (chế độ riêng tư, hết dung lượng) */
  id: number;
}

let photos: readonly QueuedPhoto[] = [];
let loaded: Promise<void> | null = null;
let running = false;
let memorySeq = 0;
const listeners = new Set<() => void>();

function set(next: readonly QueuedPhoto[]) {
  photos = next;
  listeners.forEach((l) => l());
}

const subscribe = (l: () => void) => {
  listeners.add(l);
  return () => void listeners.delete(l);
};
const snapshot = () => photos;

function load(): Promise<void> {
  loaded ??= db
    .all()
    .then((stored) => set([...stored, ...photos.filter((p) => !stored.some((s) => s.id === p.id))]))
    .catch(() => undefined); // không mở được IndexedDB: chỉ dùng bộ nhớ
  return loaded;
}

export async function enqueuePhoto(photo: db.StoredPhoto): Promise<void> {
  let id: number;
  try {
    id = await db.add(photo);
  } catch {
    memorySeq -= 1;
    id = memorySeq;
  }
  set([...photos, { ...photo, id }]);
}

export async function discardPhoto(id: number): Promise<void> {
  if (id > 0) await db.remove(id).catch(() => undefined);
  set(photos.filter((p) => p.id !== id));
}

async function setError(item: QueuedPhoto, error: string | undefined) {
  set(photos.map((p) => (p.id === item.id ? { ...p, error } : p)));
  if (item.id > 0) await db.put({ ...item, error }).catch(() => undefined);
}

const currentUser = () => store.getState().app.profile?.id;

/** Tải lần lượt các ảnh đang chờ của người đang đăng nhập. `retryErrors`: thử lại cả ảnh bị máy chủ từ chối */
export async function flushPhotos(retryErrors = false): Promise<void> {
  if (running) return; // lượt trước chưa xong: không gửi trùng ảnh
  running = true;
  try {
    await load();
    const userId = currentUser();
    for (const item of photos.filter((p) => p.userId === userId && (retryErrors || !p.error))) {
      if (currentUser() !== userId) return; // đã đăng xuất hoặc đổi người giữa chừng
      // Tab khác đã tải xong ảnh này
      if (item.id > 0 && !(await db.has(item.id).catch(() => true))) {
        set(photos.filter((p) => p.id !== item.id));
        continue;
      }
      try {
        await upload(`/exams/${item.examId}/submissions/${item.studentId}/images`, item.blob, 'bai.jpg');
      } catch (err) {
        if (isRetryable(err)) return; // vẫn mất mạng, máy chủ đang khởi động lại hoặc hết phiên: lần sau thử tiếp
        const text = errorMessage(err);
        // Lần trước ảnh đã tới máy chủ nhưng mất mạng trước khi nhận trả lời: coi như xong
        if (!text.includes('đã tải lên cho học sinh này')) {
          await setError(item, text);
          continue;
        }
      }
      await discardPhoto(item.id);
      void queryClient.invalidateQueries({ queryKey: qk.submissions(item.examId) });
      void queryClient.invalidateQueries({ queryKey: ['submissions'] });
      void queryClient.invalidateQueries({ queryKey: ['exams'] });
    }
  } finally {
    running = false;
  }
}

/** Ảnh đang chờ của người đang đăng nhập */
export function usePhotoQueue(userId: string | undefined): QueuedPhoto[] {
  const all = useSyncExternalStore(subscribe, snapshot);
  return useMemo(() => all.filter((p) => p.userId === userId), [all, userId]);
}

/** Chạy trong khung chung của app: ảnh chờ tự tải ở mọi trang, kể cả sau khi mở lại app */
export function usePhotoUploader(userId: string | undefined) {
  const mine = usePhotoQueue(userId);
  const waiting = mine.some((p) => !p.error);
  const atRisk = mine.some((p) => p.id < 0);

  useEffect(() => {
    if (userId) void flushPhotos();
  }, [userId]);

  useEffect(() => {
    if (!waiting) return;
    const timer = window.setInterval(() => void flushPhotos(), 5000);
    const onOnline = () => void flushPhotos();
    window.addEventListener('online', onOnline);
    return () => {
      window.clearInterval(timer);
      window.removeEventListener('online', onOnline);
    };
  }, [waiting]);

  // Ảnh chỉ nằm trong bộ nhớ thì đóng trang là mất: hỏi lại
  useEffect(() => {
    if (!atRisk) return;
    const warn = (e: BeforeUnloadEvent) => {
      e.preventDefault();
      e.returnValue = '';
    };
    window.addEventListener('beforeunload', warn);
    return () => window.removeEventListener('beforeunload', warn);
  }, [atRisk]);
}
