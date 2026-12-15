interface ScoreGaugeProps {
  score: number | null;
}

const RADIUS = 54;
const CIRCUMFERENCE = 2 * Math.PI * RADIUS;

function gaugeColor(score: number | null): string {
  if (score === null) {
    return "#a1a1aa";
  }

  if (score < 40) {
    return "#e11d48";
  }

  if (score <= 70) {
    return "#d97706";
  }

  return "#059669";
}

/**
 * Circular gauge showing the avant-centre score out of 100.
 */
export default function ScoreGauge({ score }: ScoreGaugeProps) {
  const value = score ?? 0;
  const offset = CIRCUMFERENCE * (1 - value / 100);

  return (
    <svg
      viewBox="0 0 140 140"
      className="size-44"
      role="img"
      aria-label={
        score === null ? "Aucun score" : `Score avant-centre ${score.toFixed(1)} sur 100`
      }
    >
      <circle
        cx={70}
        cy={70}
        r={RADIUS}
        fill="none"
        stroke="currentColor"
        strokeWidth={11}
        className="text-zinc-200 dark:text-zinc-800"
      />
      <circle
        cx={70}
        cy={70}
        r={RADIUS}
        fill="none"
        stroke={gaugeColor(score)}
        strokeWidth={11}
        strokeLinecap="round"
        strokeDasharray={CIRCUMFERENCE}
        strokeDashoffset={offset}
        transform="rotate(-90 70 70)"
        className="transition-all duration-700 ease-out"
      />
      <text
        x={70}
        y={70}
        textAnchor="middle"
        dominantBaseline="central"
        className="fill-zinc-900 text-3xl font-semibold tabular-nums dark:fill-zinc-100"
      >
        {score === null ? "—" : value.toFixed(1)}
      </text>
      <text x={70} y={96} textAnchor="middle" className="fill-zinc-500 text-[11px]">
        sur 100
      </text>
    </svg>
  );
}
