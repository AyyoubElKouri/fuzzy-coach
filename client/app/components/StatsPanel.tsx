import type { PlayerStatistics } from "../lib/players";

interface StatsPanelProps {
  statistics: PlayerStatistics;
}

const STATS: { label: string; value: (statistics: PlayerStatistics) => string }[] = [
  { label: "Matchs", value: (statistics) => String(statistics.appearances) },
  { label: "Minutes", value: (statistics) => statistics.minutes.toLocaleString("fr-FR") },
  { label: "Buts", value: (statistics) => String(statistics.goals) },
  { label: "Buts / 90", value: (statistics) => statistics.goalsPer90.toFixed(2) },
  {
    label: "Tirs cadrés",
    value: (statistics) => `${statistics.shotsOnTarget} / ${statistics.shotsTotal}`,
  },
  {
    label: "Précision des tirs",
    value: (statistics) => `${statistics.shotAccuracy.toFixed(2)} %`,
  },
  {
    label: "Dribbles réussis",
    value: (statistics) => `${statistics.dribblesSucceeded} / ${statistics.dribblesAttempted}`,
  },
  { label: "Dribbles / 90", value: (statistics) => statistics.dribblesPer90.toFixed(2) },
  {
    label: "Réussite des dribbles",
    value: (statistics) => `${statistics.dribbleSuccessRate.toFixed(2)} %`,
  },
  {
    label: "Duels gagnés",
    value: (statistics) => `${statistics.duelsWon} / ${statistics.duelsTotal}`,
  },
  {
    label: "Duels gagnés",
    value: (statistics) => `${statistics.duelsWonRate.toFixed(2)} %`,
  },
  { label: "Compétition", value: (statistics) => statistics.league },
];

/**
 * Raw aggregated statistics used by the normalizer.
 */
export default function StatsPanel({ statistics }: StatsPanelProps) {
  return (
    <div>
      <h3 className="text-xs font-semibold uppercase tracking-wide text-zinc-500 dark:text-zinc-400">
        Statistiques brutes · toutes compétitions
      </h3>
      <dl className="mt-3 grid grid-cols-2 gap-2 sm:grid-cols-3 lg:grid-cols-4">
        {STATS.map((stat, index) => (
          <div
            key={`${stat.label}-${index}`}
            className="rounded-lg bg-zinc-50 px-3 py-2 dark:bg-zinc-800/60"
          >
            <dt className="text-[11px] uppercase tracking-wide text-zinc-500 dark:text-zinc-400">
              {stat.label}
            </dt>
            <dd className="text-sm font-semibold tabular-nums text-zinc-900 dark:text-zinc-100">
              {stat.value(statistics)}
            </dd>
          </div>
        ))}
      </dl>
    </div>
  );
}
