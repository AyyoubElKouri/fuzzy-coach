# Fuzzy Coach — frontend

Next.js interface for the avant-centre fuzzy evaluation. Everything is in French and the only
position evaluated is the striker (avant-centre).

## Prerequisites

The Spring Boot backend must run on `http://localhost:8080`. The frontend uses
`NEXT_PUBLIC_API_URL` when set, otherwise `http://localhost:8080`.

```bash
cd ../server && ./mvnw spring-boot:run
cd ../client && npm run dev -- --port 3001
```

The `.env` file of the backend supplies `API_FOOTBALL_KEY`; without a key, searches fall back to the
six demo players and the UI shows a clear "Démonstration" badge.

## The two modes

### Mode 1 — real player

1. Pick a league (Premier League, La Liga, Serie A, Bundesliga, Ligue 1) and type a name
   (3 characters minimum).
2. `GET /api/players/search` lists matching players.
3. Selecting a player calls `GET /api/players/{id}/characteristics` and displays:
   - the raw aggregated statistics (matches, minutes, goals, shots, dribbles, duels, competition);
   - `finition`, `dribble` and `physique`, computed from the statistics, with their formula and the
     detailed calculation;
   - the three membership curves of every characteristic;
   - the striker score from `POST /api/evaluate` (Mamdani inference, centroid defuzzification);
   - the activated rules, strongest first, with their membership degree.

`vitesse`, `positionnement` and `appels` cannot be derived from the raw statistics: they stay manual
and start at 50. Computed characteristics are locked; manual ones remain adjustable.

The source badge tells where the data comes from: `API-Football`, `Cache local` or `Démonstration`.

Once a score is displayed, **Expliquer le score** calls `POST /api/explain`. The explanation is
labelled **IA (cloud)** when the free cloud LLM answered, **IA (locale)** when Ollama answered, or
**règles** when the backend fell back to a deterministic explanation. The model only explains the
score: it never changes it.

### Mode 2 — custom player

Six free sliders, quick presets, and the ability to add or remove characteristics. The same engine
is evaluated.

## Quality checks

```bash
npm run lint
npm run build
```
