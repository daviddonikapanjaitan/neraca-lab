"use client"

import { useEffect, useMemo, useState } from "react"
import Link from "next/link"
import {
  ActivityIcon,
  ArrowLeftIcon,
  CircleAlertIcon,
  GaugeIcon,
  LoaderIcon,
  ScaleIcon,
  TrendingUpIcon,
} from "lucide-react"

import {
  EquityChart,
  FeatureChart,
  HistogramChart,
  ProbabilityChart,
  QqChart,
  QqOverlay,
  RegimeReturnChart,
  RegimeTimeline,
  RobustnessHeatmap,
  RobustnessShareChart,
  TailRiskChart,
  VariantDots,
} from "@/components/quant/hmm-charts"
import { StatusBadge, VerdictBadge } from "@/components/quant/hmm-home"
import { StatTile } from "@/components/stat-tile"
import { buttonVariants } from "@/components/ui/button"
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from "@/components/ui/card"
import { Select, SelectContent, SelectItem, SelectTrigger, SelectValue } from "@/components/ui/select"
import { Table, TableBody, TableCell, TableHead, TableHeader, TableRow } from "@/components/ui/table"
import { Tabs, TabsContent, TabsList, TabsTrigger } from "@/components/ui/tabs"
import { requestJson } from "@/lib/client-api"
import { formatDate, formatNumber, formatTimestamp } from "@/lib/format"
import {
  QUANT_HMM_HREF,
  REGIME_TEXT,
  isActive,
  mapLabel,
  nino,
  num,
  pct,
  pValue,
  pts,
  signedPct,
  strategyColors,
  toneOf,
  type HmmResult,
  type HmmRun,
  type HmmRunDetail,
  type PeriodKey,
  type RegimeName,
} from "@/lib/quant"
import { cn } from "@/lib/utils"

const POLL_MS = 2500

const TABS = [
  { value: "summary", label: "Model summary" },
  { value: "backtest", label: "Backtest" },
  { value: "regimes", label: "Regimes" },
  { value: "robustness", label: "Robustness" },
  { value: "distribution", label: "Distribution" },
  { value: "tail", label: "Q-Q & tail risk" },
]

function PeriodSelect({
  result,
  value,
  onChange,
  only,
}: {
  result: HmmResult
  value: PeriodKey
  onChange: (p: PeriodKey) => void
  only?: PeriodKey[]
}) {
  const items = result.periods
    .filter((p) => p.days > 0 && (!only || only.includes(p.key)))
    .map((p) => ({ value: p.key, label: p.key === "EX_LAST_YEAR" ? `${p.label} (without the last year)` : p.label }))
  return (
    <Select items={items} value={value} onValueChange={(v) => v && onChange(v as PeriodKey)}>
      <SelectTrigger aria-label="Period" className="min-w-[200px]">
        <SelectValue />
      </SelectTrigger>
      <SelectContent>
        {items.map((i) => (
          <SelectItem key={i.value} value={i.value}>
            {i.label}
          </SelectItem>
        ))}
      </SelectContent>
    </Select>
  )
}

function MapSelect({ maps, value, onChange }: { maps: string[]; value: string; onChange: (m: string) => void }) {
  const items = maps.map((m) => ({ value: m, label: mapLabel(m) }))
  return (
    <Select items={items} value={value} onValueChange={(v) => v && onChange(String(v))}>
      <SelectTrigger aria-label="Map" className="min-w-[160px]">
        <SelectValue />
      </SelectTrigger>
      <SelectContent>
        {items.map((i) => (
          <SelectItem key={i.value} value={i.value}>
            {i.label}
          </SelectItem>
        ))}
      </SelectContent>
    </Select>
  )
}

function Regime({ value }: { value: string | null | undefined }) {
  if (!value) return <span className="text-muted-foreground">—</span>
  return <span className={cn("font-medium", REGIME_TEXT[value as RegimeName])}>{value}</span>
}

/** One HMM run: its progress while queued / training, then the result in six tabs. */
export function HmmReport({ initial }: { initial: HmmRunDetail }) {
  const [data, setData] = useState<HmmRunDetail>(initial)
  const [error, setError] = useState<string | null>(null)
  const run = data.run

  useEffect(() => {
    if (!isActive(data.run.status)) return
    const timer = setTimeout(async () => {
      try {
        const { body } = await requestJson<HmmRunDetail>(`/api/quant/hmm/runs/${data.run.runId}`)
        setData(body)
        setError(null)
      } catch {
        setError("Cannot refresh the run; trying again")
        setData((d) => ({ ...d }))
      }
    }, POLL_MS)
    return () => clearTimeout(timer)
  }, [data])

  return (
    <>
      <div className="flex flex-wrap items-start justify-between gap-3">
        <div className="flex flex-col gap-1">
          <Link href={QUANT_HMM_HREF} className={buttonVariants({ variant: "link", size: "xs", className: "w-fit px-0" })}>
            <ArrowLeftIcon />
            All models and runs
          </Link>
          <h1 className="text-xl font-semibold tracking-tight">
            {nino(run.modelName)} on {run.asset}
          </h1>
          <p className="text-sm text-muted-foreground">
            {run.assetKind === "INDEX" ? "Index (price)" : run.basis === "TOTAL_RETURN" ? "Stock, total return" : "Stock, price only"} ·{" "}
            {run.robustness ? "with the robustness grid" : "without robustness"} · started {formatTimestamp(run.createdAt)}
            {run.requestedBy && ` by ${run.requestedBy}`}
            {run.durationSeconds !== null && ` · ${run.durationSeconds} s`}
          </p>
        </div>
        <div className="flex items-center gap-2">
          <StatusBadge run={run} />
          {data.result && <VerdictBadge level={data.result.summary.verdictLevel} />}
        </div>
      </div>

      {isActive(run.status) && <Progress run={run} />}
      {error && (
        <p role="alert" className="flex items-start gap-2 text-xs text-destructive">
          <CircleAlertIcon className="mt-px size-3.5 shrink-0" />
          {error}
        </p>
      )}
      {run.status === "FAILED" && (
        <Card>
          <CardHeader>
            <CardTitle className="flex items-center gap-2 text-destructive">
              <CircleAlertIcon className="size-4" />
              The training failed
            </CardTitle>
            <CardDescription>{run.error}</CardDescription>
          </CardHeader>
        </Card>
      )}
      {data.result && <Result result={data.result} />}
    </>
  )
}

