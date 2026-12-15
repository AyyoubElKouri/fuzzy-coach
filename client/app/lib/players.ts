import demoData from "../data/demo-players.json";
import { BASE_CHARACTERISTIC_NAMES, type Characteristic } from "./fuzzy";

export const API_URL = process.env.NEXT_PUBLIC_API_URL ?? "http://localhost:8080";

export interface DemoPlayer {
  id: string;
  name: string;
  club: string;
  position: string;
  age: number;
  characteristics: Record<string, number>;
}

export const DEMO_PLAYERS: DemoPlayer[] = demoData.players;

export const DEMO_DISCLAIMER: string = demoData.disclaimer;

export interface PlayerSummary {
  id: string;
  name: string;
  club: string;
  position: string;
  age: number | null;
  nationality: string | null;
  photo: string | null;
}

export interface PlayerStatistics {
  appearances: number;
  minutes: number;
  goals: number;
  shotsOnTarget: number;
  shotsTotal: number;
  goalsPer90: number;
  shotAccuracy: number;
  dribblesSucceeded: number;
  dribblesAttempted: number;
  dribblesPer90: number;
  dribbleSuccessRate: number;
  duelsWon: number;
  duelsTotal: number;
  duelsWonRate: number;
  league: string;
}

export interface CharacteristicView {
  name: string;
  value: number | null;
  formula: string;
  calculation: string;
  manual: boolean;
}

export interface PlayerSearchResult {
  source: string;
  message: string;
  players: PlayerSummary[];
}

export interface PlayerCharacteristicsResult {
  source: string;
  message: string;
  season: number | null;
  player: PlayerSummary;
  statistics: PlayerStatistics | null;
  characteristics: CharacteristicView[];
}

export interface League {
  id: number;
  name: string;
}

export const DEFAULT_LEAGUE: League = { id: 140, name: "La Liga" };

export const SOURCE_LABELS: Record<string, string> = {
  "api-football": "API-Football",
  cache: "Cache local",
  demo: "Démonstration",
};

export const SOURCE_BADGES: Record<string, string> = {
  "api-football":
    "bg-emerald-100 text-emerald-700 dark:bg-emerald-500/15 dark:text-emerald-300",
  cache: "bg-sky-100 text-sky-700 dark:bg-sky-500/15 dark:text-sky-300",
  demo: "bg-amber-100 text-amber-700 dark:bg-amber-500/15 dark:text-amber-300",
};

/**
 * Turns a demo player's illustrative notes into editable characteristics.
 *
 * @param player selected demo player
 * @returns one characteristic per base slider, defaulting to 50 when missing
 */
export function characteristicsFromPlayer(player: DemoPlayer): Characteristic[] {
  return BASE_CHARACTERISTIC_NAMES.map((name) => ({
    id: name,
    name,
    value: player.characteristics[name] ?? 50,
  }));
}

/**
 * Turns the API characteristics into editable sliders.
 *
 * <p>Computed characteristics keep their value and expose the formula; manual characteristics
 * start at 50 when the API has no value for them.
 *
 * @param result characteristics returned by the backend
 * @returns one characteristic per engine input, in display order
 */
export function characteristicsFromResult(
  result: PlayerCharacteristicsResult,
): Characteristic[] {
  return BASE_CHARACTERISTIC_NAMES.map((name) => {
    const view = result.characteristics.find((candidate) => candidate.name === name);

    return {
      id: name,
      name,
      value: view?.value ?? 50,
      formula: view?.formula,
      calculation: view?.calculation,
      manual: view?.manual ?? true,
    };
  });
}

const REQUEST_TIMEOUT_MS = 30_000;

async function get(url: string): Promise<Response> {
  try {
    return await fetch(url, { signal: AbortSignal.timeout(REQUEST_TIMEOUT_MS) });
  } catch (failure) {
    if (failure instanceof DOMException && failure.name === "TimeoutError") {
      throw new Error(
        "Le backend ne répond pas (délai de 30 s dépassé). Vérifiez qu'il est démarré.",
      );
    }

    throw failure instanceof Error ? failure : new Error("Requête impossible");
  }
}

async function readJson<T>(response: Response): Promise<T> {
  const data: unknown = await response.json();

  if (!response.ok) {
    const message =
      typeof data === "object" && data !== null && "error" in data
        ? String((data as { error: unknown }).error)
        : "Requête impossible";

    throw new Error(message);
  }

  return data as T;
}

/**
 * Loads the fixed league list exposed by the backend.
 *
 * @returns supported leagues
 */
export async function fetchLeagues(): Promise<League[]> {
  const response = await get(`${API_URL}/api/leagues`);

  return readJson<League[]>(response);
}

/**
 * Searches real players by name inside one league.
 *
 * @param name full or partial name, at least three characters
 * @param league API-Football league identifier
 * @returns matching players and the data source
 */
export async function searchPlayers(name: string, league: number): Promise<PlayerSearchResult> {
  const query = new URLSearchParams({ name, league: String(league) });
  const response = await get(`${API_URL}/api/players/search?${query.toString()}`);

  return readJson<PlayerSearchResult>(response);
}

/**
 * Loads a player's statistics and normalized characteristics.
 *
 * @param id player identifier, either an API id or a demo slug
 * @returns characteristics, raw statistics and the data source
 */
export async function fetchPlayerCharacteristics(
  id: string,
): Promise<PlayerCharacteristicsResult> {
  const response = await get(
    `${API_URL}/api/players/${encodeURIComponent(id)}/characteristics`,
  );

  return readJson<PlayerCharacteristicsResult>(response);
}
