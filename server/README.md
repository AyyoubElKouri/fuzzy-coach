# Fuzzy Coach — backend

Spring Boot API for the avant-centre fuzzy evaluation.

## API-Football

Real player data comes from [API-Football](https://www.api-football.com/) v3. The integration is
**backend only**: the key travels in the `x-apisports-key` header and is never sent to the browser.

### Configuration

| Variable | Default | Role |
|---|---|---|
| `API_FOOTBALL_KEY` | empty | API key (required to query real players) |
| `API_FOOTBALL_SEASON` | `2024` | Season requested from the API |
| `API_FOOTBALL_CACHE_PATH` | `data/api-football-cache.json` | Local JSON cache |

The defaults live in `src/main/resources/application.properties`. The cache file and `.env` are
ignored by git: never commit a key.

### Local `.env` file (recommended)

`server/.env` is loaded automatically by Spring Boot (`spring.config.import`). Fill it with:

```properties
API_FOOTBALL_KEY=ta_clé_ici
API_FOOTBALL_SEASON=2024
```

No quotes and no `export` prefix. `server/.env.example` is the tracked template; `server/.env` itself
is git-ignored. An OS environment variable still takes precedence over `.env`.

### Free plan

The free plan gives **100 requests per day and 10 per minute**, with all endpoints but limited
history. As of December 2026, the accepted seasons are **2022 to 2024**; the current season requires
a paid plan. Override `API_FOOTBALL_SEASON` if your account exposes another season.

Every request is cached locally:

- searches: 7 days (`fuzzycoach.api-football.search-ttl`), keyed by **name + league + season** ;
- player statistics: 24 hours (`fuzzycoach.api-football.statistics-ttl`).

A search performs **exactly one API request** the first time. API-Football requires `league` and
`season` next to `search`, so the backend always sends them; the same name in another league or
season uses another cache entry. A fresh cache entry (7 days) is served **without any API call**, so
repeating a search costs nothing.

If the API fails, the backend uses a fresh cache entry, then a stale one, then the six illustrative
demo players. The response always says where the data came from (`api-football`, `cache`, `demo`)
and explains any fallback in French.

## Endpoints

### `GET /api/players/search?name=...&league=...`

Searches players by name (at least 3 characters) inside one league.

| Parameter | Required | Default | Description |
|---|---|---|---|
| `name` | yes | — | full or partial player name, 3 characters minimum |
| `league` | no | `140` (La Liga) | API-Football league identifier |

Example: `/api/players/search?name=mbappe&league=140`.

```json
{
  "source": "api-football",
  "message": "Résultats API-Football (La Liga, saison 2024).",
  "players": [
    {
      "id": "123",
      "name": "Kylian Mbappé",
      "club": "Real Madrid",
      "position": "Attacker",
      "age": 26,
      "nationality": "France",
      "photo": "https://..."
    }
  ]
}
```

### `GET /api/leagues`

Returns the fixed league list used by the UI. **No API-Football request is made.**

```json
[
  {"id": 39, "name": "Premier League"},
  {"id": 140, "name": "La Liga"},
  {"id": 135, "name": "Serie A"},
  {"id": 78, "name": "Bundesliga"},
  {"id": 61, "name": "Ligue 1"}
]
```

### `GET /api/players/{id}/characteristics`

Loads one player's statistics, aggregates every competition of the season, then normalizes them to
0–100 characteristics. The normalizer only computes `finition`, `dribble` and `physique`; `vitesse`,
`positionnement` and `appels` are returned as manual characteristics (`manual: true`, `value: null`).

```json
{
  "source": "api-football",
  "message": "Statistiques API-Football (saison 2024) agrégées puis normalisées.",
  "season": 2024,
  "player": {"id": "123", "name": "Kylian Mbappé", "club": "Real Madrid", "position": "Attacker"},
  "statistics": {
    "appearances": 12,
    "minutes": 1080,
    "goals": 10,
    "goalsPer90": 0.83,
    "shotAccuracy": 50.0,
    "dribblesPer90": 2.92,
    "dribbleSuccessRate": 58.33,
    "duelsWonRate": 58.33
  },
  "characteristics": [
    {
      "name": "finition",
      "value": 60.0,
      "formula": "60 % buts/90 (0–0,80) + 40 % précision des tirs (20–60 %)",
      "calculation": "buts/90 : 0,83 → 100 ; ...",
      "manual": false
    }
  ]
}
```

Demo identifiers (search without a key) are readable slugs such as `lucas-moreau`.

### Errors

- `400` — invalid request, for example a search shorter than 3 characters or a non-positive league.
- `503` — no API key, no cache entry and no demo data for the requested real player.

## LLM explanation (cloud, then Ollama, then rules)

`POST /api/explain` explains an **already computed** score. The fuzzy engine is not called again and
the LLM cannot change the score: it only writes a French explanation (5 sentences maximum) from the
supplied characteristics and activated rules.

Providers are tried in this order:

1. **cloud LLM** — any provider compatible with the OpenAI `chat/completions` format (Groq, for
   example), called with `Authorization: Bearer $LLM_API_KEY`;
2. **local Ollama**, when enabled;
3. **deterministic rules** built from the activated rules.

A cloud provider with no `LLM_API_KEY` is skipped without any HTTP request. A `401`, a `429` (quota)
or a timeout only logs a clear warning on the backend: the browser still receives a normal
explanation from the next provider. The API key is never logged nor returned.

| Variable | Default | Role |
|---|---|---|
| `LLM_BASE_URL` | empty | OpenAI-compatible base URL, e.g. `https://api.groq.com/openai/v1` |
| `LLM_API_KEY` | empty | bearer key; without it no cloud call is made |
| `LLM_MODEL` | empty | model name, e.g. `llama-3.1-8b-instant` on Groq |
| `LLM_TIMEOUT` | `20s` | HTTP timeout of one cloud explanation |
| `OLLAMA_ENABLED` | `true` | set to `false` to skip the local provider |
| `OLLAMA_URL` | `http://localhost:11434` | Ollama base URL |
| `OLLAMA_MODEL` | `llama3.2` | model name (`ollama pull llama3.2`) |
| `OLLAMA_TIMEOUT` | `20s` | HTTP timeout of one local explanation |

Put the key in the environment or in the git-ignored `server/.env` file, never in a tracked file.

`source` tells which provider answered: `cloud`, `local`, or `regles` for the deterministic
fallback.

Request:

```json
{
  "player": "Kylian Mbappé",
  "score": 54.3,
  "characteristics": [
    {"name": "finition", "value": 96.25, "degrees": {"faible": 0.0, "moyen": 0.0, "fort": 1.0}}
  ],
  "rules": [
    {"characteristic": "finition", "term": "fort", "degree": 1.0}
  ]
}
```

Response:

```json
{
  "source": "cloud",
  "explanation": "Mbappé affiche une finition forte… Travaillez les duels…"
}
```

The prompt explicitly forbids inventing statistics, modifying the score, and exceeding five
sentences; the backend also truncates a longer answer to five sentences.

## Tests

```bash
./mvnw spotless:apply verify
```

The suite covers the normalizer, the API client against a local HTTP stub, the cache, the fallback
order, the cloud and Ollama explanation clients, and both explanation endpoints.