function Progress({ run }: { run: HmmRun }) {
  return (
    <Card>
      <CardContent className="flex items-center gap-3 py-2 text-sm">
        <LoaderIcon className="size-4 animate-spin text-muted-foreground" />
        <div className="flex flex-col">
          <span className="font-medium">{run.status === "QUEUED" ? "Waiting in the queue" : "Training"}</span>
          <span className="text-xs text-muted-foreground">
            {run.stage}
            {run.durationSeconds !== null && ` · ${run.durationSeconds} s`}
          </span>
        </div>
      </CardContent>
    </Card>
  )
}

function Result({ result }: { result: HmmResult }) {
  const [tab, setTab] = useState("summary")
  const colors = useMemo(() => strategyColors(result.strategies), [result.strategies])
  return (
    <Tabs value={tab} onValueChange={(v) => setTab(String(v))}>
      <div className="-mx-1 overflow-x-auto px-1 pb-1">
        <TabsList>
          {TABS.map((t) => (
            <TabsTrigger key={t.value} value={t.value} className="px-2.5">
              {t.label}
            </TabsTrigger>
          ))}
        </TabsList>
      </div>
      <TabsContent value="summary" className="flex flex-col gap-4 pt-2">
        <SummaryTab result={result} />
      </TabsContent>
      <TabsContent value="backtest" className="flex flex-col gap-4 pt-2">
        <BacktestTab result={result} colors={colors} />
      </TabsContent>
      <TabsContent value="regimes" className="flex flex-col gap-4 pt-2">
        <RegimesTab result={result} />
      </TabsContent>
      <TabsContent value="robustness" className="flex flex-col gap-4 pt-2">
        <RobustnessTab result={result} />
      </TabsContent>
      <TabsContent value="distribution" className="flex flex-col gap-4 pt-2">
        <DistributionTab result={result} colors={colors} />
      </TabsContent>
      <TabsContent value="tail" className="flex flex-col gap-4 pt-2">
        <TailTab result={result} colors={colors} />
      </TabsContent>
    </Tabs>
  )
}

// ------------------------------------------------------------------ summary

