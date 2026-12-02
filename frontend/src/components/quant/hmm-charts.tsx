"use client"

import { useMemo, useState } from "react"
import {
  Area,
  AreaChart,
  Bar,
  BarChart,
  CartesianGrid,
  ComposedChart,
  Line,
  LineChart,
  ReferenceArea,
  ReferenceLine,
  Scatter,
  ScatterChart,
  Tooltip,
  XAxis,
  YAxis,
  ZAxis,
} from "recharts"

import { ChartContainer, type ChartConfig } from "@/components/ui/chart"
import {
  REGIME_COLOR,
  mapLabel,
  monthLabel,
  nino,
  num,
  pct,
  signedPct,
  toMs,
  yearLabel,
  type HmmResult,
  type PeriodKey,
  type RegimeName,
  type StrategyDistribution,
} from "@/lib/quant"
import { cn } from "@/lib/utils"

// ------------------------------------------------------------------ shared pieces

const AXIS_TICK = { fontSize: 11 }
const EMPTY_CONFIG = {} satisfies ChartConfig

function yearTicks(fromMs: number, toMsValue: number): number[] {
  const out: number[] = []
  const a = new Date(fromMs).getUTCFullYear()
  const b = new Date(toMsValue).getUTCFullYear()
  for (let y = a; y <= b; y++) {
    const t = Date.UTC(y, 0, 1)
    if (t >= fromMs && t <= toMsValue) out.push(t)
  }
  return out
}

function TipBox({ title, rows }: { title: string; rows: { color?: string; label: string; value: string }[] }) {
  return (
    <div className="grid min-w-44 gap-1.5 rounded-lg border border-border/50 bg-background px-2.5 py-1.5 text-xs shadow-xl">
      <div className="font-medium">{title}</div>
      {rows.map((r) => (
        <div key={r.label} className="flex items-center gap-2">
          {r.color && <span className="size-2.5 shrink-0 rounded-[2px]" style={{ background: r.color }} aria-hidden />}
          <span className="flex-1 text-muted-foreground">{r.label}</span>
          <span className="font-mono tabular-nums">{r.value}</span>
        </div>
      ))}
    </div>
  )
}

/** A legend whose entries switch their series on and off (identity never by colour alone: every entry is named). */
export function Legend({
  items,
  hidden,
  onToggle,
}: {
  items: { key: string; label: string; color: string; dashed?: boolean }[]
  hidden?: Set<string>
  onToggle?: (key: string) => void
}) {
  return (
    <div className="flex flex-wrap gap-x-4 gap-y-1.5 text-xs">
      {items.map((i) => {
        const off = hidden?.has(i.key)
        const content = (
          <>
            <span
              className="inline-block h-0.5 w-4 shrink-0 rounded"
              style={{
                background: i.dashed ? "transparent" : i.color,
                borderTop: i.dashed ? `2px dashed ${i.color}` : undefined,
              }}
              aria-hidden
            />
            <span className={cn(off && "text-muted-foreground line-through")}>{i.label}</span>
          </>
        )
        return onToggle ? (
          <button
            key={i.key}
            type="button"
            onClick={() => onToggle(i.key)}
            aria-pressed={!off}
            className="flex items-center gap-1.5 rounded hover:bg-muted/60"
          >
            {content}
          </button>
        ) : (
          <span key={i.key} className="flex items-center gap-1.5">
            {content}
          </span>
        )
      })}
    </div>
  )
}

export function RegimeLegend() {
  return (
    <div className="flex flex-wrap gap-x-4 gap-y-1 text-xs">
      {(["BUY", "HOLD", "SELL"] as RegimeName[]).map((r) => (
        <span key={r} className="flex items-center gap-1.5">
          <span className="size-2.5 rounded-[2px]" style={{ background: REGIME_COLOR[r], opacity: 0.45 }} aria-hidden />
          {r}
        </span>
      ))}
    </div>
  )
}

/** Contiguous blocks of one regime: [from ms, to ms, regime]. */
function regimeBlocks(dates: string[], regimes: (RegimeName | null)[]): [number, number, RegimeName][] {
  const out: [number, number, RegimeName][] = []
  let start = -1
  for (let i = 0; i <= dates.length; i++) {
    const r = i < dates.length ? regimes[i] : null
    const prev = start >= 0 ? regimes[start] : null
    if (start >= 0 && r !== prev) {
      out.push([toMs(dates[start]), toMs(dates[i - 1]), prev as RegimeName])
      start = -1
    }
    if (start < 0 && r) start = i
  }
  return out
}

/** Every n-th row (the last kept), so a long daily series stays light to draw. */
function thin<T>(rows: T[], max = 900): T[] {
  if (rows.length <= max) return rows
  const step = Math.ceil(rows.length / max)
  const out = rows.filter((_, i) => i % step === 0)
  if (out[out.length - 1] !== rows[rows.length - 1]) out.push(rows[rows.length - 1])
  return out
}

// ------------------------------------------------------------------ 1. growth of 1

