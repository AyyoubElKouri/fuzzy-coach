"use client";

import { useState } from "react";

import CharacteristicChart from "./components/CharacteristicChart";
import PlayerSearch from "./components/PlayerSearch";
import RulesPanel from "./components/RulesPanel";
import ScoreGauge from "./components/ScoreGauge";
import StatsPanel from "./components/StatsPanel";
import {
  BASE_CHARACTERISTIC_NAMES,
  buildExplainRequest,
  buildRequest,
  dominantTerm,
  type ApiError,
  type Characteristic,
  type EvaluationResponse,
  EXPLAIN_SOURCE_LABELS,
  type ExplainResponse,
  INITIAL_CHARACTERISTICS,
  scoreLevel,
  type TermName,
} from "./lib/fuzzy";
import {
  API_URL,
  characteristicsFromResult,
  fetchPlayerCharacteristics,
  type PlayerCharacteristicsResult,
  type PlayerSummary,
  SOURCE_BADGES,
  SOURCE_LABELS,
} from "./lib/players";

type Mode = "real" | "custom";

const TABS: { id: Mode; label: string; hint: string }[] = [
  { id: "real", label: "Mode 1 · Joueur réel", hint: "Statistiques API-Football" },
  { id: "custom", label: "Mode 2 · Joueur personnalisé", hint: "Curseurs libres" },
];

const TERM_BADGES: Record<TermName, string> = {
  faible: "bg-sky-100 text-sky-700 dark:bg-sky-500/15 dark:text-sky-300",
  moyen: "bg-amber-100 text-amber-700 dark:bg-amber-500/15 dark:text-amber-300",
  fort: "bg-red-100 text-red-700 dark:bg-red-500/15 dark:text-red-300",
};

const PRESETS: { label: string; values: number[] }[] = [
  { label: "Buteur complet", values: [90, 88, 82, 70, 86, 84] },
  { label: "Profil moyen", values: [55, 55, 55, 55, 55, 55] },
  { label: "À développer", values: [30, 35, 40, 25, 32, 28] },
];

const LEVELS: Record<
  TermName,
  { label: string; description: string; text: string; background: string }
> = {
  faible: {
    label: "Profil à travailler",
    description: "Renforcez les caractéristiques clés du poste pour gagner en potentiel.",
    text: "text-rose-600 dark:text-rose-400",
    background: "bg-rose-50 dark:bg-rose-500/10",
  },
  moyen: {
    label: "Profil encourageant",
    description: "Les bases sont là : quelques axes de progression suffisent.",
    text: "text-amber-600 dark:text-amber-400",
    background: "bg-amber-50 dark:bg-amber-500/10",
  },
  fort: {
    label: "Profil complet",
    description: "Les caractéristiques clés de l'avant-centre sont réunies.",
    text: "text-emerald-600 dark:text-emerald-400",
    background: "bg-emerald-50 dark:bg-emerald-500/10",
  },
};

function tabClassName(active: boolean): string {
  if (active) {
    return "rounded-xl bg-emerald-600 px-4 py-3 text-left text-white shadow-sm transition";
  }

  return "rounded-xl px-4 py-3 text-left text-zinc-600 transition hover:bg-zinc-100 dark:text-zinc-300 dark:hover:bg-zinc-800";
}

function formatValue(value: number): string {
  return Number.isInteger(value) ? String(value) : value.toFixed(2);
}

function requestError(failure: unknown, fallback: string): string {
  if (failure instanceof DOMException && failure.name === "TimeoutError") {
    return "Le backend ne répond pas (délai dépassé). Vérifiez qu'il est démarré.";
  }

  return failure instanceof Error ? failure.message : fallback;
}

