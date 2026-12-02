// Quant pages (backend QuantHmmController, /api/v1/quant/hmm): HMM - hidden Markov model regimes trained by the Java
// backend (the El Nino / La Nina models of the research notebooks 9 and 10, more later); GARCH and Backtest come
// later. Shared by the sidebar, the breadcrumb and the pages. Research only: no score uses it.

export const QUANT_HREF = "/quant"
export const QUANT_HMM_HREF = "/quant/hmm"
export const QUANT_GARCH_HREF = "/quant/garch"
export const QUANT_BACKTEST_HREF = "/quant/backtest"

export const QUANT_SECTIONS: { title: string; href: string; later?: boolean }[] = [
  { title: "HMM", href: QUANT_HMM_HREF },
  { title: "GARCH (Later)", href: QUANT_GARCH_HREF, later: true },
  { title: "Backtest (Later)", href: QUANT_BACKTEST_HREF, later: true },
]

export function hmmRunHref(id: string): string {
  return `${QUANT_HMM_HREF}/${encodeURIComponent(id)}`
}

// ------------------------------------------------------------------ API types

/** One HMM model of the list. */
export type HmmModel = {
  code: string
  name: string
  summary: string
  description: string
  source: string
  /** RESEARCH or REJECTED (the research verdict; no model has a vote in the app) */
  status: string
  researchVerdict: string
  featureSet: string
  features: string[]
  featureLabels: string[]
  featureSeries: string[]
  states: number
  prior: number
  seeds: number
  maps: string[]
  strategies: string[]
  featureSets: string[]
  gridStates: number[]
  gridPriors: number[]
  gridRules: string[]
  variantsPerAsset: number
  runs: number
  lastRunId: string | null
}

export type HmmAsset = {
  kind: "INDEX" | "STOCK"
  code: string
  name: string
  sector: string | null
  firstDate: string | null
  lastDate: string | null
  days: number | null
}

export type RunStatus = "QUEUED" | "RUNNING" | "SUCCEEDED" | "FAILED"

export type PeriodSummary = {
  label?: string
  headline?: number | null
  bh?: number | null
  sma?: number | null
  beatBh?: number | null
  beatBoth?: number | null
  variants?: number
}

export type RunSummary = {
  verdictLevel: "PASS" | "FAIL" | "UNTESTED"
  verdict: string
  headlineStrategy: string
  WHOLE?: PeriodSummary
  EX_LAST_YEAR?: PeriodSummary
  regime?: string
  state?: string
  probability?: number
  month?: string
  exposureNow?: number | null
}

export type HmmRun = {
  runId: string
  model: string
  modelName: string
  assetKind: "INDEX" | "STOCK"
  asset: string
  basis: "PRICE" | "TOTAL_RETURN"
  robustness: boolean
  status: RunStatus
  stage: string | null
  error: string | null
  requestedBy: string | null
  createdAt: string
  startedAt: string | null
  finishedAt: string | null
  lastDay: string | null
  durationSeconds: number | null
  summary: RunSummary | null
}

export type HmmRunList = { runs: HmmRun[]; queued: number; limits: { maxQueued: number; listLimit: number; testStart: string } }

export type HmmRunDetail = { run: HmmRun; result: HmmResult | null }

export function isActive(status: RunStatus): boolean {
  return status === "QUEUED" || status === "RUNNING"
}

// ------------------------------------------------------------------ the result (backend HmmResult, version 1)

export type Period = { key: PeriodKey; label: string; from: string; to: string | null; days: number }
export type PeriodKey = "WHOLE" | "FIRST_HALF" | "SECOND_HALF" | "EX_LAST_YEAR"

export type Strategy = {
  key: string
  name: string
  color: string
  kind: "BUY_AND_HOLD" | "SMA" | "HMM"
  map: string | null
  rule: string | null
  benchmark: boolean
}

export type StrategyStats = {
  strategy: string
  period: PeriodKey
  cagr: number | null
  vol: number | null
  sharpe: number | null
  maxDd: number | null
  calmar: number | null
  exposure: number | null
  trades: number
  growth: number | null
}

export type RegimeName = "BUY" | "HOLD" | "SELL"

export type MonthSignal = {
  periodEnd: string
  known: string
  effective: string | null
  state: number
  stateName: string
  pState: number
  probs: number[]
  regime: RegimeName
  labels: RegimeName[]
}