export function EquityChart({ result, colors }: { result: HmmResult; colors: Record<string, string> }) {
  const [hidden, setHidden] = useState<Set<string>>(new Set())
  const { dates, equity } = result.daily
  const rows = useMemo(
    () =>
      thin(
        dates.map((d, i) => {
          const row: Record<string, number> = { t: toMs(d) }
          for (const s of result.strategies) row[s.key] = equity[s.key][i]
          return row
        })
      ),
    [dates, equity, result.strategies]
  )
  const t0 = rows[0]?.t ?? 0
  const t1 = rows[rows.length - 1]?.t ?? 0
  const names = Object.fromEntries(result.strategies.map((s) => [s.key, nino(s.name)]))
  const whole = Object.fromEntries(
    result.results.filter((r) => r.period === "WHOLE").map((r) => [r.strategy, r.cagr])
  )
  function toggle(key: string) {
    setHidden((h) => {
      const n = new Set(h)
      if (n.has(key)) n.delete(key)
      else n.add(key)
      return n
    })
  }
  return (
    <div className="flex flex-col gap-3">
      <Legend
        items={result.strategies.map((s) => ({
          key: s.key,
          label: `${nino(s.name)} (${signedPct(whole[s.key])}/yr)`,
          color: colors[s.key],
          dashed: s.benchmark,
        }))}
        hidden={hidden}
        onToggle={toggle}
      />
      <ChartContainer config={EMPTY_CONFIG} className="aspect-auto h-[380px] w-full">
        <LineChart data={rows} margin={{ left: 4, right: 12, top: 8 }}>
          <CartesianGrid vertical={false} strokeDasharray="3 3" />
          <XAxis
            dataKey="t"
            type="number"
            scale="time"
            domain={[t0, t1]}
            ticks={yearTicks(t0, t1)}
            tickLine={false}
            axisLine={false}
            tick={AXIS_TICK}
            tickFormatter={yearLabel}
          />
          <YAxis
            scale="log"
            domain={["auto", "auto"]}
            tickLine={false}
            axisLine={false}
            width={48}
            tick={AXIS_TICK}
            tickFormatter={(v: number) => v.toFixed(2)}
          />
          <ReferenceLine y={1} stroke="var(--muted-foreground)" strokeOpacity={0.5} />
          <Tooltip
            cursor={{ stroke: "var(--muted-foreground)", strokeDasharray: "3 3" }}
            content={({ active, payload, label }) =>
              active && payload?.length ? (
                <TipBox
                  title={new Date(Number(label)).toISOString().slice(0, 10)}
                  rows={payload
                    .slice()
                    .sort((a, b) => Number(b.value) - Number(a.value))
                    .map((p) => ({
                      color: colors[String(p.dataKey)],
                      label: names[String(p.dataKey)],
                      value: Number(p.value).toFixed(3),
                    }))}
                />
              ) : null
            }
          />
          {result.strategies
            .filter((s) => !hidden.has(s.key))
            .map((s) => (
              <Line
                key={s.key}
                dataKey={s.key}
                name={nino(s.name)}
                stroke={colors[s.key]}
                strokeWidth={s.benchmark ? 1.5 : 2}
                strokeDasharray={s.benchmark ? "5 3" : undefined}
                dot={false}
                isAnimationActive={false}
              />
            ))}
        </LineChart>
      </ChartContainer>
    </div>
  )
}

// ------------------------------------------------------------------ 2. price with the regime in force, exposure

