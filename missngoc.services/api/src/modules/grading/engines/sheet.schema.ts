import { z } from 'zod';

// Định dạng đầy đủ, mỗi câu một object: dùng cho file nhập kết quả (import-extractions)
export const SheetSchema = z.object({
  studentNameRead: z.string().nullable(),
  versionCodeRead: z.string().nullable(),
  answers: z.array(
    z.object({
      q: z.number().int(),
      choice: z.enum(['A', 'B', 'C', 'D', 'E']).nullable(),
      text: z.string().nullable(),
      status: z.enum(['clear', 'blank', 'multiple', 'unclear']),
    }),
  ),
});

export type SheetSchemaType = z.infer<typeof SheetSchema>;

// Định dạng gọn AI trả về: mỗi câu một chuỗi, xem compact.ts
export const CompactSheetSchema = z.object({
  versionCodeRead: z.string().nullable(),
  answers: z.array(z.string()),
});
