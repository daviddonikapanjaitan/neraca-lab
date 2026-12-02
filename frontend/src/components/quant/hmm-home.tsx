"use client"

import { useEffect, useMemo, useRef, useState } from "react"
import Link from "next/link"
import { useRouter } from "next/navigation"
import {
  BrainCircuitIcon,
  CircleAlertIcon,
  LoaderIcon,
  PlayIcon,
  SearchIcon,
  Trash2Icon,
} from "lucide-react"

import {
  AlertDialog,
  AlertDialogContent,
  AlertDialogDescription,
  AlertDialogFooter,
  AlertDialogHeader,
  AlertDialogTitle,
} from "@/components/ui/alert-dialog"
import { Badge } from "@/components/ui/badge"
import { Button, buttonVariants } from "@/components/ui/button"
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from "@/components/ui/card"
import { Checkbox } from "@/components/ui/checkbox"
import { Input } from "@/components/ui/input"
import { Label } from "@/components/ui/label"
import { Select, SelectContent, SelectItem, SelectTrigger, SelectValue } from "@/components/ui/select"
import { Table, TableBody, TableCell, TableHead, TableHeader, TableRow } from "@/components/ui/table"
import { RequestError, jsonBody, requestJson } from "@/lib/client-api"
import { formatDate, formatTimestamp } from "@/lib/format"
import {
  REGIME_TEXT,
  hmmRunHref,
  isActive,
  nino,
  pct,
  pts,
  signedPct,
  toneOf,
  type HmmAsset,
  type HmmModel,
  type HmmRun,
  type HmmRunList,
  type RegimeName,
} from "@/lib/quant"
import { cn } from "@/lib/utils"

const POLL_MS = 4000
const QUICK = ["IHSG", "LQ45", "LSIP", "SIMP", "AALI", "BMRI", "BBNI", "ASII"]

export function StatusBadge({ run }: { run: Pick<HmmRun, "status"> }) {
  switch (run.status) {
    case "SUCCEEDED":
      return <Badge variant="secondary">Done</Badge>
    case "FAILED":
      return <Badge variant="destructive">Failed</Badge>
    case "RUNNING":
      return (
        <Badge variant="outline">
          <LoaderIcon className="animate-spin" />
          Training
        </Badge>
      )
    default:
      return <Badge variant="outline">Queued</Badge>
  }
}

export function VerdictBadge({ level }: { level: string | undefined }) {
  if (!level) return <span className="text-muted-foreground">—</span>
  if (level === "PASS") return <Badge className="bg-emerald-600 text-white">Passes</Badge>
  if (level === "UNTESTED") return <Badge variant="outline">Robustness not run</Badge>
  return <Badge variant="destructive">No robust edge</Badge>
}

function ModelStatus({ status }: { status: string }) {
  return status === "REJECTED" ? (
    <Badge variant="destructive">Rejected in research</Badge>
  ) : (
    <Badge variant="outline">Research</Badge>
  )
}

/**
 * Quant > HMM: every HMM model (its features, settings, research verdict and runs), the form that trains a model on
 * IHSG, LQ45 or a stock, and the latest runs (they refresh while one is queued or training).
 */
