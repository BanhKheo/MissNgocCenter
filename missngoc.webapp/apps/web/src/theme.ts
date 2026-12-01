import type { ThemeConfig } from 'antd';

/**
 * Nơi duy nhất khai báo màu và cỡ chữ của app.
 * Ý tưởng: phiếu trả lời trắc nghiệm. Mực xanh trên giấy ô ly, vàng bóng đèn làm điểm nhấn.
 * Trang không tự viết mã màu hay fontSize: dùng class trong styles.css (đọc biến --mn-*) hoặc component dùng chung.
 */
export const palette = {
  primary: '#1F44B5',
  primarySoft: '#E3EAFB',
  onPrimary: '#FFFFFF', // chữ đặt trên nền primary
  // Vàng bóng đèn trong logo: điểm nhấn (mục menu đang chọn, nút Trợ lý AI)
  accent: '#FFC83D',
  onAccent: '#14205A',
  // Khối mực: cột menu, khối đầu trang Tổng quan, nửa trái trang đăng nhập
  ink: '#17307F',
  inkText: '#F4F7FF',
  inkMuted: '#B9C7F0',
  inkLine: 'rgba(255, 255, 255, 0.16)',
  // Khung Trợ lý AI: nền, viên gợi ý, màu chữ chào và các mảng màu của quả cầu
  chatBg: '#FBFBFD',
  chatPill: '#F0F1F5',
  chatFrom: '#1668D8',
  chatTo: '#8A3FD6',
  orbCyan: '#5FF0EE',
  orbSky: '#7CC4FB',
  orbIce: '#D5F1FF',
  orbBlue: '#3F7BFF',
  orbViolet: '#8B6BFF',
  orbPink: '#E43BF0',
  // Kẻ ô ly trên nền trang
  grid: 'rgba(31, 68, 181, 0.07)',
  text: '#1D2747',
  heading: '#14205A',
  success: '#137536',
  successBright: '#52C41A',
  danger: '#C62828',
  warning: '#B45309',
  muted: '#5A6688',
  iconMuted: '#7C87A9',
  border: '#CBD5EA',
  divider: '#E2E8F5',
  bg: '#EFF3FB',
  surface: '#FFFFFF',
  tableHead: '#F3F6FD',
  pressed: '#E6ECF9',
  uncertainBg: '#FFF2CC',
  uncertainBorder: '#F0B400',
  errorRow: '#FFF1F0',
  scoreHighBg: '#DCFCE7',
  imageBg: '#F7F9FE',
  // Tô màu mã nguồn ExamDSL ở trang Soạn đề
  codeKeyword: '#0F766E',
  codeString: '#9A3412',
  codeNumber: '#1F44B5',
  codeLetter: '#7C3AED',
  codeColor: '#BE185D',
  codeComment: '#6B7280',
  codeErrorBg: 'rgba(192, 57, 43, 0.08)',
  // Chữ nhãn trạng thái (Tag màu) và huy hiệu: antd mặc định chỉ đạt khoảng 2,8–3,4:1 trên nền nhạt
  badge: '#C62828',
  tagGreen: '#237804',
  tagGold: '#8C5A00',
  tagCyan: '#006D75',
  tagOrange: '#AD4E00',
  tagBlue: '#0B5BD3',
  tagRed: '#A8071A',
  tagPurple: '#531DAB',
} as const;

export const FONT_FAMILY = "'Be Vietnam Pro', 'Segoe UI', Roboto, 'Helvetica Neue', Arial, sans-serif";
/** Chữ tiêu đề và số lớn: nét tròn như chữ trong logo, đủ dấu tiếng Việt */
export const FONT_DISPLAY = "'Baloo 2 Variable', 'Be Vietnam Pro', 'Segoe UI', sans-serif";

/**
 * `reducedMotion`: người dùng tắt hiệu ứng chuyển động trong hệ điều hành (Windows: Hiệu ứng hoạt ảnh = Tắt).
 * Khi đó tắt hẳn chuyển động của antd (`motion: false`) — cách antd khuyên dùng. Nếu chỉ ép thời gian
 * animation về gần 0 bằng CSS, ô chọn / menu xổ xuống không tính được vị trí và nằm ngoài màn hình.
 */
export function buildAntdTheme(reducedMotion = false): ThemeConfig {
  const p = palette;
  return {
    token: {
      colorPrimary: p.primary,
      colorLink: p.primary,
      colorTextLightSolid: p.onPrimary,
      colorText: p.text,
      colorBgLayout: p.bg,
      colorBgContainer: p.surface,
      colorTextDescription: p.muted, // nhãn số liệu, dòng phụ dưới ô nhập: mặc định chỉ 3,4:1
      colorTextPlaceholder: p.muted, // mặc định của antd quá nhạt (tương phản khoảng 2:1)
      colorBorder: p.border,
      borderRadius: 10,
      borderRadiusLG: 14,
      fontSize: 15,
      fontFamily: FONT_FAMILY,
      controlHeight: 40,
      motion: !reducedMotion,
    },
    components: {
      Button: { controlHeightLG: 48, fontWeight: 600, borderRadius: 999, borderRadiusLG: 999, borderRadiusSM: 999, primaryColor: p.onPrimary, colorPrimary: p.primary, primaryShadow: 'none', defaultShadow: 'none' },
      // Viền ô nhập đủ 3:1 để thấy rõ chỗ nhập; thẻ và bảng vẫn viền nhạt
      Input: { colorBorder: p.iconMuted },
      InputNumber: { colorBorder: p.iconMuted },
      Select: { colorBorder: p.iconMuted },
      DatePicker: { colorBorder: p.iconMuted },
      Checkbox: { colorBorder: p.iconMuted },
      Card: { borderRadiusLG: 14 },
      Layout: { lightSiderBg: p.ink, headerBg: p.surface, bodyBg: p.bg },
      Table: {
        headerBg: p.tableHead,
        headerColor: p.text,
        headerSplitColor: 'transparent',
        borderColor: p.divider,
        cellPaddingBlock: 14,
        rowHoverBg: p.tableHead,
      },
      Tabs: { titleFontSize: 16, horizontalItemGutter: 36, itemSelectedColor: p.primary, inkBarColor: p.primary },
      Menu: {
        itemBg: 'transparent',
        itemBorderRadius: 999,
        itemColor: p.inkText,
        itemHoverColor: p.inkText,
        itemHoverBg: p.inkLine,
        itemActiveBg: p.inkLine,
        itemHeight: 44,
        itemMarginInline: 12,
        itemSelectedBg: p.accent,
        itemSelectedColor: p.onAccent,
        groupTitleColor: p.inkMuted,
        groupTitleFontSize: 12,
      },
    },
  };
}

/** Đưa bảng màu thành biến CSS --mn-* để styles.css dùng chung một nguồn với antd */
export function applyCssVars() {
  const root = document.documentElement;
  for (const [name, value] of Object.entries(palette)) {
    root.style.setProperty(`--mn-${name.replace(/[A-Z]/g, (c) => `-${c.toLowerCase()}`)}`, value);
  }
  root.style.setProperty('--mn-font', FONT_FAMILY);
  root.style.setProperty('--mn-font-display', FONT_DISPLAY);
  root.style.colorScheme = 'light';
}
