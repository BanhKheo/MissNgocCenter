import imageCompression from 'browser-image-compression';
// Mã của luồng nén ảnh: lấy từ chính máy chủ. Mặc định thư viện tải từ cdn.jsdelivr.net, không hợp với mạng LAN
import workerLibUrl from 'browser-image-compression/dist/browser-image-compression.js?url';

export interface PreparedImage {
  blob: Blob;
  previewUrl: string;
  warnings: string[];
}

/**
 * Nén ảnh trên điện thoại trước khi tải (FR-CAP-06): tự xoay theo EXIF, cạnh dài khoảng 2.400 px,
 * còn khoảng 300–600 KB, luôn ra JPEG (kể cả ảnh HEIC của iPhone).
 */
export async function prepareImage(file: File): Promise<PreparedImage> {
  const blob = await imageCompression(file, {
    maxWidthOrHeight: 2400,
    maxSizeMB: 0.6,
    initialQuality: 0.85,
    fileType: 'image/jpeg',
    useWebWorker: true,
    libURL: new URL(workerLibUrl, location.origin).href,
  });
  const warnings = await checkQuality(blob).catch(() => []);
  return { blob, previewUrl: URL.createObjectURL(blob), warnings };
}

/** Vùng cắt theo tỉ lệ ảnh (0–1), tính từ góc trên bên trái */
export interface CropRect {
  x: number;
  y: number;
  w: number;
  h: number;
}

export const FULL_CROP: CropRect = { x: 0, y: 0, w: 1, h: 1 };

/** Cắt ảnh theo khung người dùng chọn. Khung gần như cả ảnh thì giữ nguyên, không nén lại lần nữa */
export async function cropImage(blob: Blob, r: CropRect): Promise<Blob> {
  if (r.w > 0.98 && r.h > 0.98) return blob;
  const bitmap = await createImageBitmap(blob);
  const sx = Math.round(r.x * bitmap.width);
  const sy = Math.round(r.y * bitmap.height);
  const sw = Math.max(1, Math.round(r.w * bitmap.width));
  const sh = Math.max(1, Math.round(r.h * bitmap.height));
  const canvas = document.createElement('canvas');
  canvas.width = sw;
  canvas.height = sh;
  canvas.getContext('2d')?.drawImage(bitmap, sx, sy, sw, sh, 0, 0, sw, sh);
  bitmap.close();
  return new Promise((resolve, reject) =>
    canvas.toBlob((b) => (b ? resolve(b) : reject(new Error('Không cắt được ảnh'))), 'image/jpeg', 0.9),
  );
}

/** Cảnh báo ảnh quá tối hoặc có thể bị mờ: đo độ sáng trung bình và độ nét (phương sai Laplacian) */
async function checkQuality(blob: Blob): Promise<string[]> {
  const bitmap = await createImageBitmap(blob);
  const width = 400;
  const height = Math.max(1, Math.round((bitmap.height / bitmap.width) * width));
  const canvas = document.createElement('canvas');
  canvas.width = width;
  canvas.height = height;
  const ctx = canvas.getContext('2d', { willReadFrequently: true });
  if (!ctx) return [];
  ctx.drawImage(bitmap, 0, 0, width, height);
  bitmap.close();
  const { data } = ctx.getImageData(0, 0, width, height);

  const gray = new Float32Array(width * height);
  let sum = 0;
  for (let i = 0, p = 0; i < data.length; i += 4, p++) {
    const g = 0.299 * data[i] + 0.587 * data[i + 1] + 0.114 * data[i + 2];
    gray[p] = g;
    sum += g;
  }
  const mean = sum / gray.length;

  let lapSum = 0;
  let lapSq = 0;
  let n = 0;
  for (let y = 1; y < height - 1; y++) {
    for (let x = 1; x < width - 1; x++) {
      const i = y * width + x;
      const lap = gray[i - width] + gray[i + width] + gray[i - 1] + gray[i + 1] - 4 * gray[i];
      lapSum += lap;
      lapSq += lap * lap;
      n++;
    }
  }
  const variance = lapSq / n - (lapSum / n) ** 2;

  const warnings: string[] = [];
  if (mean < 80) warnings.push('Ảnh hơi tối. Bật thêm đèn hoặc ra chỗ sáng hơn rồi chụp lại.');
  if (variance < 40) warnings.push('Ảnh có thể bị mờ. Giữ chắc tay, chạm vào phiếu trên màn hình để lấy nét rồi chụp lại.');
  return warnings;
}