export function HmmHome({ models, initialRuns }: { models: HmmModel[]; initialRuns: HmmRunList }) {
  const router = useRouter()
  const [runs, setRuns] = useState<HmmRun[]>(initialRuns.runs)
  const [model, setModel] = useState(models[0]?.code ?? "")
  const [asset, setAsset] = useState<HmmAsset | null>({
    kind: "INDEX",
    code: "IHSG",
    name: "IDX Composite (IHSG)",
    sector: "Index",
    firstDate: null,
    lastDate: null,
    days: null,
  })
  const [query, setQuery] = useState("")
  const [options, setOptions] = useState<HmmAsset[]>([])
  const [searching, setSearching] = useState(false)
  const [basis, setBasis] = useState<"TOTAL_RETURN" | "PRICE">("TOTAL_RETURN")
  const [robustness, setRobustness] = useState(true)
  const [submitting, setSubmitting] = useState(false)
  const [error, setError] = useState<string | null>(null)
  const [deleting, setDeleting] = useState<HmmRun | null>(null)
  const formRef = useRef<HTMLDivElement>(null)

  const active = runs.some((r) => isActive(r.status))

  // refresh the runs while one is queued or training
  useEffect(() => {
    if (!active) return
    const timer = setInterval(async () => {
      try {
        const { body } = await requestJson<HmmRunList>("/api/quant/hmm/runs")
        setRuns(body.runs)
      } catch {
        // keep the last list; the next tick tries again
      }
    }, POLL_MS)
    return () => clearInterval(timer)
  }, [active])

  // the asset search
  useEffect(() => {
    const q = query.trim()
    if (q.length === 0) return
    const abort = new AbortController()
    const timer = setTimeout(async () => {
      setSearching(true)
      try {
        const { body } = await requestJson<HmmAsset[]>(`/api/quant/hmm/assets?${new URLSearchParams({ query: q })}`, {
          signal: abort.signal,
        })
        if (!abort.signal.aborted) setOptions(body.slice(0, 12))
      } catch {
        if (!abort.signal.aborted) setOptions([])
      } finally {
        if (!abort.signal.aborted) setSearching(false)
      }
    }, 250)
    return () => {
      abort.abort()
      clearTimeout(timer)
    }
  }, [query])

  async function pickQuick(code: string) {
    setError(null)
    try {
      const { body } = await requestJson<HmmAsset[]>(`/api/quant/hmm/assets?${new URLSearchParams({ query: code })}`)
      const hit = body.find((a) => a.code === code)
      if (hit) setAsset(hit)
      else setError(`${code} has no stored prices`)
    } catch (e) {
      setError(e instanceof RequestError ? e.message : "Cannot search the assets")
    }
  }

  async function train() {
    if (!asset || !model) return
    setSubmitting(true)
    setError(null)
    try {
      const { body } = await requestJson<HmmRun>(
        "/api/quant/hmm/runs",
        jsonBody("POST", {
          model,
          assetKind: asset.kind,
          asset: asset.code,
          basis: asset.kind === "INDEX" ? "PRICE" : basis,
          robustness,
        })
      )
      router.push(hmmRunHref(body.runId))
    } catch (e) {
      setError(e instanceof RequestError ? e.message : "Cannot start the training")
      setSubmitting(false)
    }
  }

  async function remove(run: HmmRun) {
    try {
      await requestJson(`/api/quant/hmm/runs/${run.runId}`, { method: "DELETE" })
      setRuns((rs) => rs.filter((r) => r.runId !== run.runId))
      setDeleting(null)
    } catch (e) {
      setError(e instanceof RequestError ? e.message : "Cannot delete the run")
      setDeleting(null)
    }
  }

  const modelItems = useMemo(() => models.map((m) => ({ value: m.code, label: nino(m.name) })), [models])
  const chosen = models.find((m) => m.code === model)

  return (
    <>
      <div className="flex flex-col gap-1">
        <h1 className="text-xl font-semibold tracking-tight">Hidden Markov models</h1>
        <p className="text-sm text-muted-foreground">
          Market regimes from a hidden Markov model trained by the backend, used as a BUY / HOLD / SELL signal and
          backtested against buy-and-hold and SMA 200 with the research protocol: quarterly walk-forward on past data
          only, filtered probabilities (no look-ahead), 0.25% per trade, 2016 to today, both halves and without the last
          year. Research only: no score, screening or portfolio step uses these signals.
        </p>
      </div>

      {/* the models */}
      <section className="flex flex-col gap-2">
        <h2 className="text-sm font-medium">Models ({models.length})</h2>
        <div className="grid gap-4 xl:grid-cols-2">
          {models.map((m) => (
            <Card key={m.code}>
              <CardHeader>
                <CardTitle className="flex flex-wrap items-center gap-2">
                  <BrainCircuitIcon className="size-4 text-muted-foreground" />
                  {nino(m.name)}
                  <ModelStatus status={m.status} />
                </CardTitle>
                <CardDescription>{nino(m.summary)}</CardDescription>
              </CardHeader>
              <CardContent className="flex flex-col gap-3 text-sm">
                <p className="text-muted-foreground">{nino(m.description)}</p>
                <dl className="grid grid-cols-[max-content_1fr] gap-x-4 gap-y-1 text-xs">
                  <dt className="text-muted-foreground">Features</dt>
                  <dd>
                    {m.featureLabels.map((l) => nino(l)).join(", ")}{" "}
                    <span className="text-muted-foreground">({m.featureSeries.join(", ")})</span>
                  </dd>
                  <dt className="text-muted-foreground">Model</dt>
                  <dd>
                    Gaussian HMM, {m.states} states, sticky prior {m.prior}, best of {m.seeds} seeds, quarterly refits
                  </dd>
                  <dt className="text-muted-foreground">Maps</dt>
                  <dd>{m.maps.join(", ")}</dd>
                  <dt className="text-muted-foreground">Strategies</dt>
                  <dd>{m.strategies.map((s) => nino(s)).join(" · ")}</dd>
                  <dt className="text-muted-foreground">Robustness</dt>
                  <dd>
                    {m.variantsPerAsset} variants: {m.featureSets.length} feature sets ({m.featureSets.join(", ")}) x{" "}
                    {m.gridStates.length} state counts x {m.gridPriors.length} priors x {m.gridRules.length} rules x maps
                  </dd>
                  <dt className="text-muted-foreground">Source</dt>
                  <dd>{m.source}</dd>
                </dl>
                <p className="rounded-lg bg-muted/60 p-2.5 text-xs">
                  <span className="font-medium">Research verdict: </span>
                  {nino(m.researchVerdict)}
                </p>
                <div className="flex flex-wrap items-center gap-2">
                  <Button
                    size="sm"
                    variant="outline"
                    onClick={() => {
                      setModel(m.code)
                      formRef.current?.scrollIntoView({ behavior: "smooth", block: "start" })
                    }}
                  >
                    <PlayIcon />
                    Train this model
                  </Button>
                  {m.lastRunId && (
                    <Link href={hmmRunHref(m.lastRunId)} className={buttonVariants({ variant: "ghost", size: "sm" })}>
                      Latest result
                    </Link>
                  )}
                  <span className="text-xs text-muted-foreground">
                    {m.runs} run{m.runs === 1 ? "" : "s"}
                  </span>
                </div>
              </CardContent>
            </Card>
          ))}
        </div>
        <p className="text-xs text-muted-foreground">
          More models (macro data and others) are added in the backend (HmmModels): each one is a set of monthly series,
          its states, prior and map.
        </p>
      </section>

      {/* the training form */}
      <div ref={formRef} className="scroll-mt-4">
        <Card>
          <CardHeader>
            <CardTitle>Train a model</CardTitle>
            <CardDescription>
              The first run of a model trains every quarterly fit (about a minute with robustness); later runs reuse the
              stored fits and take seconds, for any asset.
            </CardDescription>
          </CardHeader>
          <CardContent className="flex flex-col gap-4">
            <div className="grid gap-4 lg:grid-cols-[minmax(0,1fr)_minmax(0,1.4fr)]">
              <div className="flex flex-col gap-1.5">
                <Label>Model</Label>
                <Select items={modelItems} value={model} onValueChange={(v) => v && setModel(String(v))}>
                  <SelectTrigger aria-label="Model" className="w-full">
                    <SelectValue placeholder="Model" />
                  </SelectTrigger>
                  <SelectContent>
                    {modelItems.map((m) => (
                      <SelectItem key={m.value} value={m.value}>
                        {m.label}
                      </SelectItem>
                    ))}
                  </SelectContent>
                </Select>
                {chosen && <p className="text-xs text-muted-foreground">{nino(chosen.summary)}</p>}
              </div>
              <div className="flex flex-col gap-1.5">
                <Label htmlFor="hmm-asset">Asset: an index or any IDX stock with stored prices</Label>
                <div className="relative">
                  <SearchIcon className="pointer-events-none absolute top-1/2 left-2.5 size-3.5 -translate-y-1/2 text-muted-foreground" />
                  <Input
                    id="hmm-asset"
                    value={query}
                    onChange={(e) => {
                      setQuery(e.target.value)
                      if (!e.target.value.trim()) setOptions([])
                    }}
                    placeholder="Search a ticker or a name: LSIP, Bank Mandiri ..."
                    className="pl-8"
                    autoComplete="off"
                  />
                  {searching && (
                    <LoaderIcon className="absolute top-1/2 right-2.5 size-3.5 -translate-y-1/2 animate-spin text-muted-foreground" />
                  )}
                </div>
                {options.length > 0 && query.trim() && (
                  <div className="max-h-56 overflow-y-auto rounded-lg border">
                    {options.map((o) => (
                      <button
                        key={o.kind + o.code}
                        type="button"
                        onClick={() => {
                          setAsset(o)
                          setQuery("")
                          setOptions([])
                        }}
                        className="flex w-full items-center gap-2 px-3 py-1.5 text-left text-sm hover:bg-muted/60"
                      >
                        <span className="w-14 shrink-0 font-medium">{o.code}</span>
                        <span className="min-w-0 flex-1 truncate">{o.name}</span>
                        <span className="shrink-0 text-xs text-muted-foreground">
                          {o.kind === "INDEX" ? "index" : (o.sector ?? "stock")} · from {formatDate(o.firstDate)}
                        </span>
                      </button>
                    ))}
                  </div>
                )}
                <div className="flex flex-wrap gap-1.5">
                  {QUICK.map((code) => (
                    <Button
                      key={code}
                      size="xs"
                      variant={asset?.code === code ? "default" : "outline"}
                      onClick={() => pickQuick(code)}
                    >
                      {code}
                    </Button>
                  ))}
                </div>
              </div>
            </div>

            <div className="flex flex-wrap items-end gap-x-6 gap-y-3">
              <div className="flex flex-col gap-1 text-sm">
                <span className="text-xs text-muted-foreground">Selected</span>
                {asset ? (
                  <span>
                    <span className="font-medium">{asset.code}</span> · {asset.name}
                    {asset.firstDate && (
                      <span className="text-muted-foreground">
                        {" "}
                        ({formatDate(asset.firstDate)} - {formatDate(asset.lastDate)})
                      </span>
                    )}
                  </span>
                ) : (
                  <span className="text-muted-foreground">Choose an asset</span>
                )}
              </div>
              {asset?.kind === "STOCK" && (
                <div className="flex flex-col gap-1.5">
                  <Label>Basis</Label>
                  <Select
                    items={[
                      { value: "TOTAL_RETURN", label: "Total return (dividends reinvested)" },
                      { value: "PRICE", label: "Price only" },
                    ]}
                    value={basis}
                    onValueChange={(v) => v && setBasis(v as "TOTAL_RETURN" | "PRICE")}
                  >
                    <SelectTrigger aria-label="Basis" className="min-w-[260px]">
                      <SelectValue />
                    </SelectTrigger>
                    <SelectContent>
                      <SelectItem value="TOTAL_RETURN">Total return (dividends reinvested)</SelectItem>
                      <SelectItem value="PRICE">Price only</SelectItem>
                    </SelectContent>
                  </Select>
                </div>
              )}
              <label className="flex items-center gap-2 text-sm">
                <Checkbox checked={robustness} onCheckedChange={(v) => setRobustness(Boolean(v))} />
                Robustness grid ({chosen?.variantsPerAsset ?? 0} variants)
              </label>
              <Button onClick={train} disabled={!asset || !model || submitting} className="ml-auto">
                {submitting ? <LoaderIcon className="animate-spin" /> : <PlayIcon />}
                Train
              </Button>
            </div>
            {error && (
              <p role="alert" className="flex items-start gap-2 text-xs text-destructive">
                <CircleAlertIcon className="mt-px size-3.5 shrink-0" />
                <span>{error}</span>
              </p>
            )}
          </CardContent>
        </Card>
      </div>

      {/* the runs */}
      <Card>
        <CardHeader>
          <CardTitle>Runs</CardTitle>
          <CardDescription>
            The latest training runs of every user, newest first. CAGR after costs; the share of variants is the
            robustness grid&apos;s share beating buy-and-hold.
          </CardDescription>
        </CardHeader>
        <CardContent className="px-0">
          {runs.length === 0 ? (
            <p className="px-4 text-sm text-muted-foreground">No runs yet: train a model above.</p>
          ) : (
            <div className="overflow-x-auto">
              <Table>
                <TableHeader>
                  <TableRow>
                    <TableHead className="pl-4">Asset</TableHead>
                    <TableHead>Model</TableHead>
                    <TableHead>Status</TableHead>
                    <TableHead>Verdict</TableHead>
                    <TableHead className="text-right">Headline vs B&amp;H, whole</TableHead>
                    <TableHead className="text-right">Without last year</TableHead>
                    <TableHead className="text-right">Variants beating B&amp;H</TableHead>
                    <TableHead>Regime now</TableHead>
                    <TableHead>Started</TableHead>
                    <TableHead className="pr-4" />
                  </TableRow>
                </TableHeader>
                <TableBody>
                  {runs.map((r) => {
                    const s = r.summary
                    const whole = s?.WHOLE
                    const ex = s?.EX_LAST_YEAR
                    return (
                      <TableRow key={r.runId}>
                        <TableCell className="pl-4">
                          <Link href={hmmRunHref(r.runId)} className="font-medium hover:underline">
                            {r.asset}
                          </Link>
                          <span className="ml-1.5 text-xs text-muted-foreground">
                            {r.assetKind === "INDEX" ? "index" : r.basis === "TOTAL_RETURN" ? "total return" : "price"}
                          </span>
                        </TableCell>
                        <TableCell className="max-w-[220px] truncate">{nino(r.modelName)}</TableCell>
                        <TableCell>
                          <div className="flex flex-col gap-0.5">
                            <StatusBadge run={r} />
                            {isActive(r.status) && r.stage && (
                              <span className="max-w-[220px] truncate text-[11px] text-muted-foreground">{r.stage}</span>
                            )}
                            {r.status === "FAILED" && r.error && (
                              <span className="max-w-[260px] truncate text-[11px] text-destructive" title={r.error}>
                                {r.error}
                              </span>
                            )}
                          </div>
                        </TableCell>
                        <TableCell>{s ? <VerdictBadge level={s.verdictLevel} /> : "—"}</TableCell>
                        <TableCell className="text-right tabular-nums">
                          {whole ? (
                            <>
                              <span className={toneOf((whole.headline ?? 0) - (whole.bh ?? 0))}>
                                {signedPct(whole.headline)}
                              </span>
                              <span className="text-muted-foreground"> vs {signedPct(whole.bh)}</span>
                            </>
                          ) : (
                            "—"
                          )}
                        </TableCell>
                        <TableCell className="text-right tabular-nums">
                          {ex && ex.headline !== undefined && ex.bh !== undefined ? (
                            <span className={toneOf((ex.headline ?? 0) - (ex.bh ?? 0))}>
                              {pts((ex.headline ?? 0) - (ex.bh ?? 0))}
                            </span>
                          ) : (
                            "—"
                          )}
                        </TableCell>
                        <TableCell className="text-right tabular-nums">
                          {ex?.beatBh !== undefined && ex?.beatBh !== null ? (
                            <span>
                              {pct(ex.beatBh, 0)}
                              <span className="text-muted-foreground"> of {ex.variants} ({ex.label})</span>
                            </span>
                          ) : (
                            "—"
                          )}
                        </TableCell>
                        <TableCell>
                          {s?.regime ? (
                            <span className={cn("font-medium", REGIME_TEXT[s.regime as RegimeName])}>
                              {s.regime}
                              <span className="ml-1 text-xs font-normal text-muted-foreground">
                                {nino(s.state)} p {s.probability?.toFixed(2)}
                              </span>
                            </span>
                          ) : (
                            "—"
                          )}
                        </TableCell>
                        <TableCell className="text-xs whitespace-nowrap text-muted-foreground">
                          {formatTimestamp(r.createdAt)}
                          {r.durationSeconds !== null && <span> · {r.durationSeconds} s</span>}
                          {r.requestedBy && <span> · {r.requestedBy}</span>}
                        </TableCell>
                        <TableCell className="pr-4 text-right">
                          <div className="flex justify-end gap-1">
                            <Link href={hmmRunHref(r.runId)} className={buttonVariants({ variant: "outline", size: "xs" })}>
                              Open
                            </Link>
                            {!isActive(r.status) && (
                              <Button
                                size="icon-xs"
                                variant="ghost"
                                aria-label={`Delete the ${r.asset} run`}
                                onClick={() => setDeleting(r)}
                              >
                                <Trash2Icon />
                              </Button>
                            )}
                          </div>
                        </TableCell>
                      </TableRow>
                    )
                  })}
                </TableBody>
              </Table>
            </div>
          )}
        </CardContent>
      </Card>

      <AlertDialog open={deleting !== null} onOpenChange={(open) => !open && setDeleting(null)}>
        <AlertDialogContent>
          <AlertDialogHeader>
            <AlertDialogTitle>Delete the {deleting?.asset} run?</AlertDialogTitle>
            <AlertDialogDescription>
              {nino(deleting?.modelName)} on {deleting?.asset}, {formatTimestamp(deleting?.createdAt)}. The result is
              deleted; the trained fits stay stored for later runs.
            </AlertDialogDescription>
          </AlertDialogHeader>
          <AlertDialogFooter>
            <Button variant="outline" onClick={() => setDeleting(null)}>
              Cancel
            </Button>
            <Button variant="destructive" onClick={() => deleting && remove(deleting)}>
              Delete
            </Button>
          </AlertDialogFooter>
        </AlertDialogContent>
      </AlertDialog>
    </>
  )
}
