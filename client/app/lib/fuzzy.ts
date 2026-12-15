export type TermName = "faible" | "moyen" | "fort";

/**
 * Output terms of the score. {@code excellent} is the only extra level: it lets the engine reward
 * a profile where every characteristic is close to 100, instead of saturating at {@code fort}.
 */
export type OutputTermName = TermName | "excellent";

export type MembershipType = "triangular" | "trapezoidal";

export interface MembershipDefinition {
  type: MembershipType;
  parameters: number[];
}

export interface TermDefinition<TName extends string = TermName> {
  name: TName;
  membership: MembershipDefinition;
}

export interface VariableDefinition {
  name: string;
  minimum: number;
  maximum: number;
  terms: TermDefinition<string>[];
}

export type AntecedentDefinition =
  | { variable: string; term: string }
  | { and: AntecedentDefinition[] }
  | { or: AntecedentDefinition[] };

export interface RuleDefinition {
  if: AntecedentDefinition;
  then: { variable: string; term: OutputTermName }[];
}

export interface EngineDefinition {
  inference: {
    type: "mamdani";
    and: "minimum";
    or: "maximum";
    not: "standard";
    defuzzifier: "centroid";
    resolution: number;
  };
  inputs: VariableDefinition[];
  outputs: VariableDefinition[];
  rules: RuleDefinition[];
}

export interface EvaluationRequest {
  engine: EngineDefinition;
  values: Record<string, number>;
}

export interface EvaluationResponse {
  score_striker: number;
}

export interface ApiError {
  error: string;
}

export interface Characteristic {
  id: string;
  name: string;
  value: number;
  formula?: string;
  calculation?: string;
  manual?: boolean;
  /** True when the user added this characteristic at runtime. */
  added?: boolean;
}

export interface RuleAntecedent {
  characteristic: string;
  term: string;
}

/**
 * One combined rule fired by the engine.
 *
 * <p>The antecedents are combined with AND (Mamdani minimum) or OR (Mamdani maximum);
 * {@code term} is the output term the rule concludes.
 */
export interface ActivatedRule {
  antecedents: RuleAntecedent[];
  operator: "ET" | "OU";
  term: OutputTermName;
  degree: number;
}

export interface ExplainCharacteristic {
  name: string;
  value: number;
  degrees: Record<TermName, number>;
}

export interface ExplainRule {
  characteristic: string;
  term: TermName;
  degree: number;
}

export interface ExplainRequest {
  player: string;
  score: number;
  characteristics: ExplainCharacteristic[];
  rules: ExplainRule[];
}

export type ExplainSource = "cloud" | "local" | "regles";

export interface ExplainResponse {
  source: ExplainSource;
  explanation: string;
}

export const EXPLAIN_SOURCE_LABELS: Record<ExplainSource, string> = {
  cloud: "IA (cloud)",
  local: "IA (locale)",
  regles: "règles",
};

export const TERM_NAMES: TermName[] = ["faible", "moyen", "fort"];

export const TERMS: TermDefinition[] = [
  {
    name: "faible",
    membership: { type: "trapezoidal", parameters: [0, 0, 25, 50] },
  },
  {
    name: "moyen",
    membership: { type: "triangular", parameters: [25, 50, 75] },
  },
  {
    name: "fort",
    membership: { type: "trapezoidal", parameters: [50, 75, 100, 100] },
  },
];

/**
 * Auxiliary predicate used only in rule antecedents.
 *
 * <p>It is not displayed and does not replace the three complementary membership functions: it
 * simply tells 75 (fort) apart from 100 (elite) so that a perfect profile can outrank a very good
 * one. The displayed terms keep their symmetry and their degrees still sum to 1.
 */
export const ELITE_TERM: TermDefinition<"elite"> = {
  name: "elite",
  membership: { type: "trapezoidal", parameters: [75, 100, 100, 100] },
};

/**
 * Second auxiliary predicate, used only in rule antecedents.
 *
 * <p>It is zero below 70 and reaches 1 at 75, so a single really strong characteristic can fire
 * the "fort" rule without making an average profile (around 55) look strong.
 */
export const HAUT_TERM: TermDefinition<"haut"> = {
  name: "haut",
  membership: { type: "trapezoidal", parameters: [70, 75, 100, 100] },
};

/**
 * Output terms of the score.
 *
 * <p>{@code fort} is triangular here (peak at 75), so an additional {@code excellent} rule can
 * shift the centroid upward for a perfect profile instead of being swallowed by a saturated
 * trapezoid.
 */
export const OUTPUT_TERMS: TermDefinition<OutputTermName>[] = [
  {
    name: "faible",
    membership: { type: "trapezoidal", parameters: [0, 0, 25, 50] },
  },
  {
    name: "moyen",
    membership: { type: "triangular", parameters: [25, 50, 75] },
  },
  {
    name: "fort",
    membership: { type: "triangular", parameters: [50, 75, 100] },
  },
  {
    name: "excellent",
    membership: { type: "trapezoidal", parameters: [75, 100, 100, 100] },
  },
];