export function RegimeTimeline({
  result,
  colors,
  map,
}: {
  result: HmmResult
  colors: Record<string, string>
  map: string
}) {
  const { dates, close, sma200, regimes, exposure } = result.daily
  const reg = useMemo(() => regimes[map] ?? [], [regimes, map])
  const blocks = useMemo(() => regimeBlocks(dates, reg), [dates, reg])
  const rows = useMemo(
    () => thin(dates.map((d, i) => ({ t: toMs(d), close: close[i], sma: sma200[i], regime: reg[i] }))),
    [dates, close, sma200, reg]
  )
  const hmm = result.strategies.filter((s) => !s.benchmark && s.map === map)
  const expoRows = useMemo(
    () =>
      thin(
        dates.map((d, i) => {
          const row: Record<string, number> = { t: toMs(d) }
          for (const s of hmm) row[s.key] = exposure[s.key][i]
          return row
        })
      ),
    [dates, exposure, hmm]
  )
  const t0 = rows[0]?.t ?? 0
  const t1 = rows[rows.length - 1]?.t ?? 0
  const ticks = yearTicks(t0, t1)
  return (
    <div className="flex flex-col gap-3">
      <div className="flex flex-wrap items-center justify-between gap-2">
        <Legend
          items={[
            { key: "close", label: `${result.asset.code} (log)`, color: "var(--foreground)" },
            { key: "sma", label: "SMA 200", color: "var(--series-cash)", dashed: true },
          ]}
        />
        <RegimeLegend />
      </div>
      <ChartContainer config={EMPTY_CONFIG} className="aspect-auto h-[300px] w-full">
        <LineChart data={rows} margin={{ left: 4, right: 12, top: 8 }}>
          {blocks.map(([a, b, r], i) => (
            <ReferenceArea key={i} x1={a} x2={b} fill={REGIME_COLOR[r]} fillOpacity={0.14} strokeOpacity={0} ifOverflow="hidden" />
          ))}
          <CartesianGrid vertical={false} strokeDasharray="3 3" />
          <XAxis
            dataKey="t"
            type="number"
            scale="time"
            domain={[t0, t1]}
            ticks={ticks}
            tickLine={false}
            axisLine={false}
            tick={AXIS_TICK}
            tickFormatter={yearLabel}
          />
          <YAxis
            scale="log"
            domain={["auto", "auto"]}
            tickLine={false}
            axisLine={false}
            width={56}
            tick={AXIS_TICK}
            tickFormatter={(v: number) => Math.round(v).toLocaleString("en-US")}
          />
          <Tooltip
            cursor={{ stroke: "var(--muted-foreground)", strokeDasharray: "3 3" }}
            content={({ active, payload, label }) => {
              if (!active || !payload?.length) return null
              const p = payload[0].payload as (typeof rows)[number]
              return (
                <TipBox
                  title={new Date(Number(label)).toISOString().slice(0, 10)}
                  rows={[
                    { label: "Close", value: p.close.toLocaleString("en-US", { maximumFractionDigits: 2 }) },
                    { label: "SMA 200", value: p.sma === null ? "—" : p.sma.toLocaleString("en-US", { maximumFractionDigits: 2 }) },
                    { color: p.regime ? REGIME_COLOR[p.regime] : undefined, label: `Regime (${mapLabel(map)})`, value: p.regime ?? "—" },
                  ]}
                />
              )
            }}
          />
          <Line dataKey="close" stroke="var(--foreground)" strokeWidth={1.5} dot={false} isAnimationActive={false} />
          <Line
            dataKey="sma"
            stroke="var(--series-cash)"
            strokeWidth={1.5}
            strokeDasharray="5 3"
            dot={false}
            connectNulls
            isAnimationActive={false}
          />
        </LineChart>
      </ChartContainer>
      {hmm.length > 0 && (
        <>
          <Legend items={hmm.map((s) => ({ key: s.key, label: `${nino(s.name)}: exposure`, color: colors[s.key] }))} />
          <ChartContainer config={EMPTY_CONFIG} className="aspect-auto h-[150px] w-full">
            <LineChart data={expoRows} margin={{ left: 4, right: 12, top: 4 }}>
              <CartesianGrid vertical={false} strokeDasharray="3 3" />
              <XAxis
                dataKey="t"
                type="number"
                scale="time"
                domain={[t0, t1]}
                ticks={ticks}
                tickLine={false}
                axisLine={false}
                tick={AXIS_TICK}
                tickFormatter={yearLabel}
              />
              <YAxis domain={[0, 1]} ticks={[0, 0.5, 1]} tickLine={false} axisLine={false} width={56} tick={AXIS_TICK} tickFormatter={(v: number) => pct(v, 0)} />
              <Tooltip
                cursor={{ stroke: "var(--muted-foreground)", strokeDasharray: "3 3" }}
                content={({ active, payload, label }) =>
                  active && payload?.length ? (
                    <TipBox
                      title={new Date(Number(label)).toISOString().slice(0, 10)}
                      rows={payload.map((p) => ({
                        color: colors[String(p.dataKey)],
                        label: nino(hmm.find((s) => s.key === p.dataKey)?.name),
                        value: pct(Number(p.value), 0),
                      }))}
                    />
                  ) : null
                }
              />
              {hmm.map((s) => (
                <Line key={s.key} type="stepAfter" dataKey={s.key} stroke={colors[s.key]} strokeWidth={1.5} dot={false} isAnimationActive={false} />
              ))}
            </LineChart>
          </ChartContainer>
        </>
      )}
    </div>
  )
}

// ------------------------------------------------------------------ 3. the model's inputs and its state probabilities

const FEATURE_COLORS = ["var(--series-8)", "var(--series-4)", "var(--series-1)", "var(--series-7)", "var(--series-3)"]

export function FeatureChart({ result, map }: { result: HmmResult; map: string }) {
  const rows = useMemo(
    () =>
      result.months.map((m) => {
        const row: Record<string, number | string | null> = { t: toMs(m.periodEnd), regime: m.regimes[map] ?? null }
        result.settings.features.forEach((f, i) => (row[f] = m.features?.[i] ?? null))
        return row
      }),
    [result, map]
  )
  const blocks = useMemo(
    () =>
      regimeBlocks(
        result.months.map((m) => m.periodEnd),
        result.months.map((m) => m.regimes[map] ?? null)
      ),
    [result.months, map]
  )
  const t0 = (rows[0]?.t as number) ?? 0
  const t1 = (rows[rows.length - 1]?.t as number) ?? 0
  const labels = Object.fromEntries(result.settings.features.map((f, i) => [f, nino(result.settings.featureLabels[i])]))
  return (
    <div className="flex flex-col gap-3">
      <div className="flex flex-wrap items-center justify-between gap-2">
        <Legend
          items={result.settings.features.map((f, i) => ({ key: f, label: labels[f], color: FEATURE_COLORS[i % FEATURE_COLORS.length] }))}
        />
        <RegimeLegend />
      </div>
      <ChartContainer config={EMPTY_CONFIG} className="aspect-auto h-[260px] w-full">
        <LineChart data={rows} margin={{ left: 4, right: 12, top: 8 }}>
          {blocks.map(([a, b, r], i) => (
            <ReferenceArea key={i} x1={a} x2={b} fill={REGIME_COLOR[r]} fillOpacity={0.14} strokeOpacity={0} ifOverflow="hidden" />
          ))}
          <CartesianGrid vertical={false} strokeDasharray="3 3" />
          <XAxis dataKey="t" type="number" scale="time" domain={[t0, t1]} ticks={yearTicks(t0, t1)} tickLine={false} axisLine={false} tick={AXIS_TICK} tickFormatter={yearLabel} />
          <YAxis tickLine={false} axisLine={false} width={40} tick={AXIS_TICK} />
          <ReferenceLine y={0} stroke="var(--muted-foreground)" strokeOpacity={0.6} />
          <Tooltip
            cursor={{ stroke: "var(--muted-foreground)", strokeDasharray: "3 3" }}
            content={({ active, payload, label }) => {
              if (!active || !payload?.length) return null
              const p = payload[0].payload as Record<string, number | string | null>
              return (
                <TipBox
                  title={`${monthLabel(Number(label))} (month of the data)`}
                  rows={[
                    ...result.settings.features.map((f, i) => ({
                      color: FEATURE_COLORS[i % FEATURE_COLORS.length],
                      label: labels[f],
                      value: num(p[f] as number | null, 2),
                    })),
                    { label: `Regime (${mapLabel(map)})`, value: String(p.regime ?? "—") },
                  ]}
                />
              )
            }}
          />
          {result.settings.features.map((f, i) => (
            <Line key={f} dataKey={f} stroke={FEATURE_COLORS[i % FEATURE_COLORS.length]} strokeWidth={i === 0 ? 2 : 1.5} dot={false} isAnimationActive={false} />
          ))}
        </LineChart>
      </ChartContainer>
      <p className="text-xs text-muted-foreground">
        Shading: the regime the model gave each month (it takes effect on the first trading day after the month&apos;s data
        was published).
      </p>
    </div>
  )
}

