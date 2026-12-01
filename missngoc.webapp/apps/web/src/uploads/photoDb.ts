/** Kho ảnh chờ tải trong IndexedDB. Lưu byte thay vì Blob: Safari trên iOS từng làm hỏng Blob trong IndexedDB. */
export interface StoredPhoto {
  userId: string;
  examId: string;
  studentId: string;
  studentName: string;
  blob: Blob;
  error?: string;
}

const DB_NAME = 'missngoc';
const STORE = 'pendingPhotos';

type Row = Omit<StoredPhoto, 'blob'> & { id?: number; bytes: ArrayBuffer; type: string };

let opening: Promise<IDBDatabase> | null = null;

function open(): Promise<IDBDatabase> {
  opening ??= new Promise<IDBDatabase>((resolve, reject) => {
    const req = indexedDB.open(DB_NAME, 1);
    req.onupgradeneeded = () => req.result.createObjectStore(STORE, { keyPath: 'id', autoIncrement: true });
    req.onsuccess = () => {
      req.result.onclose = () => (opening = null);
      resolve(req.result);
    };
    req.onerror = () => reject(req.error);
  }).catch((err) => {
    opening = null;
    throw err;
  });
  return opening;
}

/** Chờ giao dịch hoàn tất (đã ghi xong), không chỉ chờ yêu cầu thành công */
async function tx<T>(mode: IDBTransactionMode, run: (s: IDBObjectStore) => IDBRequest<T>): Promise<T> {
  const database = await open();
  return new Promise<T>((resolve, reject) => {
    const t = database.transaction(STORE, mode);
    const req = run(t.objectStore(STORE));
    t.oncomplete = () => resolve(req.result);
    t.onabort = () => reject(t.error);
    t.onerror = () => reject(t.error);
  });
}

async function toRow({ blob, ...rest }: StoredPhoto): Promise<Row> {
  return { ...rest, bytes: await blob.arrayBuffer(), type: blob.type };
}

export async function add(photo: StoredPhoto): Promise<number> {
  const row = await toRow(photo);
  return Number(await tx('readwrite', (s) => s.add(row)));
}

export async function put(photo: StoredPhoto & { id: number }): Promise<void> {
  const row = { ...(await toRow(photo)), id: photo.id };
  await tx('readwrite', (s) => s.put(row));
}

export async function remove(id: number): Promise<void> {
  await tx('readwrite', (s) => s.delete(id));
}

export async function has(id: number): Promise<boolean> {
  return (await tx('readonly', (s) => s.count(id))) > 0;
}

export async function all(): Promise<(StoredPhoto & { id: number })[]> {
  const rows = await tx<Row[]>('readonly', (s) => s.getAll());
  return rows.map(({ bytes, type, ...rest }) => ({ ...rest, id: rest.id!, blob: new Blob([bytes], { type }) }));
}
