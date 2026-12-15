"use client";

import { useEffect, useState, type FormEvent } from "react";

import {
  DEFAULT_LEAGUE,
  fetchLeagues,
  searchPlayers,
  SOURCE_BADGES,
  SOURCE_LABELS,
  type League,
  type PlayerSearchResult,
  type PlayerSummary,
} from "../lib/players";

interface PlayerSearchProps {
  onSelect: (player: PlayerSummary) => Promise<void>;
}

/**
 * Real-player search: name plus league, backed by the API-Football integration.
 */
export default function PlayerSearch({ onSelect }: PlayerSearchProps) {
  const [leagues, setLeagues] = useState<League[]>([DEFAULT_LEAGUE]);
  const [league, setLeague] = useState(DEFAULT_LEAGUE.id);
  const [name, setName] = useState("");
  const [result, setResult] = useState<PlayerSearchResult | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [loading, setLoading] = useState(false);
  const [selectingId, setSelectingId] = useState<string | null>(null);

  useEffect(() => {
    let active = true;

    fetchLeagues()
      .then((available) => {
        if (active && available.length > 0) {
          setLeagues(available);
        }
      })
      .catch(() => {
        if (active) {
          setLeagues([DEFAULT_LEAGUE]);
        }
      });

    return () => {
      active = false;
    };
  }, []);

  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();

    const query = name.trim();

    if (query.length < 3) {
      setResult(null);
      setError("Saisissez au moins 3 caractères pour lancer la recherche.");
      return;
    }

    setLoading(true);
    setError(null);

    try {
      setResult(await searchPlayers(query, league));
    } catch (failure) {
      setResult(null);
      setError(failure instanceof Error ? failure.message : "Recherche impossible");
    } finally {
      setLoading(false);
    }
  }

  async function choose(player: PlayerSummary) {
    setSelectingId(player.id);
    setError(null);

    try {
      await onSelect(player);
    } catch (failure) {
      setError(
        failure instanceof Error ? failure.message : "Chargement du joueur impossible",
      );
    } finally {
      setSelectingId(null);
    }
  }

  const source = result?.source ?? "demo";

  return (
    <section className="rounded-2xl border border-zinc-200 bg-white p-5 shadow-sm dark:border-zinc-800 dark:bg-zinc-900">
      <div className="flex flex-col gap-1">
        <h2 className="text-lg font-semibold text-zinc-900 dark:text-zinc-100">
          Rechercher un joueur réel
        </h2>
        <p className="text-sm text-zinc-600 dark:text-zinc-400">
          Le nom, la ligue et la saison sont envoyés à API-Football. Les résultats sont mis en
          cache pour économiser le quota gratuit.
        </p>
      </div>

      <form onSubmit={submit} className="mt-4 flex flex-col gap-2 sm:flex-row sm:items-end">
        <div className="sm:w-48">
          <label
            htmlFor="league"
            className="block text-xs font-medium uppercase tracking-wide text-zinc-500 dark:text-zinc-400"
          >
            Ligue
          </label>
          <select
            id="league"
            value={league}
            onChange={(event) => setLeague(Number(event.target.value))}
            className="mt-1 w-full rounded-lg border border-zinc-300 bg-transparent px-3 py-2 text-sm outline-none transition focus:border-emerald-500 dark:border-zinc-700 dark:focus:border-emerald-400"
          >
            {leagues.map((candidate) => (
              <option key={candidate.id} value={candidate.id}>
                {candidate.name}
              </option>
            ))}
          </select>
        </div>

        <div className="flex-1">
          <label
            htmlFor="player-name"
            className="block text-xs font-medium uppercase tracking-wide text-zinc-500 dark:text-zinc-400"
          >
            Nom du joueur
          </label>
          <input
            id="player-name"
            type="text"
            value={name}
            onChange={(event) => setName(event.target.value)}
            placeholder="Ex. Mbappé, Lewandowski…"
            className="mt-1 w-full rounded-lg border border-zinc-300 bg-transparent px-3 py-2 text-sm outline-none transition focus:border-emerald-500 dark:border-zinc-700 dark:focus:border-emerald-400"
          />
        </div>

        <button
          type="submit"
          disabled={loading}
          className="rounded-lg bg-zinc-900 px-4 py-2 text-sm font-medium text-white transition hover:bg-zinc-700 disabled:cursor-not-allowed disabled:opacity-50 dark:bg-zinc-100 dark:text-zinc-900 dark:hover:bg-zinc-300"
        >
          {loading ? "Recherche…" : "Rechercher"}
        </button>
      </form>

      {error ? (
        <p className="mt-3 rounded-lg bg-rose-50 px-3 py-2 text-sm text-rose-700 dark:bg-rose-500/10 dark:text-rose-300">
          {error}
        </p>
      ) : null}

      {result ? (
        <div className="mt-4 flex flex-col gap-3">
          <div className="flex flex-wrap items-center gap-2 text-sm">
            <span
              className={`rounded-full px-2.5 py-0.5 text-xs font-medium ${
                SOURCE_BADGES[source] ?? SOURCE_BADGES.demo
              }`}
            >
              {SOURCE_LABELS[source] ?? source}
            </span>
            <span className="text-zinc-600 dark:text-zinc-400">{result.message}</span>
          </div>

          {result.players.length === 0 ? (
            <p className="rounded-lg border border-dashed border-zinc-300 px-3 py-4 text-sm text-zinc-500 dark:border-zinc-700 dark:text-zinc-400">
              Aucun joueur trouvé pour cette recherche.
            </p>
          ) : (
            <ul className="divide-y divide-zinc-200 overflow-hidden rounded-xl border border-zinc-200 dark:divide-zinc-800 dark:border-zinc-800">
              {result.players.map((player) => (
                <li key={player.id}>
                  <button
                    type="button"
                    onClick={() => choose(player)}
                    disabled={selectingId !== null}
                    className="flex w-full flex-wrap items-center justify-between gap-2 px-4 py-3 text-left transition hover:bg-zinc-50 disabled:cursor-not-allowed disabled:opacity-60 dark:hover:bg-zinc-800/60"
                  >
                    <span>
                      <span className="block text-sm font-medium text-zinc-900 dark:text-zinc-100">
                        {player.name}
                      </span>
                      <span className="block text-xs text-zinc-500 dark:text-zinc-400">
                        {[player.club, player.position, player.age ? `${player.age} ans` : null]
                          .filter(Boolean)
                          .join(" · ")}
                      </span>
                    </span>
                    <span className="text-xs font-medium text-emerald-700 dark:text-emerald-300">
                      {selectingId === player.id ? "Chargement…" : "Charger les statistiques"}
                    </span>
                  </button>
                </li>
              ))}
            </ul>
          )}
        </div>
      ) : null}
    </section>
  );
}