function SummaryTab({ result }: { result: HmmResult }) {
  const s = result.summary
  const head = result.strategies.find((x) => x.key === s.headlineStrategy)
  const headMap = head?.map ?? result.settings.maps[0]
  const now = result.today.lastSignal[headMap]
  const stat = (strategy: string, period: PeriodKey) =>
    result.results.find((r) => r.strategy === strategy && r.period === period)
  const whole = result.periods.find((p) => p.key === "WHOLE")
  const ex = result.periods.find((p) => p.key === "EX_LAST_YEAR")
  const primary = (period: PeriodKey) => result.robustness?.summary.find((x) => x.scope === "primary" && x.period === period)
  return (
    <>
      <Card
        className={cn(
          s.verdictLevel === "PASS" ? "ring-emerald-500/40" : s.verdictLevel === "FAIL" ? "ring-rose-500/30" : "ring-amber-500/30"
        )}
      >
        <CardHeader>
          <CardTitle className="flex flex-wrap items-center gap-2">
            Verdict <VerdictBadge level={s.verdictLevel} />
          </CardTitle>
          <CardDescription className="text-sm text-foreground">{nino(s.verdict)}</CardDescription>
        </CardHeader>
        <CardContent className="flex flex-col gap-3 text-sm">
          <ul className="list-disc space-y-1 pl-5">
            {s.findings.map((f) => (
              <li key={f}>{nino(f)}</li>
            ))}
          </ul>
          <p className="text-xs text-muted-foreground">
            The test protocol: a rule earns attention only if it beats both buy-and-hold and SMA 200, after costs, out of
            sample, in most variants of the robustness grid - in the whole window and without the last year - and on IHSG
            and LQ45 as well.
          </p>
        </CardContent>
      </Card>

      <div className="grid gap-3 sm:grid-cols-2 xl:grid-cols-4">
        <StatTile
          label={`Regime now (${mapLabel(headMap)})`}
          value={<Regime value={now?.regime} />}
          hint={now ? `${nino(now.stateName)} p ${now.pState.toFixed(2)} · month ${formatDate(now.periodEnd)}, in force from ${formatDate(now.effective)}` : undefined}
          icon={ActivityIcon}
          tone={now?.regime === "BUY" ? "positive" : now?.regime === "SELL" ? "negative" : "muted"}
        />
        <StatTile
          label={`Exposure now: ${nino(head?.name)}`}
          value={pct(result.today.exposureNow[s.headlineStrategy], 0)}
          hint={`${result.asset.code} ${result.today.aboveSma ? "above" : "below"} its SMA 200 on ${formatDate(result.today.lastDay)}`}
          icon={GaugeIcon}
          tone="primary"
        />
        <StatTile
          label={`${whole?.label}: headline vs buy & hold`}
          value={
            <span>
              <span className={toneOf((stat(s.headlineStrategy, "WHOLE")?.cagr ?? 0) - (stat("bh", "WHOLE")?.cagr ?? 0))}>
                {signedPct(stat(s.headlineStrategy, "WHOLE")?.cagr)}
              </span>{" "}
              <span className="text-sm font-normal text-muted-foreground">vs {signedPct(stat("bh", "WHOLE")?.cagr)}</span>
            </span>
          }
          hint={`a year after costs; SMA 200 ${signedPct(stat("sma", "WHOLE")?.cagr)}`}
          icon={TrendingUpIcon}
          tone="muted"
        />
        <StatTile
          label={`${ex?.label}: variants beating buy & hold`}
          value={primary("EX_LAST_YEAR") ? pct(primary("EX_LAST_YEAR")?.beatBh, 0) : "not run"}
          hint={
            primary("EX_LAST_YEAR")
              ? `of ${primary("EX_LAST_YEAR")?.n}; median ${pts(primary("EX_LAST_YEAR")?.medianExcess)} a year`
              : "train with the robustness grid"
          }
          icon={ScaleIcon}
          tone="muted"
        />
      </div>

      <div className="grid gap-4 2xl:grid-cols-2">
        <Card>
          <CardHeader>
            <CardTitle>Today&apos;s standing</CardTitle>
            <CardDescription>
              The last month each map decided, and the exposure every strategy holds from the next trading day.
            </CardDescription>
          </CardHeader>
          <CardContent className="flex flex-col gap-4 overflow-x-auto px-0">
            <Table>
              <TableHeader>
                <TableRow>
                  <TableHead className="pl-4">Map</TableHead>
                  <TableHead>Month</TableHead>
                  <TableHead>State</TableHead>
                  <TableHead className="text-right">Probabilities</TableHead>
                  <TableHead className="pr-4">Regime</TableHead>
                </TableRow>
              </TableHeader>
              <TableBody>
                {Object.entries(result.today.lastSignal).map(([m, sig]) => (
                  <TableRow key={m}>
                    <TableCell className="pl-4">{mapLabel(m)}</TableCell>
                    <TableCell>
                      {formatDate(sig.periodEnd)}
                      <span className="block text-[11px] text-muted-foreground">
                        known {formatDate(sig.known)}, in force {formatDate(sig.effective)}
                      </span>
                    </TableCell>
                    <TableCell>{nino(sig.stateName)}</TableCell>
                    <TableCell className="text-right font-mono text-xs tabular-nums">
                      {sig.probs.map((p) => p.toFixed(2)).join(" / ")}
                    </TableCell>
                    <TableCell className="pr-4">
                      <Regime value={sig.regime} />
                      <span className="block text-[11px] text-muted-foreground">labels {sig.labels.join("/")}</span>
                    </TableCell>
                  </TableRow>
                ))}
              </TableBody>
            </Table>
            <Table>
              <TableHeader>
                <TableRow>
                  <TableHead className="pl-4">Strategy</TableHead>
                  <TableHead className="pr-4 text-right">Exposure from the next trading day</TableHead>
                </TableRow>
              </TableHeader>
              <TableBody>
                {result.strategies.map((st) => (
                  <TableRow key={st.key}>
                    <TableCell className="pl-4">{nino(st.name)}</TableCell>
                    <TableCell className="pr-4 text-right tabular-nums">{pct(result.today.exposureNow[st.key], 0)}</TableCell>
                  </TableRow>
                ))}
              </TableBody>
            </Table>
          </CardContent>
        </Card>

        <Card>
          <CardHeader>
            <CardTitle>Model and data</CardTitle>
            <CardDescription>{nino(result.settings.modelName)}</CardDescription>
          </CardHeader>
          <CardContent className="flex flex-col gap-4 overflow-x-auto text-sm">
            <dl className="grid grid-cols-[max-content_1fr] gap-x-4 gap-y-1 text-xs">
              <dt className="text-muted-foreground">Features</dt>
              <dd>
                {result.settings.featureSet}: {result.settings.featureLabels.map((l) => nino(l)).join(", ")}
              </dd>
              <dt className="text-muted-foreground">HMM</dt>
              <dd>
                Gaussian, diagonal covariance, {result.settings.states} states, sticky prior {result.settings.prior}, best
                of {result.settings.seeds} seeds; states ordered by RONI (state 0 {nino(result.settings.stateLow)}, state{" "}
                {result.settings.states - 1} {nino(result.settings.stateHigh)})
              </dd>
              <dt className="text-muted-foreground">Walk-forward</dt>
              <dd>
                {result.settings.refits} quarterly refits from {formatDate(result.settings.testStart)}, each on the months
                published before it; filtered probabilities; below {result.settings.pMin} probability = HOLD
              </dd>
              <dt className="text-muted-foreground">Asset</dt>
              <dd>
                {result.asset.code} · {result.asset.name} · {result.asset.basisLabel}; {formatNumber(result.asset.days, 0)}{" "}
                trading days {formatDate(result.asset.firstDate)} - {formatDate(result.asset.lastDate)}, last{" "}
                {formatNumber(result.asset.lastClose, 2)}
              </dd>
              <dt className="text-muted-foreground">Costs</dt>
              <dd>{pct(result.settings.cost, 2)} per unit of exposure traded; cash earns 0%</dd>
            </dl>
            <Table>
              <TableHeader>
                <TableRow>
                  <TableHead>Input</TableHead>
                  <TableHead>Months</TableHead>
                  <TableHead>Last published</TableHead>
                  <TableHead className="text-right">Latest</TableHead>
                </TableRow>
              </TableHeader>
              <TableBody>
                {result.data.map((d) => (
                  <TableRow key={d.feature}>
                    <TableCell>
                      {nino(d.label)}
                      <span className="block text-[11px] text-muted-foreground">{d.codes}</span>
                    </TableCell>
                    <TableCell className="text-xs">
                      {formatDate(d.firstMonth)} - {formatDate(d.lastMonth)}
                    </TableCell>
                    <TableCell className="text-xs">{formatDate(d.lastRelease)}</TableCell>
                    <TableCell className="text-right tabular-nums">{num(d.lastValue, 2)}</TableCell>
                  </TableRow>
                ))}
              </TableBody>
            </Table>
          </CardContent>
        </Card>
      </div>

      <div className="grid gap-4 xl:grid-cols-2">
        <Card>
          <CardHeader>
            <CardTitle>Caveats</CardTitle>
          </CardHeader>
          <CardContent>
            <ul className="list-disc space-y-1 pl-5 text-sm">
              {s.caveats.map((c) => (
                <li key={c}>{nino(c)}</li>
              ))}
            </ul>
          </CardContent>
        </Card>
        <Card>
          <CardHeader>
            <CardTitle>What the research found</CardTitle>
            <CardDescription>The notebook this model reproduces, on IHSG and LQ45</CardDescription>
          </CardHeader>
          <CardContent className="text-sm">{nino(s.researchVerdict)}</CardContent>
        </Card>
      </div>
    </>
  )
}