export type Variant = {
  features: string
  k: number
  prior: number
  map: string
  rule: string
  period: PeriodKey
  primary: boolean
  cagr: number | null
  excess: number | null
  excessSma: number | null
  maxDd: number | null
  ddBetter: number | null
  sharpe: number | null
  exposure: number | null
  trades: number
}

export type RobustSummary = {
  scope: string
  period: PeriodKey
  n: number
  beatBh: number | null
  beatSma: number | null
  beatBoth: number | null
  medianExcess: number | null
  worst: number | null
  best: number | null
  medianDdBetter: number | null
}

export type StrategyDistribution = {
  strategy: string
  months: number
  histogram: number[]
  monthly: number[]
  monthLabels: string[]
  cashMonths: number | null
  monthlyMean: number | null
  monthlySd: number | null
  monthlySkew: number | null
  monthlyExcessKurtosis: number | null
  monthlyJbP: number | null
  var5Normal: number | null
  var5Historical: number | null
  es5Normal: number | null
  es5Historical: number | null
  worstMonth: number | null
  worstMonthDate: string | null
  bestMonth: number | null
  monthsLeMinus10: number
  normalExpectsLeMinus10: number | null
  investedDays: number
  dailyMean: number | null
  dailySd: number | null
  dailySkew: number | null
  dailyExcessKurtosis: number | null
  dailyJbP: number | null
  worstDay: number | null
  qq: { theoretical: number[]; observed: number[]; slope: number | null; intercept: number | null; n: number }
}

export type HmmResult = {
  version: number
  settings: {
    modelCode: string
    modelName: string
    featureSet: string
    features: string[]
    featureLabels: string[]
    states: number
    prior: number
    seeds: number
    pMin: number
    cost: number
    testStart: string
    lastDay: string
    refits: number
    maps: string[]
    robustness: boolean
    stateLow: string
    stateHigh: string
  }
  asset: {
    kind: "INDEX" | "STOCK"
    code: string
    name: string
    basis: string
    basisLabel: string
    firstDate: string
    lastDate: string
    days: number
    lastClose: number
  }
  data: {
    feature: string
    label: string
    codes: string
    firstMonth: string
    lastMonth: string
    lastRelease: string | null
    lastValue: number | null
  }[]
  periods: Period[]
  strategies: Strategy[]
  results: StrategyStats[]
  states: {
    names: string[]
    labels: Record<string, RegimeName[]>
    meansLast: number[][]
    meansAverage: number[][]
    persistenceLast: number[]
    persistenceAverage: number[]
    lastRefit: string
    learnedLabelCounts: Record<string, Record<string, number>>
  }
  fits: {
    refit: string
    trainMonths: number
    lastTraining: string
    logLikelihood: number
    seed: number
    iterations: number
    converged: boolean
    means: number[][]
    persistence: number[]
  }[]
  months: {
    periodEnd: string
    known: string
    effective: string | null
    refit: string
    state: number
    pState: number
    probs: number[]
    regimes: Record<string, RegimeName>
    features: number[]
  }[]
  daily: {
    dates: string[]
    close: number[]
    sma200: (number | null)[]
    regimes: Record<string, (RegimeName | null)[]>
    exposure: Record<string, number[]>
    equity: Record<string, number[]>
  }
  regimeReturns: {
    map: string
    period: PeriodKey
    regime: RegimeName
    days: number
    share: number | null
    annReturn: number | null
    annVol: number | null
    tVsRest: number | null
  }[]
  robustness: {
    configurations: number
    variants: number
    rows: Variant[]
    summary: RobustSummary[]
    byDimension: {
      dimension: string
      value: string
      period: PeriodKey
      n: number
      beatBh: number | null
      beatSma: number | null
      medianExcess: number | null
    }[]
    heatmap: { period: PeriodKey; features: string; k: number; medianExcess: number | null }[]
    featureSets: string[]
    ks: number[]
    bhCagr: Record<string, number | null>
    smaCagr: Record<string, number | null>
    fitsTrained: number | null
    fitsReused: number | null
  } | null
  distribution: { binEdges: number[]; strategies: StrategyDistribution[] }
  today: {
    lastDay: string
    lastClose: number
    sma200: number | null
    aboveSma: boolean
    lastSignal: Record<string, MonthSignal>
    exposureNow: Record<string, number>
    latestFeatures: Record<string, number>
    latestFeatureMonths: Record<string, string>
  }
  summary: {
    verdict: string
    verdictLevel: "PASS" | "FAIL" | "UNTESTED"
    findings: string[]
    caveats: string[]
    researchVerdict: string
    headlineStrategy: string
  }
}

