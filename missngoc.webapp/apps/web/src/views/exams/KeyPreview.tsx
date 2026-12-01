import { Card } from 'antd';
import type { AnswerKeyGrid } from '../../api/types';

/** Lưới đáp án để dò lại với đáp án giấy (bản xem trước khi import) */
export function KeyPreview({ keys }: { keys: AnswerKeyGrid[] }) {
  return (
    <Card size="small" title="Dò lại với đáp án giấy trước khi lưu" className="mb-8">
      {keys.map((k) => (
        <div key={k.versionCode} className="mb-8">
          <b>{k.versionCode ? `Mã đề ${k.versionCode}` : 'Mã đề chung'}</b>
          <div className="key-preview">
            {k.items.map((it) => (
              <span key={it.q}>
                {it.q}-{it.correct.join('/')}
              </span>
            ))}
          </div>
        </div>
      ))}
    </Card>
  );
}