// ------------------------------------------------------------------ backtest

function BacktestTab({ result, colors }: { result: HmmResult; colors: Record<string, string> }) {
  const [period, setPeriod] = useState<PeriodKey>("WHOLE")
  const maps = result.settings.maps.filter((m) => result.daily.regimes[m])
  const [map, setMap] = useState(maps[0])
  const rows = result.results.filter((r) => r.period === period)
  const bh = rows.find((r) => r.strategy === "bh")
  return (
    <>
      <Card>
        <CardHeader>
          <CardTitle>Backtesting HMM result: growth of 1</CardTitle>
          <CardDescription>
            {formatDate(result.daily.dates[0])} - {formatDate(result.daily.dates[result.daily.dates.length - 1])}, log
            scale, after {pct(result.settings.cost, 2)} costs; decided at the close, held from the next day. Click a legend
            entry to hide it.
          </CardDescription>
        </CardHeader>
        <CardContent>
          <EquityChart result={result} colors={colors} />
        </CardContent>
      </Card>

      <Card>
        <CardHeader className="flex flex-row flex-wrap items-start justify-between gap-2">
          <div className="flex flex-col gap-1">
            <CardTitle>Results by period</CardTitle>
            <CardDescription>The whole window, each half, and without the last year (the protocol&apos;s four).</CardDescription>
          </div>
          <PeriodSelect result={result} value={period} onChange={setPeriod} />
        </CardHeader>
        <CardContent className="px-0">
          <div className="overflow-x-auto">
            <Table>
              <TableHeader>
                <TableRow>
                  <TableHead className="pl-4">Strategy</TableHead>
                  <TableHead className="text-right">CAGR</TableHead>
                  <TableHead className="text-right">vs B&amp;H</TableHead>
                  <TableHead className="text-right">Volatility</TableHead>
                  <TableHead className="text-right">Sharpe</TableHead>
                  <TableHead className="text-right">Max drawdown</TableHead>
                  <TableHead className="text-right">Calmar</TableHead>
                  <TableHead className="text-right">Exposure</TableHead>
                  <TableHead className="text-right">Trades</TableHead>
                  <TableHead className="pr-4 text-right">Growth of 1</TableHead>
                </TableRow>
              </TableHeader>
              <TableBody>
                {rows.map((r) => {
                  const st = result.strategies.find((x) => x.key === r.strategy)
                  const excess = r.cagr !== null && bh?.cagr != null ? r.cagr - bh.cagr : null
                  return (
                    <TableRow key={r.strategy}>
                      <TableCell className="pl-4">
                        <span className="flex items-center gap-2">
                          <span className="inline-block h-0.5 w-4 rounded" style={{ background: colors[r.strategy] }} aria-hidden />
                          {nino(st?.name)}
                        </span>
                      </TableCell>
                      <TableCell className="text-right tabular-nums">{signedPct(r.cagr)}</TableCell>
                      <TableCell className={cn("text-right tabular-nums", r.strategy === "bh" ? "text-muted-foreground" : toneOf(excess))}>
                        {r.strategy === "bh" ? "—" : pts(excess)}
                      </TableCell>
                      <TableCell className="text-right tabular-nums">{pct(r.vol)}</TableCell>
                      <TableCell className="text-right tabular-nums">{num(r.sharpe)}</TableCell>
                      <TableCell className="text-right tabular-nums">{pct(r.maxDd)}</TableCell>
                      <TableCell className="text-right tabular-nums">{num(r.calmar, 3)}</TableCell>
                      <TableCell className="text-right tabular-nums">{pct(r.exposure, 0)}</TableCell>
                      <TableCell className="text-right tabular-nums">{r.trades}</TableCell>
                      <TableCell className="pr-4 text-right tabular-nums">{num(r.growth, 3)}</TableCell>
                    </TableRow>
                  )
                })}
              </TableBody>
            </Table>
          </div>
        </CardContent>
      </Card>

      <Card>
        <CardHeader className="flex flex-row flex-wrap items-start justify-between gap-2">
          <div className="flex flex-col gap-1">
            <CardTitle>{result.asset.code} with the regime in force</CardTitle>
            <CardDescription>The price (log) and its SMA 200, shaded by the regime; the exposure of each rule below.</CardDescription>
          </div>
          {maps.length > 1 && <MapSelect maps={maps} value={map} onChange={setMap} />}
        </CardHeader>
        <CardContent>
          <RegimeTimeline result={result} colors={colors} map={map} />
        </CardContent>
      </Card>
    </>
  )
}

// ------------------------------------------------------------------ regimes