const RULE_TERM_MEMBERSHIPS: Record<string, MembershipDefinition> = {
  faible: TERMS[0].membership,
  fort: TERMS[2].membership,
  elite: ELITE_TERM.membership,
  haut: HAUT_TERM.membership,
};

export const BASE_CHARACTERISTIC_NAMES = [
  "vitesse",
  "finition",
  "physique",
  "dribble",
  "positionnement",
  "appels",
] as const;

export const INITIAL_CHARACTERISTICS: Characteristic[] = BASE_CHARACTERISTIC_NAMES.map((name) => ({
  id: name,
  name,
  value: 50,
}));

/**
 * Evaluates one membership function at a crisp value.
 *
 * @param value crisp value between 0 and 100
 * @param definition membership function shape
 * @returns degree between 0 and 1
 */
export function membership(value: number, definition: MembershipDefinition): number {
  const [a, b, c, d] = definition.parameters;

  if (definition.type === "triangular") {
    return triangular(value, a, b, c);
  }

  return trapezoidal(value, a, b, c, d);
}

export function triangular(value: number, a: number, b: number, c: number): number {
  if (value < a || value > c) {
    return 0;
  }

  if (value === b) {
    return 1;
  }

  if (value < b) {
    return (value - a) / (b - a);
  }

  return (c - value) / (c - b);
}

export function trapezoidal(value: number, a: number, b: number, c: number, d: number): number {
  if (value < a || value > d) {
    return 0;
  }

  if (value >= b && value <= c) {
    return 1;
  }

  if (value < b) {
    return (value - a) / (b - a);
  }

  return (d - value) / (d - c);
}

/**
 * Returns the degree of every term for a crisp value.
 *
 * @param value crisp value between 0 and 100
 * @returns degrees indexed by term name
 */
export function degrees(value: number): Record<TermName, number> {
  return {
    faible: membership(value, TERMS[0].membership),
    moyen: membership(value, TERMS[1].membership),
    fort: membership(value, TERMS[2].membership),
  };
}

/**
 * Returns the term with the highest degree for a crisp value.
 *
 * @param value crisp value between 0 and 100
 * @returns the dominant term name
 */
export function dominantTerm(value: number): TermName {
  const current = degrees(value);

  return TERM_NAMES.reduce(
    (best, term) => (current[term] > current[best] ? term : best),
    TERM_NAMES[0],
  );
}

/**
 * Converts an avant-centre score into a qualitative level.
 *
 * @param score score between 0 and 100
 * @returns the matching term name
 */
export function scoreLevel(score: number): TermName {
  if (score < 40) {
    return "faible";
  }

  if (score <= 70) {
    return "moyen";
  }

  return "fort";
}

interface RuleBlueprint {
  mode: "all" | "any";
  antecedents: { variable: string; term: string }[];
  output: OutputTermName;
}

function allBlueprint(
  names: string[],
  term: string,
  output: OutputTermName,
): RuleBlueprint {
  return {
    mode: "all",
    antecedents: names.map((variable) => ({ variable, term })),
    output,
  };
}

function anyBlueprint(
  names: string[],
  term: string,
  output: OutputTermName,
): RuleBlueprint {
  return {
    mode: "any",
    antecedents: names.map((variable) => ({ variable, term })),
    output,
  };
}

function pairBlueprints(
  names: string[],
  term: string,
  output: OutputTermName,
): RuleBlueprint[] {
  const rules: RuleBlueprint[] = [];

  for (let left = 0; left < names.length; left += 1) {
    for (let right = left + 1; right < names.length; right += 1) {
      rules.push({
        mode: "all",
        antecedents: [
          { variable: names[left], term },
          { variable: names[right], term },
        ],
        output,
      });
    }
  }

  return rules;
}

/**
 * Builds the combined rules shared by the engine and the interface.
 *
 * <p>Rules mix several characteristics: all weak, all elite, at least one high, and every pair of
 * weak characteristics. A majority therefore outweighs a single characteristic, instead of every
 * characteristic voting alone. Rule count is {@code 3 + C(n, 2)}: 31 rules for 8 characteristics,
 * well under the 100-rule budget.
 *
 * @param names characteristic names, used as input variables
 * @returns rule blueprints in a stable order
 */
export function buildRuleBlueprints(names: string[]): RuleBlueprint[] {
  if (names.length === 0) {
    return [];
  }

  return [
    allBlueprint(names, "faible", "faible"),
    allBlueprint(names, "elite", "excellent"),
    anyBlueprint(names, "haut", "fort"),
    ...pairBlueprints(names, "faible", "faible"),
  ];
}

