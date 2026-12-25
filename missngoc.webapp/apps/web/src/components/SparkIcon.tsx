import Icon from '@ant-design/icons';
import type { GetProps } from 'antd';

const SparkSvg = () => (
  <svg viewBox="0 0 24 24" width="1em" height="1em" fill="none" stroke="currentColor" strokeWidth="1.8" strokeLinejoin="round" strokeLinecap="round">
    <path d="M10 4l1.8 4.7L16.5 10.5l-4.7 1.8L10 17l-1.8-4.7L3.5 10.5l4.7-1.8z" />
    <path d="M18 3v4M16 5h4" />
    <path d="M18 15v4M16 17h4" />
  </svg>
);

/** Biểu tượng "lấp lánh" của Trợ lý AI (bộ icon antd không có) */
export function SparkIcon(props: Partial<GetProps<typeof Icon>>) {
  return <Icon component={SparkSvg} aria-hidden {...props} />;
}