const STATE_COLORS = ["#2a78d6", "#a3a29b", "#e34948", "#6250d6"]

export function ProbabilityChart({ result }: { result: HmmResult }) {
  const k = result.settings.states
  const rows = useMemo(
    () =>
      result.months.map((m) => {
        const row: Record<string, number> = { t: toMs(m.periodEnd) }
        m.probs.forEach((p, i) => (row[`p${i}`] = p))
        return row
      }),
    [result.months]
  )
  const t0 = rows[0]?.t ?? 0
  const t1 = rows[rows.length - 1]?.t ?? 0
  const colorOf = (i: number) => (i === 0 ? STATE_COLORS[0] : i === k - 1 ? STATE_COLORS[2] : i === 1 ? STATE_COLORS[1] : STATE_COLORS[3])
  return (
    <div className="flex flex-col gap-3">
      <Legend items={result.states.names.map((n, i) => ({ key: `p${i}`, label: `State ${i}: ${nino(n)}`, color: colorOf(i) }))} />
      <ChartContainer config={EMPTY_CONFIG} className="aspect-auto h-[220px] w-full">
        <AreaChart data={rows} margin={{ left: 4, right: 12, top: 8 }}>
          <CartesianGrid vertical={false} strokeDasharray="3 3" />
          <XAxis dataKey="t" type="number" scale="time" domain={[t0, t1]} ticks={yearTicks(t0, t1)} tickLine={false} axisLine={false} tick={AXIS_TICK} tickFormatter={yearLabel} />
          <YAxis domain={[0, 1]} ticks={[0, 0.5, 1]} tickLine={false} axisLine={false} width={40} tick={AXIS_TICK} tickFormatter={(v: number) => pct(v, 0)} />
          <ReferenceLine y={0.5} stroke="var(--muted-foreground)" strokeDasharray="3 3" strokeOpacity={0.7} />
          <Tooltip
            cursor={{ stroke: "var(--muted-foreground)", strokeDasharray: "3 3" }}
            content={({ active, payload, label }) =>
              active && payload?.length ? (
                <TipBox
                  title={monthLabel(Number(label))}
                  rows={payload.map((p) => {
                    const i = Number(String(p.dataKey).slice(1))
                    return { color: colorOf(i), label: nino(result.states.names[i]), value: pct(Number(p.value), 1) }
                  })}
                />
              ) : null
            }
          />
          {Array.from({ length: k }, (_, i) => (
            <Area
              key={i}
              type="stepAfter"
              dataKey={`p${i}`}
              stackId="p"
              stroke={colorOf(i)}
              strokeWidth={1}
              fill={colorOf(i)}
              fillOpacity={0.55}
              isAnimationActive={false}
            />
          ))}
        </AreaChart>
      </ChartContainer>
      <p className="text-xs text-muted-foreground">
        Filtered probabilities (forward algorithm: each month sees only the months before it), out of sample from the
        first refit. Below 50% for the most likely state the month is HOLD.
      </p>
    </div>
  )
}

// ------------------------------------------------------------------ 4. return by regime

export function RegimeReturnChart({ result, period }: { result: HmmResult; period: PeriodKey }) {
  const maps = [...new Set(result.regimeReturns.map((r) => r.map))]
  const rows = (["BUY", "HOLD", "SELL"] as RegimeName[]).map((g) => {
    const row: Record<string, number | string | null> = { regime: g }
    for (const m of maps) {
      const x = result.regimeReturns.find((r) => r.map === m && r.period === period && r.regime === g)
      row[m] = x?.annReturn ?? null
      row[`${m}_share`] = x?.share ?? null
      row[`${m}_t`] = x?.tVsRest ?? null
    }
    return row
  })
  const mapColors = ["var(--series-1)", "var(--series-2)", "var(--series-3)"]
  return (
    <div className="flex flex-col gap-3">
      <Legend items={maps.map((m, i) => ({ key: m, label: mapLabel(m), color: mapColors[i] }))} />
      <ChartContainer config={EMPTY_CONFIG} className="aspect-auto h-[260px] w-full">
        <BarChart data={rows} margin={{ left: 4, right: 12, top: 8 }} barGap={2} barCategoryGap="28%">
          <CartesianGrid vertical={false} strokeDasharray="3 3" />
          <XAxis dataKey="regime" tickLine={false} axisLine={false} tick={AXIS_TICK} />
          <YAxis tickLine={false} axisLine={false} width={48} tick={AXIS_TICK} tickFormatter={(v: number) => pct(v, 0)} />
          <ReferenceLine y={0} stroke="var(--muted-foreground)" strokeOpacity={0.6} />
          <Tooltip
            cursor={{ fill: "var(--muted)", opacity: 0.4 }}
            content={({ active, payload, label }) => {
              if (!active || !payload?.length) return null
              const r = payload[0].payload as Record<string, number | null>
              return (
                <TipBox
                  title={`${label}: the asset's return a year on these days`}
                  rows={maps.flatMap((m, i) => [
                    { color: mapColors[i], label: mapLabel(m), value: signedPct(r[m]) },
                    { label: "  share of days", value: pct(r[`${m}_share`], 0) },
                    { label: "  t vs the rest", value: num(r[`${m}_t`], 2) },
                  ])}
                />
              )
            }}
          />
          {maps.map((m, i) => (
            <Bar key={m} dataKey={m} fill={mapColors[i]} radius={[4, 4, 0, 0]} isAnimationActive={false} />
          ))}
        </BarChart>
      </ChartContainer>
    </div>
  )
}