function RegimesTab({ result }: { result: HmmResult }) {
  const maps = result.settings.maps
  const [map, setMap] = useState(maps[0])
  const [period, setPeriod] = useState<PeriodKey>("WHOLE")
  const [allMonths, setAllMonths] = useState(false)
  const feats = result.settings.features
  const months = allMonths ? [...result.months].reverse() : [...result.months].reverse().slice(0, 24)
  const rr = result.regimeReturns.filter((r) => r.period === period)
  return (
    <>
      <Card>
        <CardHeader className="flex flex-row flex-wrap items-start justify-between gap-2">
          <div className="flex flex-col gap-1">
            <CardTitle>The model&apos;s inputs</CardTitle>
            <CardDescription>Monthly features by the month they describe, shaded by the regime the model gave.</CardDescription>
          </div>
          <MapSelect maps={maps} value={map} onChange={setMap} />
        </CardHeader>
        <CardContent>
          <FeatureChart result={result} map={map} />
        </CardContent>
      </Card>

      <Card>
        <CardHeader>
          <CardTitle>State probabilities</CardTitle>
        </CardHeader>
        <CardContent>
          <ProbabilityChart result={result} />
        </CardContent>
      </Card>

      <Card>
        <CardHeader className="flex flex-row flex-wrap items-start justify-between gap-2">
          <div className="flex flex-col gap-1">
            <CardTitle>{result.asset.code}&apos;s return by regime</CardTitle>
            <CardDescription>
              The asset&apos;s daily return (annualised) on the days each regime was in force, decided the day before. Does
              the asset really do worse in SELL? The t statistic says whether the difference is more than noise (|t| &gt; 2).
            </CardDescription>
          </div>
          <PeriodSelect result={result} value={period} onChange={setPeriod} only={["WHOLE", "EX_LAST_YEAR"]} />
        </CardHeader>
        <CardContent className="flex flex-col gap-4">
          <RegimeReturnChart result={result} period={period} />
          <Table>
            <TableHeader>
              <TableRow>
                <TableHead>Map</TableHead>
                <TableHead>Regime</TableHead>
                <TableHead className="text-right">Days</TableHead>
                <TableHead className="text-right">Share</TableHead>
                <TableHead className="text-right">Return a year</TableHead>
                <TableHead className="text-right">Volatility</TableHead>
                <TableHead className="text-right">t vs the rest</TableHead>
              </TableRow>
            </TableHeader>
            <TableBody>
              {rr.map((r) => (
                <TableRow key={r.map + r.regime}>
                  <TableCell>{mapLabel(r.map)}</TableCell>
                  <TableCell>
                    <Regime value={r.regime} />
                  </TableCell>
                  <TableCell className="text-right tabular-nums">{formatNumber(r.days, 0)}</TableCell>
                  <TableCell className="text-right tabular-nums">{pct(r.share, 0)}</TableCell>
                  <TableCell className={cn("text-right tabular-nums", toneOf(r.annReturn))}>{signedPct(r.annReturn)}</TableCell>
                  <TableCell className="text-right tabular-nums">{pct(r.annVol)}</TableCell>
                  <TableCell className="text-right tabular-nums">{num(r.tVsRest)}</TableCell>
                </TableRow>
              ))}
            </TableBody>
          </Table>
        </CardContent>
      </Card>

      <div className="grid gap-4 xl:grid-cols-2">
        <Card>
          <CardHeader>
            <CardTitle>What the states are</CardTitle>
            <CardDescription>
              State means in the features&apos; own units: the last refit ({formatDate(result.states.lastRefit)}) and the
              average of all refits; persistence = the chance of staying in the state next month.
            </CardDescription>
          </CardHeader>
          <CardContent className="flex flex-col gap-3 px-0">
            <div className="overflow-x-auto">
              <Table>
                <TableHeader>
                  <TableRow>
                    <TableHead className="pl-4">State</TableHead>
                    {Object.keys(result.states.labels).map((m) => (
                      <TableHead key={m}>{mapLabel(m)}</TableHead>
                    ))}
                    {feats.map((f, i) => (
                      <TableHead key={f} className="text-right">
                        {nino(result.settings.featureLabels[i])}
                      </TableHead>
                    ))}
                    <TableHead className="pr-4 text-right">Persistence</TableHead>
                  </TableRow>
                </TableHeader>
                <TableBody>
                  {result.states.names.map((n, s) => (
                    <TableRow key={s}>
                      <TableCell className="pl-4">
                        {s}: {nino(n)}
                      </TableCell>
                      {Object.entries(result.states.labels).map(([m, l]) => (
                        <TableCell key={m}>
                          <Regime value={l[s]} />
                        </TableCell>
                      ))}
                      {feats.map((f, j) => (
                        <TableCell key={f} className="text-right font-mono text-xs tabular-nums">
                          {num(result.states.meansLast[s][j])}
                          <span className="block text-muted-foreground">avg {num(result.states.meansAverage[s][j])}</span>
                        </TableCell>
                      ))}
                      <TableCell className="pr-4 text-right font-mono text-xs tabular-nums">
                        {num(result.states.persistenceLast[s], 3)}
                        <span className="block text-muted-foreground">avg {num(result.states.persistenceAverage[s], 3)}</span>
                      </TableCell>
                    </TableRow>
                  ))}
                </TableBody>
              </Table>
            </div>
            {Object.entries(result.states.learnedLabelCounts).map(([m, counts]) => (
              <p key={m} className="px-4 text-xs text-muted-foreground">
                {mapLabel(m)}: labels of the states (state 0 / 1 / ...) over the refits:{" "}
                {Object.entries(counts)
                  .sort((a, b) => b[1] - a[1])
                  .map(([l, n]) => `${l} in ${n}`)
                  .join(", ")}
                . A stable learned map would use one labelling.
              </p>
            ))}
          </CardContent>
        </Card>

        <Card>
          <CardHeader>
            <CardTitle>Quarterly fits</CardTitle>
            <CardDescription>
              Each refit trained in Java (EM, best of {result.settings.seeds} seeds) on the months published before it.
            </CardDescription>
          </CardHeader>
          <CardContent className="max-h-[420px] overflow-y-auto px-0">
            <Table>
              <TableHeader>
                <TableRow>
                  <TableHead className="pl-4">Refit</TableHead>
                  <TableHead className="text-right">Months</TableHead>
                  <TableHead className="text-right">Log-likelihood</TableHead>
                  <TableHead className="text-right">Seed</TableHead>
                  <TableHead className="text-right">Iterations</TableHead>
                  <TableHead className="pr-4 text-right">State means of RONI</TableHead>
                </TableRow>
              </TableHeader>
              <TableBody>
                {[...result.fits].reverse().map((f) => (
                  <TableRow key={f.refit}>
                    <TableCell className="pl-4">{formatDate(f.refit)}</TableCell>
                    <TableCell className="text-right tabular-nums">{f.trainMonths}</TableCell>
                    <TableCell className="text-right tabular-nums">{num(f.logLikelihood, 1)}</TableCell>
                    <TableCell className="text-right tabular-nums">{f.seed}</TableCell>
                    <TableCell className="text-right tabular-nums">
                      {f.iterations}
                      {!f.converged && <span className="text-amber-600"> (limit)</span>}
                    </TableCell>
                    <TableCell className="pr-4 text-right font-mono text-xs tabular-nums">
                      {f.means.map((m) => num(m[0], 2)).join(" / ")}
                    </TableCell>
                  </TableRow>
                ))}
              </TableBody>
            </Table>
          </CardContent>
        </Card>
      </div>

      <Card>
        <CardHeader className="flex flex-row flex-wrap items-start justify-between gap-2">
          <div className="flex flex-col gap-1">
            <CardTitle>Monthly regimes</CardTitle>
            <CardDescription>
              Newest first. A month takes effect on the first trading day after its data was published (decided at that
              close, held from the next day).
            </CardDescription>
          </div>
          <button type="button" onClick={() => setAllMonths((v) => !v)} className={buttonVariants({ variant: "outline", size: "sm" })}>
            {allMonths ? "Last 24 months" : `All ${result.months.length} months`}
          </button>
        </CardHeader>
        <CardContent className="px-0">
          <div className="overflow-x-auto">
            <Table>
              <TableHeader>
                <TableRow>
                  <TableHead className="pl-4">Month</TableHead>
                  <TableHead>Published</TableHead>
                  <TableHead>In force</TableHead>
                  {feats.map((f, i) => (
                    <TableHead key={f} className="text-right">
                      {nino(result.settings.featureLabels[i])}
                    </TableHead>
                  ))}
                  <TableHead className="text-right">Probabilities</TableHead>
                  {maps.map((m) => (
                    <TableHead key={m} className="last:pr-4">
                      {mapLabel(m)}
                    </TableHead>
                  ))}
                </TableRow>
              </TableHeader>
              <TableBody>
                {months.map((m) => (
                  <TableRow key={m.periodEnd}>
                    <TableCell className="pl-4">{formatDate(m.periodEnd)}</TableCell>
                    <TableCell className="text-xs">{formatDate(m.known)}</TableCell>
                    <TableCell className="text-xs">{formatDate(m.effective)}</TableCell>
                    {feats.map((f, i) => (
                      <TableCell key={f} className="text-right tabular-nums">
                        {num(m.features?.[i], 2)}
                      </TableCell>
                    ))}
                    <TableCell className="text-right font-mono text-xs tabular-nums">
                      {m.probs.map((p) => p.toFixed(2)).join(" / ")}
                    </TableCell>
                    {maps.map((mp) => (
                      <TableCell key={mp} className="last:pr-4">
                        <Regime value={m.regimes[mp]} />
                      </TableCell>
                    ))}
                  </TableRow>
                ))}
              </TableBody>
            </Table>
          </div>
        </CardContent>
      </Card>
    </>
  )
}

