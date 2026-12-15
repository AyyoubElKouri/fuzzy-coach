import { degrees, membership, TERMS, type Characteristic, type TermName } from "../lib/fuzzy";

const WIDTH = 380;
const HEIGHT = 170;
const PADDING = { top: 12, right: 12, bottom: 28, left: 34 };
const PLOT_WIDTH = WIDTH - PADDING.left - PADDING.right;
const PLOT_HEIGHT = HEIGHT - PADDING.top - PADDING.bottom;

const COLORS: Record<TermName, string> = {
  faible: "#0ea5e9",
  moyen: "#f59e0b",
  fort: "#ef4444",
};

function toX(value: number): number {
  return PADDING.left + (value / 100) * PLOT_WIDTH;
}

function toY(degree: number): number {
  return PADDING.top + (1 - degree) * PLOT_HEIGHT;
}

const CURVES = TERMS.map((term) => {
  const points: string[] = [];

  for (let value = 0; value <= 100; value += 1) {
    points.push(`${toX(value).toFixed(1)},${toY(membership(value, term.membership)).toFixed(1)}`);
  }

  return points.join(" ");
});

interface CharacteristicChartProps {
  characteristic: Characteristic;
}

/**
 * Draws the three membership curves of a characteristic and the cursor position.
 */
export default function CharacteristicChart({ characteristic }: CharacteristicChartProps) {
  const values = degrees(characteristic.value);
  const cursor = toX(characteristic.value);
  const total = values.faible + values.moyen + values.fort;

  return (
    <figure className="flex flex-col gap-2">
      <svg
        viewBox={`0 0 ${WIDTH} ${HEIGHT}`}
        className="h-auto w-full"
        role="img"
        aria-label={`Courbes d'appartenance de la caractéristique ${characteristic.name}`}
      >
        {[0, 0.5, 1].map((degree) => (
          <g key={degree}>
            <line
              x1={PADDING.left}
              x2={PADDING.left + PLOT_WIDTH}
              y1={toY(degree)}
              y2={toY(degree)}
              stroke="currentColor"
              strokeWidth={0.5}
              className="text-zinc-200 dark:text-zinc-800"
            />
            <text
              x={PADDING.left - 6}
              y={toY(degree) + 3}
              textAnchor="end"
              className="fill-zinc-400 text-[9px]"
            >
              {degree}
            </text>
          </g>
        ))}

        {[0, 25, 50, 75, 100].map((value) => (
          <g key={value}>
            <line
              x1={toX(value)}
              x2={toX(value)}
              y1={PADDING.top}
              y2={PADDING.top + PLOT_HEIGHT}
              stroke="currentColor"
              strokeWidth={0.5}
              className="text-zinc-100 dark:text-zinc-800/60"
            />
            <text
              x={toX(value)}
              y={HEIGHT - 8}
              textAnchor="middle"
              className="fill-zinc-400 text-[9px]"
            >
              {value}
            </text>
          </g>
        ))}

        {TERMS.map((term, index) => (
          <polyline
            key={term.name}
            points={CURVES[index]}
            fill="none"
            stroke={COLORS[term.name]}
            strokeWidth={2.2}
            strokeLinejoin="round"
          />
        ))}

        <line
          x1={cursor}
          x2={cursor}
          y1={PADDING.top}
          y2={PADDING.top + PLOT_HEIGHT}
          stroke="currentColor"
          strokeDasharray="4 4"
          className="text-zinc-500"
        />

        {TERMS.map((term) => (
          <circle
            key={term.name}
            cx={cursor}
            cy={toY(values[term.name])}
            r={3.5}
            fill={COLORS[term.name]}
            stroke="white"
            strokeWidth={1.2}
          />
        ))}
      </svg>

      <figcaption className="flex flex-wrap items-center gap-x-3 gap-y-1 text-xs text-zinc-500 dark:text-zinc-400">
        {TERMS.map((term) => (
          <span key={term.name} className="flex items-center gap-1.5">
            <span
              className="inline-block size-2 rounded-full"
              style={{ backgroundColor: COLORS[term.name] }}
            />
            {term.name} <span className="tabular-nums">{values[term.name].toFixed(2)}</span>
          </span>
        ))}
        <span className="ml-auto rounded-full bg-zinc-100 px-2 py-0.5 font-medium tabular-nums text-zinc-700 dark:bg-zinc-800 dark:text-zinc-200">
          Σ = {total.toFixed(3)}
        </span>
      </figcaption>
    </figure>
  );
}