// ------------------------------------------------------------------ 5. robustness

export function RobustnessShareChart({ result, scope }: { result: HmmResult; scope: string }) {
  const rob = result.robustness
  if (!rob) return null
  const rows = result.periods
    .map((p) => {
      const s = rob.summary.find((x) => x.scope === scope && x.period === p.key)
      return s ? { period: p.label, bh: s.beatBh, sma: s.beatSma, both: s.beatBoth, n: s.n } : null
    })
    .filter((r): r is NonNullable<typeof r> => r !== null)
  const series = [
    { key: "bh", label: "Beats buy & hold", color: "var(--series-1)" },
    { key: "sma", label: "Beats SMA 200", color: "var(--series-cash)" },
    { key: "both", label: "Beats both", color: "var(--series-3)" },
  ]
  return (
    <div className="flex flex-col gap-3">
      <Legend items={series} />
      <ChartContainer config={EMPTY_CONFIG} className="aspect-auto h-[260px] w-full">
        <BarChart data={rows} margin={{ left: 4, right: 12, top: 16 }} barGap={2} barCategoryGap="24%">
          <CartesianGrid vertical={false} strokeDasharray="3 3" />
          <XAxis dataKey="period" tickLine={false} axisLine={false} tick={AXIS_TICK} />
          <YAxis domain={[0, 1]} ticks={[0, 0.25, 0.5, 0.75, 1]} tickLine={false} axisLine={false} width={44} tick={AXIS_TICK} tickFormatter={(v: number) => pct(v, 0)} />
          <ReferenceLine y={0.5} stroke="var(--muted-foreground)" strokeDasharray="4 3" />
          <Tooltip
            cursor={{ fill: "var(--muted)", opacity: 0.4 }}
            content={({ active, payload, label }) => {
              if (!active || !payload?.length) return null
              const r = payload[0].payload as (typeof rows)[number]
              return (
                <TipBox
                  title={`${label}: ${r.n} variants`}
                  rows={series.map((s) => ({ color: s.color, label: s.label, value: pct(r[s.key as "bh" | "sma" | "both"], 0) }))}
                />
              )
            }}
          />
          {series.map((s) => (
            <Bar key={s.key} dataKey={s.key} fill={s.color} radius={[4, 4, 0, 0]} isAnimationActive={false} />
          ))}
        </BarChart>
      </ChartContainer>
    </div>
  )
}

/** Diverging cell colour: blue = beats buy-and-hold, red = loses, a neutral surface at zero. */
function divergingColor(v: number | null, lim: number): string {
  if (v === null || !Number.isFinite(v)) return "transparent"
  const t = Math.min(1, Math.abs(v) / lim)
  const pole = v >= 0 ? "#2a78d6" : "#e34948"
  return `color-mix(in oklab, ${pole} ${Math.round(t * 85)}%, var(--muted))`
}