// ------------------------------------------------------------------ robustness

function RobustnessTab({ result }: { result: HmmResult }) {
  const rob = result.robustness
  const [period, setPeriod] = useState<PeriodKey>("EX_LAST_YEAR")
  const [metric, setMetric] = useState<"excess" | "ddBetter">("excess")
  const scopes = useMemo(() => (rob ? [...new Set(rob.summary.map((s) => s.scope))] : []), [rob])
  const [scope, setScope] = useState("primary")
  if (!rob) {
    return (
      <Card>
        <CardHeader>
          <CardTitle>Robustness was not run</CardTitle>
          <CardDescription>Train the model again with the robustness grid to see how its variants do.</CardDescription>
        </CardHeader>
      </Card>
    )
  }
  const scopeLabel = (s: string) => (s === "primary" ? "The model's own maps" : `${mapLabel(s)} only`)
  const summary = rob.summary.filter((s) => s.scope === scope)
  return (
    <>
      <Card>
        <CardHeader className="flex flex-row flex-wrap items-start justify-between gap-2">
          <div className="flex flex-col gap-1">
            <CardTitle>Robustness plots: share of variants beating the benchmarks</CardTitle>
            <CardDescription>
              {rob.variants} variants of the model&apos;s own maps ({rob.configurations} model configurations: feature sets x
              states x priors, each with every map and position rule). Reported as a distribution, never &quot;the best
              one&quot;. Fits: {rob.fitsTrained ?? 0} trained, {rob.fitsReused ?? 0} reused.
            </CardDescription>
          </div>
          {scopes.length > 1 && (
            <Select items={scopes.map((s) => ({ value: s, label: scopeLabel(s) }))} value={scope} onValueChange={(v) => v && setScope(String(v))}>
              <SelectTrigger aria-label="Variants" className="min-w-[200px]">
                <SelectValue />
              </SelectTrigger>
              <SelectContent>
                {scopes.map((s) => (
                  <SelectItem key={s} value={s}>
                    {scopeLabel(s)}
                  </SelectItem>
                ))}
              </SelectContent>
            </Select>
          )}
        </CardHeader>
        <CardContent className="flex flex-col gap-4">
          <RobustnessShareChart result={result} scope={scope} />
          <div className="overflow-x-auto">
            <Table>
              <TableHeader>
                <TableRow>
                  <TableHead>Period</TableHead>
                  <TableHead className="text-right">Variants</TableHead>
                  <TableHead className="text-right">Beat B&amp;H</TableHead>
                  <TableHead className="text-right">Beat SMA 200</TableHead>
                  <TableHead className="text-right">Beat both</TableHead>
                  <TableHead className="text-right">Median vs B&amp;H</TableHead>
                  <TableHead className="text-right">Worst</TableHead>
                  <TableHead className="text-right">Best</TableHead>
                  <TableHead className="text-right">Median drawdown vs B&amp;H</TableHead>
                </TableRow>
              </TableHeader>
              <TableBody>
                {summary.map((s) => (
                  <TableRow key={s.period}>
                    <TableCell>{result.periods.find((p) => p.key === s.period)?.label}</TableCell>
                    <TableCell className="text-right tabular-nums">{s.n}</TableCell>
                    <TableCell className="text-right tabular-nums">{pct(s.beatBh, 0)}</TableCell>
                    <TableCell className="text-right tabular-nums">{pct(s.beatSma, 0)}</TableCell>
                    <TableCell className="text-right tabular-nums">{pct(s.beatBoth, 0)}</TableCell>
                    <TableCell className={cn("text-right tabular-nums", toneOf(s.medianExcess))}>{pts(s.medianExcess)}</TableCell>
                    <TableCell className="text-right tabular-nums">{pts(s.worst)}</TableCell>
                    <TableCell className="text-right tabular-nums">{pts(s.best)}</TableCell>
                    <TableCell className={cn("text-right tabular-nums", toneOf(s.medianDdBetter))}>{pts(s.medianDdBetter)}</TableCell>
                  </TableRow>
                ))}
              </TableBody>
            </Table>
          </div>
        </CardContent>
      </Card>

      <Card>
        <CardHeader>
          <CardTitle>Median CAGR minus buy-and-hold by feature set and number of states</CardTitle>
          <CardDescription>Each cell: the median of its variants (priors x maps x rules). Blue beats buy-and-hold, red loses.</CardDescription>
        </CardHeader>
        <CardContent>
          <RobustnessHeatmap result={result} />
        </CardContent>
      </Card>

      <Card>
        <CardHeader className="flex flex-row flex-wrap items-start justify-between gap-2">
          <div className="flex flex-col gap-1">
            <CardTitle>Every variant</CardTitle>
            <CardDescription>By map and position rule; hover a dot for its settings and figures.</CardDescription>
          </div>
          <div className="flex flex-wrap gap-2">
            <Select
              items={[
                { value: "excess", label: "CAGR vs buy & hold" },
                { value: "ddBetter", label: "Max drawdown vs buy & hold" },
              ]}
              value={metric}
              onValueChange={(v) => v && setMetric(v as "excess" | "ddBetter")}
            >
              <SelectTrigger aria-label="Measure" className="min-w-[220px]">
                <SelectValue />
              </SelectTrigger>
              <SelectContent>
                <SelectItem value="excess">CAGR vs buy &amp; hold</SelectItem>
                <SelectItem value="ddBetter">Max drawdown vs buy &amp; hold</SelectItem>
              </SelectContent>
            </Select>
            <PeriodSelect result={result} value={period} onChange={setPeriod} />
          </div>
        </CardHeader>
        <CardContent>
          <VariantDots result={result} period={period} metric={metric} />
        </CardContent>
      </Card>

      <Card>
        <CardHeader>
          <CardTitle>Which choice matters</CardTitle>
          <CardDescription>The model&apos;s own variants grouped by one setting at a time.</CardDescription>
        </CardHeader>
        <CardContent className="px-0">
          <div className="overflow-x-auto">
            <Table>
              <TableHeader>
                <TableRow>
                  <TableHead className="pl-4">Setting</TableHead>
                  <TableHead>Value</TableHead>
                  {(["WHOLE", "EX_LAST_YEAR"] as PeriodKey[]).map((p) => (
                    <TableHead key={p} className="text-right last:pr-4">
                      {result.periods.find((x) => x.key === p)?.label}: beat B&amp;H · median
                    </TableHead>
                  ))}
                </TableRow>
              </TableHeader>
              <TableBody>
                {[...new Set(rob.byDimension.map((d) => `${d.dimension}|${d.value}`))].map((k) => {
                  const [dim, value] = k.split("|")
                  return (
                    <TableRow key={k}>
                      <TableCell className="pl-4 text-muted-foreground">{dim}</TableCell>
                      <TableCell>{dim === "map" ? mapLabel(value) : nino(value)}</TableCell>
                      {(["WHOLE", "EX_LAST_YEAR"] as PeriodKey[]).map((p) => {
                        const d = rob.byDimension.find((x) => x.dimension === dim && x.value === value && x.period === p)
                        return (
                          <TableCell key={p} className="text-right tabular-nums last:pr-4">
                            {d ? (
                              <>
                                {pct(d.beatBh, 0)} · <span className={toneOf(d.medianExcess)}>{pts(d.medianExcess)}</span>
                              </>
                            ) : (
                              "—"
                            )}
                          </TableCell>
                        )
                      })}
                    </TableRow>
                  )
                })}
              </TableBody>
            </Table>
          </div>
        </CardContent>
      </Card>
    </>
  )
}

