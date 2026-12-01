/** Bỏ dấu và chữ hoa để tìm tên không cần gõ dấu */
export const fold = (s: string) =>
  s
    .normalize('NFD')
    .replace(/\p{M}/gu, '')
    .replace(/[đĐ]/g, 'd')
    .toLowerCase();

/** Một trong các chữ có chứa từ khoá không. Từ khoá rỗng thì luôn khớp */
export const matches = (keyword: string, ...texts: string[]) => {
  const q = fold(keyword.trim());
  return !q || texts.some((t) => fold(t).includes(q));
};
