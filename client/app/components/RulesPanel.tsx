import { activatedRules, type Characteristic } from "../lib/fuzzy";

interface RulesPanelProps {
  characteristics: Characteristic[];
}

const MAX_VISIBLE_RULES = 8;

const TERM_COLORS: Record<string, string> = {
  faible: "#0ea5e9",
  moyen: "#f59e0b",
  fort: "#ef4444",
  elite: "#8b5cf6",
  haut: "#f97316",
  excellent: "#10b981",
};

const TERM_BADGES: Record<string, string> = {
  faible: "bg-sky-100 text-sky-700 dark:bg-sky-500/15 dark:text-sky-300",
  moyen: "bg-amber-100 text-amber-700 dark:bg-amber-500/15 dark:text-amber-300",
  fort: "bg-red-100 text-red-700 dark:bg-red-500/15 dark:text-red-300",
  elite: "bg-violet-100 text-violet-700 dark:bg-violet-500/15 dark:text-violet-300",
  haut: "bg-orange-100 text-orange-700 dark:bg-orange-500/15 dark:text-orange-300",
  excellent: "bg-emerald-100 text-emerald-700 dark:bg-emerald-500/15 dark:text-emerald-300",
};

function TermBadge({ term }: { term: string }) {
  return (
    <span
      className={`rounded-full px-2 py-0.5 text-xs font-medium capitalize ${
        TERM_BADGES[term] ?? "bg-zinc-100 text-zinc-700 dark:bg-zinc-800 dark:text-zinc-300"
      }`}
    >
      {term}
    </span>
  );
}

/**
 * Lists the combined fuzzy rules fired by the current values, strongest first.
 */
export default function RulesPanel({ characteristics }: RulesPanelProps) {
  const rules = activatedRules(characteristics);
  const visible = rules.slice(0, MAX_VISIBLE_RULES);

  return (
    <section className="rounded-2xl border border-zinc-200 bg-white p-6 shadow-sm dark:border-zinc-800 dark:bg-zinc-900">
      <div className="flex flex-wrap items-center justify-between gap-2">
        <h2 className="text-lg font-semibold text-zinc-900 dark:text-zinc-100">
          Règles activées
        </h2>
        <span className="rounded-full bg-zinc-100 px-2.5 py-0.5 text-xs font-medium tabular-nums text-zinc-600 dark:bg-zinc-800 dark:text-zinc-300">
          {rules.length} règle{rules.length > 1 ? "s" : ""} non nulle{rules.length > 1 ? "s" : ""}
        </span>
      </div>

      <p className="mt-1 text-sm text-zinc-500 dark:text-zinc-400">
        Chaque règle combine plusieurs caractéristiques avec ET (toutes, ou au moins deux) ou OU
        (au moins une). Son degré est le minimum ou le maximum Mamdani correspondant.{" "}
        <span className="font-medium">elite</span> (75–100) et{" "}
        <span className="font-medium">haut</span> (70–100) sont des prédicats internes ; les trois
        courbes affichées restent inchangées. Seules les règles non nulles sont affichées.
      </p>

      {rules.length === 0 ? (
        <p className="mt-4 rounded-lg border border-dashed border-zinc-300 px-3 py-4 text-sm text-zinc-500 dark:border-zinc-700 dark:text-zinc-400">
          Aucune règle non nulle avec ces valeurs : le score reste neutre (50).
        </p>
      ) : (
        <>
          <ul className="mt-4 grid gap-2 sm:grid-cols-2">
            {visible.map((rule) => (
              <li
                key={`${rule.antecedents
                  .map((antecedent) => `${antecedent.characteristic}:${antecedent.term}`)
                  .join("|")}->${rule.term}`}
                className="rounded-xl border border-zinc-200 px-3 py-2.5 dark:border-zinc-800"
              >
                <div className="flex flex-wrap items-center justify-between gap-2">
                  <p className="text-sm text-zinc-700 dark:text-zinc-300">
                    {rule.antecedents.map((antecedent, index) => (
                      <span key={`${antecedent.characteristic}:${antecedent.term}`}>
                        {index > 0 ? ` ${rule.operator} ` : null}
                        <span className="font-medium capitalize text-zinc-900 dark:text-zinc-100">
                          {antecedent.characteristic}
                        </span>{" "}
                        est <TermBadge term={antecedent.term} />
                      </span>
                    ))}
                  </p>
                  <span className="text-xs font-semibold tabular-nums text-zinc-600 dark:text-zinc-300">
                    {rule.degree.toFixed(3)}
                  </span>
                </div>

                <div className="mt-2 h-1.5 overflow-hidden rounded-full bg-zinc-100 dark:bg-zinc-800">
                  <div
                    className="h-full rounded-full transition-all duration-500"
                    style={{
                      width: `${Math.min(rule.degree * 100, 100)}%`,
                      backgroundColor: TERM_COLORS[rule.term],
                    }}
                  />
                </div>

                <p className="mt-1.5 text-xs text-zinc-500 dark:text-zinc-400">
                  Alors <span className="font-mono">score_striker</span> est{" "}
                  <TermBadge term={rule.term} />
                </p>
              </li>
            ))}
          </ul>

          {rules.length > visible.length ? (
            <p className="mt-3 text-xs text-zinc-500 dark:text-zinc-400">
              {rules.length - visible.length} autre
              {rules.length - visible.length > 1 ? "s" : ""} règle
              {rules.length - visible.length > 1 ? "s" : ""} non nulle
              {rules.length - visible.length > 1 ? "s" : ""}, non affichée
              {rules.length - visible.length > 1 ? "s" : ""}.
            </p>
          ) : null}
        </>
      )}
    </section>
  );
}
