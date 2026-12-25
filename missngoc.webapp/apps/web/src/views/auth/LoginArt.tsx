import type { CSSProperties } from 'react';

// Bóng đèn trong logo vẽ bằng ô tô: # là kính, = là đui đèn
const BULB = [
  '.....#####.....',
  '...#########...',
  '..###########..',
  '.#############.',
  '.#############.',
  '###############',
  '###############',
  '###############',
  '.#############.',
  '.#############.',
  '..###########..',
  '...#########...',
  '....#######....',
  '....#######....',
  '...............',
  '....=======....',
  '....=======....',
  '.....=====.....',
];
const STEP = 24;
// Phiếu rộng hơn khung nhìn để phần thừa phủ kín khối mực ở mọi tỉ lệ màn hình
const COLS = 47;
const ROWS = 34;
const LEFT = (COLS - BULB[0].length) / 2;
const TOP = (ROWS - BULB.length) / 2;
const VIEW_BOX = `${(LEFT - 2) * STEP} ${(TOP - 1.5) * STEP} ${19 * STEP} ${21 * STEP}`;

const CELLS = Array.from({ length: ROWS * COLS }, (_, n) => {
  const row = Math.floor(n / COLS);
  const col = n % COLS;
  return { row, col, x: (col + 0.5) * STEP, y: (row + 0.5) * STEP, mark: BULB[row - TOP]?.[col - LEFT] ?? '.' };
});

const delayOf = (row: number, col: number) => `${200 + (TOP + BULB.length - row) * 55 + ((col * 7) % 5) * 24}ms`;

/** Phiếu trả lời tự tô từ dưới lên thành hình bóng đèn. Chỉ để trang trí */
export function LoginArt() {
  return (
    <div className="login-art" aria-hidden>
      <svg viewBox={VIEW_BOX} preserveAspectRatio="xMidYMid meet" overflow="visible">
        {CELLS.map((c) => (
          <g key={`${c.row}-${c.col}`}>
            <circle className="ring" cx={c.x} cy={c.y} r={9} />
            {c.mark === '.' ? (
              <text x={c.x} y={c.y}>
                {'ABCD'[c.col % 4]}
              </text>
            ) : (
              <circle
                className={c.mark === '=' ? 'fill base' : 'fill'}
                cx={c.x}
                cy={c.y}
                r={9}
                style={{ '--d': delayOf(c.row, c.col) } as CSSProperties}
              />
            )}
          </g>
        ))}
      </svg>
    </div>
  );
}