export function RobustnessHeatmap({ result }: { result: HmmResult }) {
  const rob = result.robustness
  if (!rob) return null
  const periods = result.periods.filter((p) => rob.heatmap.some((h) => h.period === p.key))
  const values = rob.heatmap
    .filter((h) => h.period === "WHOLE" || h.period === "EX_LAST_YEAR")
    .map((h) => Math.abs(h.medianExcess ?? 0))
    .sort((a, b) => a - b)
  const lim = Math.max(0.02, values[Math.floor(values.length * 0.9)] ?? 0.02)
  return (
    <div className="grid gap-4 md:grid-cols-2 2xl:grid-cols-4">
      {periods.map((p) => (
        <div key={p.key} className="flex flex-col gap-1.5">
          <p className="text-xs font-medium">
            {p.label} <span className="font-normal text-muted-foreground">(buy &amp; hold {signedPct(rob.bhCagr[p.key])}/yr)</span>
          </p>
          <table className="w-full border-separate border-spacing-0.5 text-xs">
            <thead>
              <tr>
                <th className="text-left font-normal text-muted-foreground">Features</th>
                {rob.ks.map((k) => (
                  <th key={k} className="font-normal text-muted-foreground">
                    K = {k}
                  </th>
                ))}
              </tr>
            </thead>
            <tbody>
              {rob.featureSets.map((f) => (
                <tr key={f}>
                  <td className="pr-1 whitespace-nowrap text-muted-foreground">{f}</td>
                  {rob.ks.map((k) => {
                    const v = rob.heatmap.find((h) => h.period === p.key && h.features === f && h.k === k)?.medianExcess ?? null
                    return (
                      <td
                        key={k}
                        className="rounded px-1 py-1.5 text-center font-mono tabular-nums"
                        style={{ background: divergingColor(v, lim) }}
                        title={`${f}, K = ${k}: median CAGR minus buy-and-hold ${signedPct(v)}`}
                      >
                        {signedPct(v)}
                      </td>
                    )
                  })}
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      ))}
    </div>
  )
}

export function VariantDots({
  result,
  period,
  metric,
}: {
  result: HmmResult
  period: PeriodKey
  metric: "excess" | "ddBetter"
}) {
  const rob = result.robustness
  const groups = useMemo(() => {
    if (!rob) return []
    const keys: string[] = []
    for (const v of rob.rows) {
      const g = `${v.map}|${v.rule}`
      if (!keys.includes(g)) keys.push(g)
    }
    return keys
  }, [rob])
  if (!rob) return null
  const points = rob.rows
    .filter((v) => v.period === period && v[metric] !== null)
    .map((v, i) => {
      const g = groups.indexOf(`${v.map}|${v.rule}`)
      // a fixed jitter per variant (no randomness: the same picture every time)
      const jitter = (((i * 7919) % 97) / 97 - 0.5) * 0.5
      return { x: g + jitter, y: v[metric] as number, v }
    })
  const medians = groups.map((g, i) => {
    const xs = points.filter((p) => `${p.v.map}|${p.v.rule}` === g).map((p) => p.y).sort((a, b) => a - b)
    return { g: i, median: xs.length ? xs[Math.floor((xs.length - 1) / 2)] * 0.5 + xs[Math.ceil((xs.length - 1) / 2)] * 0.5 : null }
  })
  const smaLine = metric === "excess" ? (rob.smaCagr[period] ?? 0) - (rob.bhCagr[period] ?? 0) : null
  const primary = new Set(points.filter((p) => p.v.primary).map((p) => `${p.v.map}|${p.v.rule}`))
  return (
    <div className="flex flex-col gap-2">
      <ChartContainer config={EMPTY_CONFIG} className="aspect-auto h-[300px] w-full">
        <ScatterChart margin={{ left: 4, right: 12, top: 8, bottom: 8 }}>
          <CartesianGrid vertical={false} strokeDasharray="3 3" />
          <XAxis
            type="number"
            dataKey="x"
            domain={[-0.6, groups.length - 0.4]}
            ticks={groups.map((_, i) => i)}
            tickLine={false}
            axisLine={false}
            interval={0}
            height={44}
            tick={(props: { x?: number | string; y?: number | string; payload?: { value: number } }) => {
              const [m, rule] = groups[props.payload?.value ?? 0]?.split("|") ?? ["", ""]
              return (
                <text x={Number(props.x)} y={Number(props.y) + 10} textAnchor="middle" fontSize={10} fill="var(--muted-foreground)">
                  <tspan x={Number(props.x)} dy={0}>{mapLabel(m)}</tspan>
                  <tspan x={Number(props.x)} dy={12}>{rule}</tspan>
                </text>
              )
            }}
          />
          <YAxis type="number" dataKey="y" tickLine={false} axisLine={false} width={48} tick={AXIS_TICK} tickFormatter={(v: number) => signedPct(v, 0)} />
          <ZAxis range={[36, 36]} />
          <ReferenceLine y={0} stroke="var(--foreground)" strokeOpacity={0.7} />
          {smaLine !== null && (
            <ReferenceLine
              y={smaLine}
              stroke="var(--series-cash)"
              strokeDasharray="5 3"
              label={{ value: `SMA 200 ${signedPct(smaLine)}`, position: "insideBottomLeft", fontSize: 10, fill: "var(--muted-foreground)" }}
            />
          )}
          {medians.map((m) =>
            m.median === null ? null : (
              <ReferenceLine
                key={m.g}
                segment={[
                  { x: m.g - 0.3, y: m.median },
                  { x: m.g + 0.3, y: m.median },
                ]}
                stroke="var(--foreground)"
                strokeWidth={2}
              />
            )
          )}
          <Tooltip
            cursor={false}
            content={({ active, payload }) => {
              if (!active || !payload?.length) return null
              const v = (payload[0].payload as (typeof points)[number]).v
              return (
                <TipBox
                  title={`${v.features}, K = ${v.k}, prior ${v.prior}`}
                  rows={[
                    { label: "Map / rule", value: `${mapLabel(v.map)} / ${v.rule}` },
                    { label: "CAGR", value: signedPct(v.cagr) },
                    { label: "vs buy & hold", value: signedPct(v.excess) },
                    { label: "vs SMA 200", value: signedPct(v.excessSma) },
                    { label: "Max drawdown", value: pct(v.maxDd) },
                    { label: "Drawdown vs B&H", value: signedPct(v.ddBetter) },
                    { label: "Exposure / trades", value: `${pct(v.exposure, 0)} / ${v.trades}` },
                  ]}
                />
              )
            }}
          />
          <Scatter
            data={points}
            isAnimationActive={false}
            shape={(props: { cx?: number; cy?: number; payload?: (typeof points)[number] }) => {
              const p = props.payload
              const g = p ? `${p.v.map}|${p.v.rule}` : ""
              return (
                <circle
                  cx={props.cx}
                  cy={props.cy}
                  r={4}
                  fill={primary.has(g) ? "var(--series-1)" : "var(--series-cash)"}
                  fillOpacity={0.75}
                  stroke="var(--card)"
                  strokeWidth={1}
                />
              )
            }}
          />
        </ScatterChart>
      </ChartContainer>
      <p className="text-xs text-muted-foreground">
        One dot per variant (feature set x states x prior), a bar at each group&apos;s median.{" "}
        {metric === "excess"
          ? "CAGR minus buy-and-hold's: above 0 beats it."
          : "Max drawdown minus buy-and-hold's: above 0 is shallower."}{" "}
        Blue: the model&apos;s own maps; gray: comparison maps.
      </p>
    </div>
  )
}

// ------------------------------------------------------------------ 6. distribution, Q-Q, tail risk

/** The whole numbers in [a, b]. */
function integerTicks(a: number, b: number): number[] {
  const out: number[] = []
  for (let i = Math.ceil(a); i <= Math.floor(b); i++) out.push(i)
  return out
}

function normalPdf(x: number, mu: number, sd: number): number {
  return Math.exp(-0.5 * ((x - mu) / sd) ** 2) / (sd * Math.sqrt(2 * Math.PI))
}

export function HistogramChart({
  dist,
  edges,
  color,
  name,
}: {
  dist: StrategyDistribution
  edges: number[]
  color: string
  name: string
}) {
  const width = edges[1] - edges[0]
  const rows = dist.histogram.map((c, i) => {
    const mid = (edges[i] + edges[i + 1]) / 2
    return {
      x: mid,
      density: dist.months > 0 ? c / dist.months / width : 0,
      count: c,
      normal: dist.monthlySd && dist.monthlyMean !== null ? normalPdf(mid, dist.monthlyMean, dist.monthlySd) : null,
    }
  })
  return (
    <ChartContainer config={EMPTY_CONFIG} className="aspect-auto h-[190px] w-full">
      <ComposedChart data={rows} margin={{ left: 0, right: 8, top: 8 }} barCategoryGap={1}>
        <CartesianGrid vertical={false} strokeDasharray="3 3" />
        <XAxis dataKey="x" type="number" domain={[edges[0], edges[edges.length - 1]]} tickLine={false} axisLine={false} tick={AXIS_TICK} tickFormatter={(v: number) => pct(v, 0)} />
        <YAxis hide />
        {dist.var5Historical !== null && <ReferenceLine x={dist.var5Historical} stroke="#e34948" strokeDasharray="4 2" />}
        {dist.var5Normal !== null && <ReferenceLine x={dist.var5Normal} stroke="var(--muted-foreground)" strokeDasharray="1 2" />}
        <Tooltip
          cursor={{ fill: "var(--muted)", opacity: 0.4 }}
          content={({ active, payload }) => {
            if (!active || !payload?.length) return null
            const r = payload[0].payload as (typeof rows)[number]
            return (
              <TipBox
                title={`${name}: ${pct(r.x - width / 2, 1)} to ${pct(r.x + width / 2, 1)}`}
                rows={[{ color, label: "Months", value: String(r.count) }]}
              />
            )
          }}
        />
        <Bar dataKey="density" fill={color} fillOpacity={0.7} radius={[2, 2, 0, 0]} isAnimationActive={false} />
        <Line dataKey="normal" stroke="var(--foreground)" strokeWidth={1.5} dot={false} type="monotone" isAnimationActive={false} />
      </ComposedChart>
    </ChartContainer>
  )
}

export function QqChart({ dist, color, name }: { dist: StrategyDistribution; color: string; name: string }) {
  const pts = dist.qq.theoretical.map((t, i) => ({ x: t, y: dist.qq.observed[i] }))
  if (pts.length === 0) {
    return <p className="py-8 text-center text-xs text-muted-foreground">Never invested: no daily returns to plot.</p>
  }
  const x0 = pts[0].x
  const x1 = pts[pts.length - 1].x
  const line: [{ x: number; y: number }, { x: number; y: number }] | null =
    dist.qq.slope !== null && dist.qq.intercept !== null
      ? [
          { x: x0, y: dist.qq.slope * x0 + dist.qq.intercept },
          { x: x1, y: dist.qq.slope * x1 + dist.qq.intercept },
        ]
      : null
  return (
    <ChartContainer config={EMPTY_CONFIG} className="aspect-auto h-[200px] w-full">
      <ScatterChart margin={{ left: 0, right: 8, top: 8, bottom: 4 }}>
        <CartesianGrid strokeDasharray="3 3" />
        <XAxis type="number" dataKey="x" domain={[Math.floor(x0), Math.ceil(x1)]} ticks={integerTicks(x0, x1)} tickLine={false} axisLine={false} tick={AXIS_TICK} />
        <YAxis type="number" dataKey="y" tickLine={false} axisLine={false} width={44} tick={AXIS_TICK} tickFormatter={(v: number) => pct(v, 0)} />
        <ZAxis range={[12, 12]} />
        {line && <ReferenceLine segment={line} stroke="var(--foreground)" strokeWidth={1.2} />}
        <Tooltip
          cursor={false}
          content={({ active, payload }) => {
            if (!active || !payload?.length) return null
            const p = payload[0].payload as { x: number; y: number }
            return (
              <TipBox
                title={name}
                rows={[
                  { label: "Normal quantile", value: p.x.toFixed(2) },
                  { color, label: "Daily return", value: signedPct(p.y, 2) },
                  ...(line ? [{ label: "Normal line", value: signedPct((dist.qq.slope ?? 0) * p.x + (dist.qq.intercept ?? 0), 2) }] : []),
                ]}
              />
            )
          }}
        />
        <Scatter data={pts} fill={color} fillOpacity={0.6} isAnimationActive={false} />
      </ScatterChart>
    </ChartContainer>
  )
}

/** Every strategy's daily returns in standard deviations against the normal: off the diagonal = fatter tails. */
export function QqOverlay({ result, colors }: { result: HmmResult; colors: Record<string, string> }) {
  const [hidden, setHidden] = useState<Set<string>>(new Set())
  const series = result.distribution.strategies
    .filter((d) => d.qq.theoretical.length > 0 && d.dailySd)
    .map((d) => ({
      key: d.strategy,
      points: d.qq.theoretical.map((t, i) => ({ x: t, y: (d.qq.observed[i] - (d.dailyMean ?? 0)) / (d.dailySd ?? 1) })),
    }))
  const names = Object.fromEntries(result.strategies.map((s) => [s.key, nino(s.name)]))
  const lim = 4.5
  return (
    <div className="flex flex-col gap-3">
      <Legend
        items={series.map((s) => ({ key: s.key, label: names[s.key], color: colors[s.key] }))}
        hidden={hidden}
        onToggle={(k) =>
          setHidden((h) => {
            const n = new Set(h)
            if (n.has(k)) n.delete(k)
            else n.add(k)
            return n
          })
        }
      />
      <ChartContainer config={EMPTY_CONFIG} className="aspect-auto h-[360px] w-full">
        <ScatterChart margin={{ left: 0, right: 12, top: 8, bottom: 4 }}>
          <CartesianGrid strokeDasharray="3 3" />
          <XAxis type="number" dataKey="x" domain={[-lim, lim]} ticks={[-4, -2, 0, 2, 4]} tickLine={false} axisLine={false} tick={AXIS_TICK} />
          <YAxis type="number" dataKey="y" domain={["auto", "auto"]} tickLine={false} axisLine={false} width={36} tick={AXIS_TICK} />
          <ZAxis range={[10, 10]} />
          <ReferenceLine segment={[{ x: -lim, y: -lim }, { x: lim, y: lim }]} stroke="var(--foreground)" strokeWidth={1.2} />
          <Tooltip
            cursor={false}
            content={({ active, payload }) => {
              if (!active || !payload?.length) return null
              const p = payload[0].payload as { x: number; y: number; key: string }
              return (
                <TipBox
                  title={names[p.key]}
                  rows={[
                    { label: "Normal quantile", value: p.x.toFixed(2) },
                    { color: colors[p.key], label: "Observed (SD)", value: p.y.toFixed(2) },
                  ]}
                />
              )
            }}
          />
          {series
            .filter((s) => !hidden.has(s.key))
            .map((s) => (
              <Scatter key={s.key} data={s.points.map((p) => ({ ...p, key: s.key }))} fill={colors[s.key]} fillOpacity={0.65} isAnimationActive={false} />
            ))}
        </ScatterChart>
      </ChartContainer>
    </div>
  )
}

export function TailRiskChart({ result }: { result: HmmResult }) {
  const names = Object.fromEntries(result.strategies.map((s) => [s.key, nino(s.name)]))
  const measures = [
    { key: "var5Normal", label: "5% VaR, normal", color: "#c8c7c1" },
    { key: "var5Historical", label: "5% VaR, historical", color: "#7f8c8d" },
    { key: "es5Historical", label: "Expected shortfall 5%", color: "#e34948" },
    { key: "worstMonth", label: "Worst month", color: "#7a1f1f" },
  ] as const
  const rows = result.distribution.strategies.map((d) => ({
    name: names[d.strategy],
    var5Normal: d.var5Normal,
    var5Historical: d.var5Historical,
    es5Historical: d.es5Historical,
    worstMonth: d.worstMonth,
    worstDate: d.worstMonthDate,
  }))
  return (
    <div className="flex flex-col gap-3">
      <Legend items={measures.map((m) => ({ key: m.key, label: m.label, color: m.color }))} />
      <ChartContainer config={EMPTY_CONFIG} className="aspect-auto w-full" style={{ height: 70 + rows.length * 56 }}>
        <BarChart data={rows} layout="vertical" margin={{ left: 4, right: 16, top: 4 }} barGap={2} barCategoryGap="18%">
          <CartesianGrid horizontal={false} strokeDasharray="3 3" />
          <XAxis type="number" tickLine={false} axisLine={false} tick={AXIS_TICK} tickFormatter={(v: number) => pct(v, 0)} />
          <YAxis type="category" dataKey="name" width={190} tickLine={false} axisLine={false} tick={{ fontSize: 11 }} />
          <ReferenceLine x={0} stroke="var(--muted-foreground)" />
          <Tooltip
            cursor={{ fill: "var(--muted)", opacity: 0.4 }}
            content={({ active, payload, label }) => {
              if (!active || !payload?.length) return null
              const r = payload[0].payload as (typeof rows)[number]
              return (
                <TipBox
                  title={String(label)}
                  rows={measures.map((m) => ({
                    color: m.color,
                    label: m.key === "worstMonth" ? `Worst month (${r.worstDate ?? "—"})` : m.label,
                    value: signedPct(r[m.key], 1),
                  }))}
                />
              )
            }}
          />
          {measures.map((m) => (
            <Bar key={m.key} dataKey={m.key} fill={m.color} radius={[4, 0, 0, 4]} isAnimationActive={false} />
          ))}
        </BarChart>
      </ChartContainer>
      <p className="text-xs text-muted-foreground">Monthly returns after costs, cash months included; bars point left (losses).</p>
    </div>
  )
}