export default function Home() {
  const [mode, setMode] = useState<Mode>("real");
  const [player, setPlayer] = useState<PlayerCharacteristicsResult | null>(null);
  const [playerCharacteristics, setPlayerCharacteristics] = useState<Characteristic[] | null>(
    null,
  );
  const [customCharacteristics, setCustomCharacteristics] = useState<Characteristic[]>(() =>
    INITIAL_CHARACTERISTICS.map((characteristic) => ({ ...characteristic })),
  );
  const [newName, setNewName] = useState("");
  const [score, setScore] = useState<number | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [formError, setFormError] = useState<string | null>(null);
  const [loading, setLoading] = useState(false);
  const [explanation, setExplanation] = useState<ExplainResponse | null>(null);
  const [explainLoading, setExplainLoading] = useState(false);
  const [explainError, setExplainError] = useState<string | null>(null);

  const characteristics = mode === "real" ? (playerCharacteristics ?? []) : customCharacteristics;

  const average =
    characteristics.length === 0
      ? 0
      : characteristics.reduce((sum, characteristic) => sum + characteristic.value, 0) /
        characteristics.length;

  const strongest = characteristics.reduce<Characteristic | null>(
    (best, characteristic) =>
      best === null || characteristic.value > best.value ? characteristic : best,
    null,
  );

  const level = score === null ? null : scoreLevel(score);

  function updateValue(id: string, value: number) {
    setScore(null);

    if (mode === "real") {
      setPlayerCharacteristics(
        (current) =>
          current?.map((characteristic) =>
            characteristic.id === id ? { ...characteristic, value } : characteristic,
          ) ?? current,
      );
      return;
    }

    setCustomCharacteristics((current) =>
      current.map((characteristic) =>
        characteristic.id === id ? { ...characteristic, value } : characteristic,
      ),
    );
  }

  function addCharacteristic() {
    const name = newName.trim().replace(/\s+/g, " ").toLowerCase();

    if (name.length < 2) {
      setFormError("Le nom de la caractéristique doit contenir au moins 2 caractères.");
      return;
    }

    if (name.length > 40) {
      setFormError("Le nom de la caractéristique doit contenir au plus 40 caractères.");
      return;
    }

    if (characteristics.some((characteristic) => characteristic.name.toLowerCase() === name)) {
      setFormError("Cette caractéristique existe déjà.");
      return;
    }

    const added: Characteristic = {
      id: `${name}-${Date.now()}`,
      name,
      value: 50,
      manual: true,
      added: true,
    };

    if (mode === "real") {
      if (player === null) {
        setFormError("Chargez d'abord un joueur avant d'ajouter une caractéristique.");
        return;
      }

      setPlayerCharacteristics((current) => [...(current ?? []), added]);
    } else {
      setCustomCharacteristics((current) => [...current, added]);
    }

    setNewName("");
    setFormError(null);
    setScore(null);
  }

  function removeCharacteristic(id: string) {
    if (mode === "real") {
      setPlayerCharacteristics(
        (current) => current?.filter((characteristic) => characteristic.id !== id) ?? current,
      );
    } else {
      setCustomCharacteristics((current) =>
        current.filter((characteristic) => characteristic.id !== id),
      );
    }

    setScore(null);
    setFormError(null);
  }

  async function loadPlayer(summary: PlayerSummary) {
    const result = await fetchPlayerCharacteristics(summary.id);

    setPlayer(result);
    setPlayerCharacteristics(characteristicsFromResult(result));
    setScore(null);
    setError(null);
    setFormError(null);
  }

  function switchMode(next: Mode) {
    setMode(next);
    setScore(null);
    setError(null);
    setFormError(null);
  }

  function reset() {
    setScore(null);
    setError(null);
    setFormError(null);

    if (mode === "real") {
      if (player) {
        setPlayerCharacteristics(characteristicsFromResult(player));
      }
      return;
    }

    setCustomCharacteristics(
      INITIAL_CHARACTERISTICS.map((characteristic) => ({ ...characteristic })),
    );
    setNewName("");
  }

  function applyPreset(values: number[]) {
    setCustomCharacteristics(
      INITIAL_CHARACTERISTICS.map((characteristic, index) => ({
        ...characteristic,
        value: values[index] ?? characteristic.value,
      })),
    );
    setScore(null);
    setError(null);
    setFormError(null);
  }

  async function evaluate() {
    setLoading(true);
    setError(null);
    setExplanation(null);
    setExplainError(null);

    try {
      const response = await fetch(`${API_URL}/api/evaluate`, {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify(buildRequest(characteristics)),
        signal: AbortSignal.timeout(30_000),
      });
      const data = (await response.json()) as EvaluationResponse | ApiError;

      if (!response.ok) {
        throw new Error("error" in data ? data.error : "Évaluation impossible");
      }

      setScore((data as EvaluationResponse).score_striker);
    } catch (failure) {
      setScore(null);
      setError(requestError(failure, "Évaluation impossible"));
    } finally {
      setLoading(false);
    }
  }

  async function explainScore() {
    if (score === null) {
      return;
    }

    setExplainLoading(true);
    setExplainError(null);

    try {
      const response = await fetch(`${API_URL}/api/explain`, {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify(
          buildExplainRequest(
            mode === "real" && player ? player.player.name : "Joueur personnalisé",
            score,
            characteristics,
          ),
        ),
        signal: AbortSignal.timeout(60_000),
      });
      const data = (await response.json()) as ExplainResponse | ApiError;

      if (!response.ok) {
        throw new Error("error" in data ? data.error : "Explication impossible");
      }

      setExplanation(data as ExplainResponse);
    } catch (failure) {
      setExplanation(null);
      setExplainError(requestError(failure, "Explication impossible"));
    } finally {
      setExplainLoading(false);
    }
  }

  const canEvaluate =
    characteristics.length > 0 && (mode === "custom" || player !== null);

  return (
    <main className="relative flex-1 overflow-hidden bg-zinc-50 dark:bg-zinc-950">
      <div className="pointer-events-none absolute inset-x-0 top-0 h-72 bg-gradient-to-b from-emerald-100/60 to-transparent dark:from-emerald-500/10" />

      <div className="relative mx-auto flex w-full max-w-5xl flex-col gap-8 px-5 py-10 sm:px-8">
        <header className="flex flex-col gap-4 sm:flex-row sm:items-end sm:justify-between">
          <div className="max-w-xl">
            <span className="inline-flex items-center gap-2 rounded-full border border-emerald-200 bg-white/80 px-3 py-1 text-xs font-medium text-emerald-700 shadow-sm dark:border-emerald-500/30 dark:bg-zinc-900/80 dark:text-emerald-300">
              <span className="size-1.5 rounded-full bg-emerald-500" />
              Logique floue · Mamdani
            </span>
            <h1 className="mt-4 text-4xl font-semibold tracking-tight text-zinc-900 dark:text-zinc-50">
              Évaluation{" "}
              <span className="text-emerald-600 dark:text-emerald-400">Avant-centre</span>
            </h1>
            <p className="mt-2 text-zinc-600 dark:text-zinc-400">
              Un seul poste évalué : l&apos;avant-centre. Recherchez un joueur réel par nom et
              ligue, ou réglez un profil personnalisé, puis lancez l&apos;inférence floue.
            </p>
          </div>

          <div className="flex gap-6 text-sm text-zinc-500 dark:text-zinc-400">
            <div>
              <p className="text-2xl font-semibold tabular-nums text-zinc-900 dark:text-zinc-100">
                {characteristics.length}
              </p>
              <p>caractéristique{characteristics.length > 1 ? "s" : ""}</p>
            </div>
            <div>
              <p className="text-2xl font-semibold tabular-nums text-zinc-900 dark:text-zinc-100">
                100
              </p>
              <p>score max</p>
            </div>
          </div>
        </header>

        <div
          role="tablist"
          aria-label="Modes d'évaluation"
          className="grid gap-1 rounded-2xl border border-zinc-200 bg-white p-1 shadow-sm sm:grid-cols-2 dark:border-zinc-800 dark:bg-zinc-900"
        >
          {TABS.map((tab) => {
            const active = mode === tab.id;

            return (
              <button
                key={tab.id}
                type="button"
                role="tab"
                aria-selected={active}
                onClick={() => switchMode(tab.id)}
                className={tabClassName(active)}
              >
                <span className="text-sm font-semibold">{tab.label}</span>
                <span
                  className={`mt-0.5 block text-xs ${
                    active ? "text-emerald-50" : "text-zinc-500 dark:text-zinc-400"
                  }`}
                >
                  {tab.hint}
                </span>
              </button>
            );
          })}
        </div>

        {mode === "real" ? (
          <div className="flex flex-col gap-4">
            <PlayerSearch onSelect={loadPlayer} />

            {player ? (
              <section className="rounded-2xl border border-zinc-200 bg-white p-5 shadow-sm dark:border-zinc-800 dark:bg-zinc-900">
                <div className="flex flex-wrap items-start justify-between gap-3">
                  <div>
                    <h2 className="text-xl font-semibold text-zinc-900 dark:text-zinc-100">
                      {player.player.name}
                    </h2>
                    <p className="text-sm text-zinc-600 dark:text-zinc-400">
                      {[
                        player.player.club,
                        player.player.position,
                        player.player.age ? `${player.player.age} ans` : null,
                        player.player.nationality,
                      ]
                        .filter(Boolean)
                        .join(" · ")}
                    </p>
                  </div>

                  <div className="flex flex-wrap items-center gap-2">
                    <span
                      className={`rounded-full px-2.5 py-0.5 text-xs font-medium ${
                        SOURCE_BADGES[player.source] ?? SOURCE_BADGES.demo
                      }`}
                    >
                      {SOURCE_LABELS[player.source] ?? player.source}
                    </span>
                    {player.season ? (
                      <span className="rounded-full bg-zinc-100 px-2.5 py-0.5 text-xs text-zinc-600 dark:bg-zinc-800 dark:text-zinc-300">
                        Saison {player.season}
                      </span>
                    ) : null}
                  </div>
                </div>

                <p
                  className={`mt-3 rounded-lg px-3 py-2 text-xs ${
                    player.source === "demo"
                      ? "bg-amber-50 text-amber-700 dark:bg-amber-500/10 dark:text-amber-300"
                      : "bg-zinc-50 text-zinc-600 dark:bg-zinc-800/60 dark:text-zinc-300"
                  }`}
                >
                  {player.message}
                </p>

                {player.statistics ? (
                  <div className="mt-4">
                    <StatsPanel statistics={player.statistics} />
                  </div>
                ) : null}
              </section>
            ) : (
              <p className="rounded-xl border border-dashed border-zinc-300 px-4 py-6 text-center text-sm text-zinc-500 dark:border-zinc-700 dark:text-zinc-400">
                Recherchez un joueur (3 caractères minimum) pour charger ses statistiques
                réelles et ses caractéristiques calculées.
              </p>
            )}
          </div>
        ) : (
          <div className="flex flex-wrap items-center gap-2">
            <span className="text-sm text-zinc-500 dark:text-zinc-400">Profils rapides :</span>
            {PRESETS.map((preset) => (
              <button
                key={preset.label}
                type="button"
                onClick={() => applyPreset(preset.values)}
                className="rounded-full border border-zinc-300 bg-white px-3 py-1 text-sm font-medium text-zinc-700 shadow-sm transition hover:border-emerald-400 hover:text-emerald-700 dark:border-zinc-700 dark:bg-zinc-900 dark:text-zinc-300 dark:hover:border-emerald-500 dark:hover:text-emerald-300"
              >
                {preset.label}
              </button>
            ))}
          </div>
        )}

        <div className="grid gap-6 lg:grid-cols-[1.5fr_1fr] lg:items-start">
          <section className="flex flex-col gap-4">
            <div className="flex items-center justify-between">
              <h2 className="text-lg font-semibold text-zinc-900 dark:text-zinc-100">
                {mode === "real" ? "Caractéristiques du joueur" : "Caractéristiques"}
              </h2>
              <button
                type="button"
                onClick={reset}
                className="text-sm font-medium text-zinc-500 underline-offset-4 transition hover:text-zinc-900 hover:underline dark:text-zinc-400 dark:hover:text-zinc-100"
              >
                Réinitialiser
              </button>
            </div>

            {mode === "custom" || player !== null ? (
              <div className="rounded-xl border border-dashed border-emerald-300 bg-emerald-50/40 p-4 dark:border-emerald-500/40 dark:bg-emerald-500/5">
                <p className="text-sm font-medium text-zinc-900 dark:text-zinc-100">
                  Ajouter une caractéristique libre
                </p>
                <div className="mt-2 flex flex-col gap-2 sm:flex-row">
                  <input
                    type="text"
                    value={newName}
                    onChange={(event) => setNewName(event.target.value)}
                    onKeyDown={(event) => {
                      if (event.key === "Enter") {
                        addCharacteristic();
                      }
                    }}
                    maxLength={40}
                    placeholder="Nom de la caractéristique (ex. vision de jeu)"
                    className="flex-1 rounded-lg border border-zinc-300 bg-white px-3 py-2 text-sm outline-none transition focus:border-emerald-500 dark:border-zinc-700 dark:bg-zinc-900 dark:focus:border-emerald-400"
                  />
                  <button
                    type="button"
                    onClick={addCharacteristic}
                    className="rounded-lg bg-zinc-900 px-4 py-2 text-sm font-medium text-white transition hover:bg-zinc-700 dark:bg-zinc-100 dark:text-zinc-900 dark:hover:bg-zinc-300"
                  >
                    Ajouter une caractéristique
                  </button>
                </div>

                <p className="mt-2 text-xs text-zinc-500 dark:text-zinc-400">
                  Elle démarre à 50 et participe aussitôt aux règles floues. Une entrée ajoutée
                  peut être supprimée ; « Réinitialiser » restaure le joueur chargé.
                </p>

                {formError ? (
                  <p className="mt-2 text-sm text-rose-600 dark:text-rose-400">{formError}</p>
                ) : null}
              </div>
            ) : null}

            {characteristics.map((characteristic) => {
              const term = dominantTerm(characteristic.value);
              const computed = mode === "real" && characteristic.manual === false;

              return (
                <article
                  key={characteristic.id}
                  className="rounded-xl border border-zinc-200 bg-white p-4 shadow-sm transition hover:shadow-md dark:border-zinc-800 dark:bg-zinc-900"
                >
                  <div className="flex flex-wrap items-center justify-between gap-2">
                    <div className="flex flex-wrap items-center gap-2">
                      {computed ? (
                        <span className="font-medium capitalize text-zinc-900 dark:text-zinc-100">
                          {characteristic.name}
                        </span>
                      ) : (
                        <label
                          htmlFor={characteristic.id}
                          className="font-medium capitalize text-zinc-900 dark:text-zinc-100"
                        >
                          {characteristic.name}
                        </label>
                      )}
                      <span
                        className={`rounded-full px-2 py-0.5 text-xs font-medium ${TERM_BADGES[term]}`}
                      >
                        {term}
                      </span>
                      {mode === "real" ? (
                        <span
                          className={`rounded-full px-2 py-0.5 text-xs font-medium ${
                            computed
                              ? "bg-emerald-100 text-emerald-700 dark:bg-emerald-500/15 dark:text-emerald-300"
                              : "bg-zinc-100 text-zinc-600 dark:bg-zinc-800 dark:text-zinc-300"
                          }`}
                        >
                          {computed ? "calculée" : "manuelle"}
                        </span>
                      ) : null}
                    </div>

                    <div className="flex items-center gap-3">
                      <span className="text-sm font-semibold tabular-nums text-zinc-700 dark:text-zinc-300">
                        {formatValue(characteristic.value)}
                      </span>
                      {mode === "custom" || characteristic.added ? (
                        <button
                          type="button"
                          onClick={() => removeCharacteristic(characteristic.id)}
                          className="text-sm text-rose-600 underline-offset-2 hover:underline dark:text-rose-400"
                        >
                          Supprimer
                        </button>
                      ) : null}
                    </div>
                  </div>

                  {computed ? (
                    <div className="mt-2 rounded-lg bg-zinc-50 px-3 py-2 dark:bg-zinc-800/60">
                      <p className="text-xs text-zinc-600 dark:text-zinc-300">
                        <span className="font-semibold uppercase tracking-wide text-zinc-500 dark:text-zinc-400">
                          Formule ·{" "}
                        </span>
                        {characteristic.formula}
                      </p>
                      {characteristic.calculation ? (
                        <details className="mt-1">
                          <summary className="cursor-pointer text-xs font-medium text-emerald-700 dark:text-emerald-300">
                            Détail du calcul
                          </summary>
                          <p className="mt-1 text-xs text-zinc-600 dark:text-zinc-300">
                            {characteristic.calculation}
                          </p>
                        </details>
                      ) : null}
                    </div>
                  ) : (
                    <input
                      id={characteristic.id}
                      type="range"
                      min={0}
                      max={100}
                      step={1}
                      value={characteristic.value}
                      onChange={(event) =>
                        updateValue(characteristic.id, Number(event.target.value))
                      }
                      className="mt-3 w-full accent-emerald-600 dark:accent-emerald-400"
                    />
                  )}

                  <div className="mt-3">
                    <CharacteristicChart characteristic={characteristic} />
                  </div>
                </article>
              );
            })}

            {mode === "real" && player === null ? (
              <p className="rounded-xl border border-dashed border-zinc-300 p-6 text-center text-sm text-zinc-500 dark:border-zinc-700 dark:text-zinc-400">
                Les caractéristiques apparaîtront après le chargement d&apos;un joueur.
              </p>
            ) : null}

            {mode === "custom" && customCharacteristics.length === 0 ? (
              <p className="rounded-xl border border-dashed border-zinc-300 p-6 text-center text-sm text-zinc-500 dark:border-zinc-700 dark:text-zinc-400">
                Ajoutez au moins une caractéristique pour lancer une évaluation.
              </p>
            ) : null}

            <p className="text-xs text-zinc-500 dark:text-zinc-400">
              {mode === "real"
                ? player
                  ? `Finition, dribble et physique sont calculées depuis les statistiques ; vitesse, positionnement et appels restent manuels (${characteristics.length} entrées au total, ajoutez les vôtres si besoin).`
                  : `Les ${BASE_CHARACTERISTIC_NAMES.length} caractéristiques seront pré-remplies après le chargement du joueur.`
                : `${characteristics.length} caractéristique${characteristics.length > 1 ? "s" : ""} : ajoutez ou supprimez librement les entrées.`}
            </p>
          </section>

          <aside className="flex flex-col gap-4 lg:sticky lg:top-6">
            <div className="rounded-2xl border border-zinc-200 bg-white p-6 shadow-sm dark:border-zinc-800 dark:bg-zinc-900">
              <div className="flex items-center justify-between">
                <h2 className="text-lg font-semibold text-zinc-900 dark:text-zinc-100">
                  Résultat
                </h2>
                <span className="rounded-full bg-zinc-100 px-2.5 py-0.5 text-xs text-zinc-600 dark:bg-zinc-800 dark:text-zinc-300">
                  centroid
                </span>
              </div>

              <p className="mt-1 text-sm text-zinc-500 dark:text-zinc-400">
                Poste évalué : avant-centre
                {mode === "real" && player ? ` · ${player.player.name}` : ""}
              </p>

              <div className="mt-4 flex flex-col items-center gap-2" aria-live="polite">
                <ScoreGauge score={score} />

                {level === null ? (
                  <p className="text-sm text-zinc-500 dark:text-zinc-400">
                    Lancez une évaluation pour afficher le score.
                  </p>
                ) : (
                  <p className={`text-sm font-semibold ${LEVELS[level].text}`}>
                    {LEVELS[level].label}
                  </p>
                )}

                <p className="text-center text-xs text-zinc-500 dark:text-zinc-400">
                  Le score transforme la moyenne des caractéristiques avec quatre règles floues.
                </p>
              </div>

              <div className="mt-6 flex flex-col gap-2">
                <button
                  type="button"
                  onClick={evaluate}
                  disabled={loading || !canEvaluate}
                  className="w-full rounded-lg bg-emerald-600 px-4 py-3 font-medium text-white transition hover:bg-emerald-500 disabled:cursor-not-allowed disabled:opacity-50"
                >
                  {loading ? "Évaluation…" : "Évaluer"}
                </button>
                <button
                  type="button"
                  onClick={reset}
                  className="w-full rounded-lg border border-zinc-300 px-4 py-2 text-sm font-medium text-zinc-700 transition hover:bg-zinc-100 dark:border-zinc-700 dark:text-zinc-300 dark:hover:bg-zinc-800"
                >
                  {mode === "real" ? "Recharger le joueur" : "Réinitialiser les valeurs"}
                </button>
              </div>

              {mode === "real" && player === null ? (
                <p className="mt-4 text-xs text-zinc-500 dark:text-zinc-400">
                  Chargez un joueur pour activer l&apos;évaluation.
                </p>
              ) : null}

              {error ? (
                <p className="mt-4 rounded-lg bg-rose-50 px-4 py-3 text-sm text-rose-700 dark:bg-rose-500/10 dark:text-rose-300">
                  {error}
                </p>
              ) : null}
            </div>

            {score !== null && level !== null ? (
              <div
                className={`rounded-2xl border border-zinc-200 p-6 dark:border-zinc-800 ${LEVELS[level].background}`}
              >
                <h3 className="text-sm font-semibold uppercase tracking-wide text-zinc-500 dark:text-zinc-400">
                  Analyse
                </h3>
                <dl className="mt-4 grid grid-cols-2 gap-4 text-sm">
                  <div>
                    <dt className="text-zinc-500 dark:text-zinc-400">
                      Profil global (moyenne des notes)
                    </dt>
                    <dd className="text-xl font-semibold tabular-nums text-zinc-900 dark:text-zinc-100">
                      {average.toFixed(1)}
                    </dd>
                  </div>
                  <div>
                    <dt className="text-zinc-500 dark:text-zinc-400">Point fort</dt>
                    <dd className="truncate text-xl font-semibold capitalize text-zinc-900 dark:text-zinc-100">
                      {strongest?.name ?? "—"}
                    </dd>
                  </div>
                </dl>
                <p className="mt-4 text-sm text-zinc-600 dark:text-zinc-300">
                  {LEVELS[level].description}
                </p>
              </div>
            ) : null}

            {score !== null ? (
              <div className="rounded-2xl border border-zinc-200 bg-white p-6 shadow-sm dark:border-zinc-800 dark:bg-zinc-900">
                <h3 className="text-sm font-semibold uppercase tracking-wide text-zinc-500 dark:text-zinc-400">
                  Explication
                </h3>
                <p className="mt-1 text-xs text-zinc-500 dark:text-zinc-400">
                  Le modèle (cloud puis local) explique le score et les règles affichés, sans les
                  modifier.
                </p>

                <button
                  type="button"
                  onClick={explainScore}
                  disabled={explainLoading}
                  className="mt-3 w-full rounded-lg border border-emerald-300 bg-emerald-50 px-4 py-2 text-sm font-medium text-emerald-800 transition hover:bg-emerald-100 disabled:cursor-not-allowed disabled:opacity-60 dark:border-emerald-500/40 dark:bg-emerald-500/10 dark:text-emerald-200 dark:hover:bg-emerald-500/20"
                >
                  {explainLoading ? "Génération de l'explication…" : "Expliquer le score"}
                </button>

                {explainLoading ? (
                  <p className="mt-3 animate-pulse text-sm text-zinc-500 dark:text-zinc-400">
                    Le modèle analyse les données…
                  </p>
                ) : null}

                {explainError ? (
                  <p className="mt-3 rounded-lg bg-rose-50 px-3 py-2 text-sm text-rose-700 dark:bg-rose-500/10 dark:text-rose-300">
                    {explainError}
                  </p>
                ) : null}

                {explanation ? (
                  <div className="mt-4">
                    <span
                      className={`inline-flex rounded-full px-2.5 py-0.5 text-[11px] font-medium ${
                        explanation.source === "cloud"
                          ? "bg-indigo-100 text-indigo-700 dark:bg-indigo-500/15 dark:text-indigo-300"
                          : explanation.source === "local"
                            ? "bg-emerald-100 text-emerald-700 dark:bg-emerald-500/15 dark:text-emerald-300"
                            : "bg-sky-100 text-sky-700 dark:bg-sky-500/15 dark:text-sky-300"
                      }`}
                    >
                      Source : {EXPLAIN_SOURCE_LABELS[explanation.source]}
                    </span>
                    <p className="mt-2 whitespace-pre-line text-sm leading-relaxed text-zinc-600 dark:text-zinc-300">
                      {explanation.explanation}
                    </p>
                  </div>
                ) : null}
              </div>
            ) : null}
          </aside>
        </div>

        {score !== null ? <RulesPanel characteristics={characteristics} /> : null}

        <footer className="border-t border-zinc-200 pt-4 text-center text-xs text-zinc-500 dark:border-zinc-800 dark:text-zinc-400">
          Statistiques normalisées 0–100 · 3 termes par caractéristique · inférence Mamdani ·
          défuzzification centroid
        </footer>
      </div>
    </main>
  );
}