// ------------------------------------------------------------------ distribution

function DistributionTab({ result, colors }: { result: HmmResult; colors: Record<string, string> }) {
  const names = Object.fromEntries(result.strategies.map((s) => [s.key, nino(s.name)]))
  return (
    <>
      <Card>
        <CardHeader>
          <CardTitle>Distribution plots: monthly returns against the normal</CardTitle>
          <CardDescription>
            Monthly returns after costs (cash months included) with the normal curve of the same mean and SD. Red dashed:
            the historical 5% VaR; gray dotted: the normal 5% VaR.
          </CardDescription>
        </CardHeader>
        <CardContent className="grid gap-4 md:grid-cols-2 2xl:grid-cols-3">
          {result.distribution.strategies.map((d) => (
            <div key={d.strategy} className="flex flex-col gap-1 rounded-lg border p-3">
              <p className="text-sm font-medium">{names[d.strategy]}</p>
              <HistogramChart dist={d} edges={result.distribution.binEdges} color={colors[d.strategy]} name={names[d.strategy]} />
              <p className="font-mono text-[11px] text-muted-foreground">
                {pct(d.cashMonths, 0)} months all cash · mean {signedPct(d.monthlyMean, 2)} · SD {pct(d.monthlySd, 2)} · skew{" "}
                {num(d.monthlySkew)} · excess kurtosis {num(d.monthlyExcessKurtosis)} · JB p {pValue(d.monthlyJbP)}
              </p>
            </div>
          ))}
        </CardContent>
      </Card>
      <Card>
        <CardHeader>
          <CardTitle>Distribution statistics</CardTitle>
          <CardDescription>
            Monthly and daily (invested days) shape. Excess kurtosis above 0 and a Jarque-Bera p below 0.05 mean fatter tails
            than the normal; &quot;≤ -10%&quot; compares the months that fell 10% or more with what the normal expects.
          </CardDescription>
        </CardHeader>
        <CardContent className="px-0">
          <div className="overflow-x-auto">
            <Table>
              <TableHeader>
                <TableRow>
                  <TableHead className="pl-4">Strategy</TableHead>
                  <TableHead className="text-right">Months</TableHead>
                  <TableHead className="text-right">Cash months</TableHead>
                  <TableHead className="text-right">Mean</TableHead>
                  <TableHead className="text-right">SD</TableHead>
                  <TableHead className="text-right">Skew</TableHead>
                  <TableHead className="text-right">Excess kurtosis</TableHead>
                  <TableHead className="text-right">JB p</TableHead>
                  <TableHead className="text-right">≤ -10% (normal)</TableHead>
                  <TableHead className="text-right">Daily skew</TableHead>
                  <TableHead className="pr-4 text-right">Daily excess kurtosis</TableHead>
                </TableRow>
              </TableHeader>
              <TableBody>
                {result.distribution.strategies.map((d) => (
                  <TableRow key={d.strategy}>
                    <TableCell className="pl-4">{names[d.strategy]}</TableCell>
                    <TableCell className="text-right tabular-nums">{d.months}</TableCell>
                    <TableCell className="text-right tabular-nums">{pct(d.cashMonths, 0)}</TableCell>
                    <TableCell className="text-right tabular-nums">{signedPct(d.monthlyMean, 2)}</TableCell>
                    <TableCell className="text-right tabular-nums">{pct(d.monthlySd, 2)}</TableCell>
                    <TableCell className="text-right tabular-nums">{num(d.monthlySkew)}</TableCell>
                    <TableCell className="text-right tabular-nums">{num(d.monthlyExcessKurtosis)}</TableCell>
                    <TableCell className="text-right tabular-nums">{pValue(d.monthlyJbP)}</TableCell>
                    <TableCell className="text-right tabular-nums">
                      {d.monthsLeMinus10} ({num(d.normalExpectsLeMinus10, 1)})
                    </TableCell>
                    <TableCell className="text-right tabular-nums">{num(d.dailySkew)}</TableCell>
                    <TableCell className="pr-4 text-right tabular-nums">{num(d.dailyExcessKurtosis, 1)}</TableCell>
                  </TableRow>
                ))}
              </TableBody>
            </Table>
          </div>
        </CardContent>
      </Card>
    </>
  )
}