// ------------------------------------------------------------------ presentation

/**
 * Strategy colours: the benchmarks neutral (buy-and-hold in the text ink, SMA 200 gray), the HMM rules from the app's
 * validated categorical order (--series-1 .. 4, fixed order by the model's strategy list, never by rank).
 */
export function strategyColors(strategies: Strategy[]): Record<string, string> {
  const out: Record<string, string> = {}
  let n = 0
  for (const s of strategies) {
    if (s.kind === "BUY_AND_HOLD") out[s.key] = "var(--foreground)"
    else if (s.kind === "SMA") out[s.key] = "var(--series-cash)"
    else out[s.key] = `var(--series-${[1, 2, 3, 4, 7, 5][n++ % 6]})`
  }
  return out
}

/** Regime colours (always shown with their name): BUY green, HOLD amber, SELL red. */
export const REGIME_COLOR: Record<RegimeName, string> = {
  BUY: "#1baf7a",
  HOLD: "#eda100",
  SELL: "#e34948",
}

export const REGIME_TEXT: Record<RegimeName, string> = {
  BUY: "text-emerald-700 dark:text-emerald-400",
  HOLD: "text-amber-700 dark:text-amber-400",
  SELL: "text-rose-700 dark:text-rose-400",
}

export const MAP_LABEL: Record<string, string> = {
  fixed: "Fixed map",
  inverted: "Inverted map",
  learned: "Learned map",
}

export function mapLabel(key: string | null | undefined): string {
  return key ? (MAP_LABEL[key] ?? key) : ""
}

/** "El Nino" -> "El Niño" for display (the backend keeps ASCII). */
export function nino(text: string | null | undefined): string {
  return (text ?? "").replace(/El Nino/g, "El Niño").replace(/La Nina/g, "La Niña")
}

/** 0.0123 -> "+1.2%" */
export function signedPct(v: number | null | undefined, digits = 1): string {
  if (v === null || v === undefined || !Number.isFinite(v)) return "—"
  const s = (v * 100).toFixed(digits)
  // a value that rounds to zero is shown without a sign ("0.0%", not "-0.0%")
  if (Number(s) === 0) return `${(0).toFixed(digits)}%`
  return `${v > 0 ? "+" : ""}${s}%`
}

/** 0.0123 -> "1.2%" */
export function pct(v: number | null | undefined, digits = 1): string {
  if (v === null || v === undefined || !Number.isFinite(v)) return "—"
  return `${(v * 100).toFixed(digits)}%`
}

/** 0.0123 -> "+1.2 pts" */
export function pts(v: number | null | undefined, digits = 1): string {
  if (v === null || v === undefined || !Number.isFinite(v)) return "—"
  const s = (v * 100).toFixed(digits)
  if (Number(s) === 0) return `${(0).toFixed(digits)} pts`
  return `${v > 0 ? "+" : ""}${s} pts`
}

export function num(v: number | null | undefined, digits = 2): string {
  if (v === null || v === undefined || !Number.isFinite(v)) return "—"
  return v.toFixed(digits)
}

/** A p-value: "< 0.001" below 0.001. */
export function pValue(v: number | null | undefined): string {
  if (v === null || v === undefined || !Number.isFinite(v)) return "—"
  return v < 0.001 ? "< 0.001" : v.toFixed(3)
}

export function toneOf(v: number | null | undefined): string {
  if (v === null || v === undefined || !Number.isFinite(v) || Math.abs(v) < 1e-9) return "text-muted-foreground"
  return v > 0 ? "text-emerald-700 dark:text-emerald-400" : "text-rose-700 dark:text-rose-400"
}

/** "2026-11-13" -> its UTC midnight in ms. */
export function toMs(iso: string): number {
  const [y, m, d] = iso.slice(0, 10).split("-").map(Number)
  return Date.UTC(y, m - 1, d)
}

const MONTHS = ["Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec"]

/** ms -> "Mar 2020" */
export function monthLabel(ms: number): string {
  const d = new Date(ms)
  return `${MONTHS[d.getUTCMonth()]} ${d.getUTCFullYear()}`
}

/** ms -> "2020" */
export function yearLabel(ms: number): string {
  return String(new Date(ms).getUTCFullYear())
}
