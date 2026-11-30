import { theme, type ThemeConfig } from 'antd';

export type ThemeMode = 'light' | 'dark';

/**
 * Nơi duy nhất khai báo màu và cỡ chữ của app, cho cả giao diện sáng và tối.
 * Trang không tự viết mã màu hay fontSize: dùng class trong styles.css (đọc biến --mn-*) hoặc component dùng chung.
 */
const light = {
  primary: '#2563EB',
  primarySoft: '#EAF1FF',
  text: '#1F2937',
  heading: '#111827',
  success: '#15803D',
  successBright: '#52C41A',
  danger: '#C62828',
  warning: '#B45309',
  muted: '#6B7280',
  iconMuted: '#9CA3AF',
  border: '#E5E7EB',
  divider: '#F0F2F5',
  bg: '#F5F7FB',
  surface: '#FFFFFF',
  tableHead: '#F8FAFC',
  pressed: '#EEF3F8',
  uncertainBg: '#FFF2CC',
  uncertainBorder: '#F0B400',
  errorRow: '#FFF1F0',
  scoreHighBg: '#DCFCE7',
  imageBg: '#FAFAFA',
  // Tô màu mã nguồn ExamDSL ở trang Soạn đề
  codeKeyword: '#0F766E',
  codeString: '#9A3412',
  codeNumber: '#1D4ED8',
  codeLetter: '#7C3AED',
  codeColor: '#BE185D',
  codeComment: '#9CA3AF',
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

const dark: Record<keyof typeof light, string> = {
  primary: '#5B94FF',
  primarySoft: '#1B2A4A',
  text: '#E5E7EB',
  heading: '#F9FAFB',
  success: '#4ADE80',
  successBright: '#52C41A',
  danger: '#F87171',
  warning: '#FBBF24',
  muted: '#9CA3AF',
  iconMuted: '#6B7280',
  border: '#2B3445',
  divider: '#232B3A',
  bg: '#0B1220',
  surface: '#111A2B',
  tableHead: '#162033',
  pressed: '#1B2A44',
  uncertainBg: '#3A2F10',
  uncertainBorder: '#B8860B',
  errorRow: '#3A1A1A',
  scoreHighBg: '#12351F',
  imageBg: '#0F172A',
  codeKeyword: '#5EEAD4',
  codeString: '#FDBA74',
  codeNumber: '#93C5FD',
  codeLetter: '#C4B5FD',
  codeColor: '#F9A8D4',
  codeComment: '#6B7280',
  codeErrorBg: 'rgba(248, 113, 113, 0.15)',
  badge: '#DC2626',
  tagGreen: '#73D13D',
  tagGold: '#FFC53D',
  tagCyan: '#5CDBD3',
  tagOrange: '#FFA940',
  tagBlue: '#69B1FF',
  tagRed: '#FF7875',
  tagPurple: '#B37FEB',
};

export const palettes: Record<ThemeMode, Record<keyof typeof light, string>> = { light, dark };

export const FONT_FAMILY = "Inter, 'Segoe UI', Roboto, 'Helvetica Neue', Arial, sans-serif";

/**
 * `reducedMotion`: người dùng tắt hiệu ứng chuyển động trong hệ điều hành (Windows: Hiệu ứng hoạt ảnh = Tắt).
 * Khi đó tắt hẳn chuyển động của antd (`motion: false`) — cách antd khuyên dùng. Nếu chỉ ép thời gian
 * animation về gần 0 bằng CSS, ô chọn / menu xổ xuống không tính được vị trí và nằm ngoài màn hình.
 */
export function buildAntdTheme(mode: ThemeMode, reducedMotion = false): ThemeConfig {
  const p = palettes[mode];
  return {
    algorithm: mode === 'dark' ? theme.darkAlgorithm : theme.defaultAlgorithm,
    token: {
      colorPrimary: p.primary,
      colorText: p.text,
      colorBgLayout: p.bg,
      colorBgContainer: p.surface,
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
      Button: { controlHeightLG: 48, fontWeight: 500 },
      Card: { borderRadiusLG: 14 },
      Layout: { lightSiderBg: p.surface, headerBg: p.surface, bodyBg: p.bg },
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
        itemBorderRadius: 10,
        itemHeight: 44,
        itemMarginInline: 12,
        itemSelectedBg: p.primarySoft,
        itemSelectedColor: p.primary,
        groupTitleColor: p.muted,
        groupTitleFontSize: 12,
      },
    },
  };
}

/** Đưa bảng màu thành biến CSS --mn-* để styles.css dùng chung một nguồn với antd */
export function applyCssVars(mode: ThemeMode) {
  const root = document.documentElement;
  for (const [name, value] of Object.entries(palettes[mode])) {
    root.style.setProperty(`--mn-${name.replace(/[A-Z]/g, (c) => `-${c.toLowerCase()}`)}`, value);
  }
  root.dataset.theme = mode;
  root.style.colorScheme = mode;
}
