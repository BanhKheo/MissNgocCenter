const UUID = /[0-9a-f]{8}(-[0-9a-f]{4}){3}-[0-9a-f]{12}/gi;

/** Loại trang: đường dẫn đã bỏ mã id, ví dụ mọi bài làm đều là một loại trang Duyệt bài */
export const pageKindOf = (pathname: string) => pathname.replace(UUID, ':id');