function activationDegree(rule: RuleBlueprint, values: Map<string, number>): number {
  if (rule.antecedents.length === 0) {
    return 0;
  }

  let degree = rule.mode === "any" ? 0 : 1;

  for (const antecedent of rule.antecedents) {
    const value = values.get(antecedent.variable);
    const definition = RULE_TERM_MEMBERSHIPS[antecedent.term];

    if (value === undefined || definition === undefined) {
      return 0;
    }

    const current = membership(value, definition);
    degree = rule.mode === "any" ? Math.max(degree, current) : Math.min(degree, current);
  }

  return degree;
}

/**
 * Lists the combined rules fired by the current characteristic values.
 *
 * <p>The activation degree is the Mamdani minimum (ET) or maximum (OU) over every antecedent,
 * exactly as the backend engine computes it.
 *
 * @param characteristics current characteristics and their values
 * @returns activated rules, strongest first
 */
export function activatedRules(characteristics: Characteristic[]): ActivatedRule[] {
  const values = new Map(
    characteristics.map((characteristic) => [characteristic.name, characteristic.value] as const),
  );

  return buildRuleBlueprints(characteristics.map((characteristic) => characteristic.name))
    .map((rule) => ({
      antecedents: rule.antecedents.map((antecedent) => ({
        characteristic: antecedent.variable,
        term: antecedent.term,
      })),
      operator: rule.mode === "any" ? ("OU" as const) : ("ET" as const),
      term: rule.output,
      degree: activationDegree(rule, values),
    }))
    .filter((rule) => rule.degree > 0)
    .sort((left, right) => right.degree - left.degree);
}

/**
 * Builds the explanation request sent to the backend.
 *
 * <p>The score is the one already computed by the engine: the LLM only explains it.
 *
 * @param player player name, or a custom-profile label
 * @param score score between 0 and 100
 * @param characteristics current characteristics and their values
 * @returns score, membership degrees and activated rules
 */
export function buildExplainRequest(
  player: string,
  score: number,
  characteristics: Characteristic[],
): ExplainRequest {
  return {
    player,
    score,
    characteristics: characteristics.map((characteristic) => ({
      name: characteristic.name,
      value: characteristic.value,
      degrees: degrees(characteristic.value),
    })),
    rules: activatedRules(characteristics).map((rule) => ({
      characteristic: rule.antecedents
        .map((antecedent) => antecedent.characteristic)
        .join(` ${rule.operator} `),
      term: rule.term === "excellent" ? "fort" : rule.term,
      degree: rule.degree,
    })),
  };
}

const SCORE_VARIABLE = "score_striker";

function cloneTerms<TName extends string>(
  terms: readonly TermDefinition<TName>[],
): TermDefinition<TName>[] {
  return terms.map((term) => ({
    name: term.name,
    membership: { ...term.membership, parameters: [...term.membership.parameters] },
  }));
}

function inputVariable(name: string): VariableDefinition {
  return {
    name,
    minimum: 0,
    maximum: 100,
    terms: [...cloneTerms(TERMS), ...cloneTerms([ELITE_TERM, HAUT_TERM])],
  };
}

function outputVariable(name: string): VariableDefinition {
  return {
    name,
    minimum: 0,
    maximum: 100,
    terms: cloneTerms(OUTPUT_TERMS),
  };
}

function toRuleDefinition(blueprint: RuleBlueprint): RuleDefinition {
  const [first, ...rest] = blueprint.antecedents;
  const condition: AntecedentDefinition =
    rest.length === 0
      ? first
      : blueprint.mode === "any"
        ? { or: [first, ...rest] }
        : { and: [first, ...rest] };

  return {
    if: condition,
    then: [{ variable: SCORE_VARIABLE, term: blueprint.output }],
  };
}

/**
 * Builds the Mamdani engine shared by one or more characteristics.
 *
 * @param names characteristic names, used as input variables
 * @returns a complete engine configuration accepted by the API
 */
export function buildEngine(names: string[]): EngineDefinition {
  return {
    inference: {
      type: "mamdani",
      and: "minimum",
      or: "maximum",
      not: "standard",
      defuzzifier: "centroid",
      resolution: 100,
    },
    inputs: names.map(inputVariable),
    outputs: [outputVariable(SCORE_VARIABLE)],
    rules: buildRuleBlueprints(names).map(toRuleDefinition),
  };
}

/**
 * Builds the request body sent to the evaluation API.
 *
 * @param characteristics current characteristics and their values
 * @returns engine configuration and input values
 */
export function buildRequest(characteristics: Characteristic[]): EvaluationRequest {
  return {
    engine: buildEngine(characteristics.map((characteristic) => characteristic.name)),
    values: Object.fromEntries(
      characteristics.map((characteristic) => [characteristic.name, characteristic.value]),
    ),
  };
}