// ------------------------------------------------------------------ Q-Q and tail risk

function TailTab({ result, colors }: { result: HmmResult; colors: Record<string, string> }) {
  const names = Object.fromEntries(result.strategies.map((s) => [s.key, nino(s.name)]))
  return (
    <>
      <Card>
        <CardHeader>
          <CardTitle>QQ plots: daily returns on invested days</CardTitle>
          <CardDescription>
            Against the normal distribution (Filliben quantiles, as scipy&apos;s probplot): points off the line in the
            corners are fatter tails than the normal.
          </CardDescription>
        </CardHeader>
        <CardContent className="grid gap-4 md:grid-cols-2 2xl:grid-cols-3">
          {result.distribution.strategies.map((d) => (
            <div key={d.strategy} className="flex flex-col gap-1 rounded-lg border p-3">
              <p className="text-sm font-medium">
                {names[d.strategy]} <span className="text-xs font-normal text-muted-foreground">({formatNumber(d.investedDays, 0)} days invested)</span>
              </p>
              <QqChart dist={d} color={colors[d.strategy]} name={names[d.strategy]} />
              <p className="font-mono text-[11px] text-muted-foreground">
                skew {num(d.dailySkew)} · excess kurtosis {num(d.dailyExcessKurtosis, 1)} · worst day {signedPct(d.worstDay)} · JB p{" "}
                {pValue(d.dailyJbP)}
              </p>
            </div>
          ))}
        </CardContent>
      </Card>

      <Card>
        <CardHeader>
          <CardTitle>All strategies on one Q-Q plot</CardTitle>
          <CardDescription>Daily returns in standard deviations of each strategy against the normal (the diagonal).</CardDescription>
        </CardHeader>
        <CardContent>
          <QqOverlay result={result} colors={colors} />
        </CardContent>
      </Card>

      <Card>
        <CardHeader>
          <CardTitle>Tail-risk plots</CardTitle>
          <CardDescription>
            Value at risk (5%) by the normal curve and from the actual months, the expected shortfall (the mean of the worst
            5% of months) and the worst month. Historical figures, never the normal VaR alone.
          </CardDescription>
        </CardHeader>
        <CardContent className="flex flex-col gap-4">
          <TailRiskChart result={result} />
          <div className="overflow-x-auto">
            <Table>
              <TableHeader>
                <TableRow>
                  <TableHead>Strategy</TableHead>
                  <TableHead className="text-right">5% VaR normal</TableHead>
                  <TableHead className="text-right">5% VaR actual</TableHead>
                  <TableHead className="text-right">ES 5% normal</TableHead>
                  <TableHead className="text-right">ES 5% actual</TableHead>
                  <TableHead className="text-right">Worst month</TableHead>
                  <TableHead className="text-right">Best month</TableHead>
                  <TableHead className="text-right">Worst day</TableHead>
                </TableRow>
              </TableHeader>
              <TableBody>
                {result.distribution.strategies.map((d) => (
                  <TableRow key={d.strategy}>
                    <TableCell>{names[d.strategy]}</TableCell>
                    <TableCell className="text-right tabular-nums">{signedPct(d.var5Normal)}</TableCell>
                    <TableCell className="text-right tabular-nums">{signedPct(d.var5Historical)}</TableCell>
                    <TableCell className="text-right tabular-nums">{signedPct(d.es5Normal)}</TableCell>
                    <TableCell className="text-right tabular-nums">{signedPct(d.es5Historical)}</TableCell>
                    <TableCell className="text-right tabular-nums">
                      {signedPct(d.worstMonth)} <span className="text-xs text-muted-foreground">({d.worstMonthDate})</span>
                    </TableCell>
                    <TableCell className="text-right tabular-nums">{signedPct(d.bestMonth)}</TableCell>
                    <TableCell className="text-right tabular-nums">{signedPct(d.worstDay)}</TableCell>
                  </TableRow>
                ))}
              </TableBody>
            </Table>
          </div>
        </CardContent>
      </Card>
    </>
  )
}
