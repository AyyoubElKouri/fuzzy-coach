"use client";

import { DEMO_DISCLAIMER, type DemoPlayer } from "../lib/players";

interface PlayerPickerProps {
  players: DemoPlayer[];
  selected: DemoPlayer;
  onSelect: (player: DemoPlayer) => void;
}

/**
 * Demo player selector used by mode 1 while no real statistics API is connected.
 */
export default function PlayerPicker({ players, selected, onSelect }: PlayerPickerProps) {
  return (
    <section className="rounded-2xl border border-zinc-200 bg-white p-5 shadow-sm dark:border-zinc-800 dark:bg-zinc-900">
      <div className="flex flex-col gap-4 sm:flex-row sm:items-end sm:justify-between">
        <div className="flex-1">
          <h2 className="text-lg font-semibold text-zinc-900 dark:text-zinc-100">
            Joueur de démonstration
          </h2>
          <p className="mt-1 text-sm text-zinc-600 dark:text-zinc-400">
            Sélectionnez un joueur pour remplir automatiquement les curseurs. Tous les profils
            sont évalués pour le poste unique d&apos;avant-centre.
          </p>

          <label
            htmlFor="demo-player"
            className="mt-3 block text-xs font-medium uppercase tracking-wide text-zinc-500 dark:text-zinc-400"
          >
            Joueur
          </label>
          <select
            id="demo-player"
            value={selected.id}
            onChange={(event) => {
              const player = players.find((candidate) => candidate.id === event.target.value);

              if (player) {
                onSelect(player);
              }
            }}
            className="mt-1 w-full rounded-lg border border-zinc-300 bg-transparent px-3 py-2 text-sm outline-none transition focus:border-emerald-500 dark:border-zinc-700 dark:focus:border-emerald-400"
          >
            {players.map((player) => (
              <option key={player.id} value={player.id}>
                {player.name} — {player.club}
              </option>
            ))}
          </select>
        </div>

        <div className="rounded-xl bg-zinc-50 px-4 py-3 text-sm dark:bg-zinc-800/60">
          <p className="font-medium text-zinc-900 dark:text-zinc-100">{selected.name}</p>
          <p className="text-zinc-500 dark:text-zinc-400">
            Poste actuel : {selected.position} · {selected.club} · {selected.age} ans
          </p>
        </div>
      </div>

      <p className="mt-4 rounded-lg bg-amber-50 px-3 py-2 text-xs text-amber-700 dark:bg-amber-500/10 dark:text-amber-300">
        {DEMO_DISCLAIMER}
      </p>
    </section>
  );
}
