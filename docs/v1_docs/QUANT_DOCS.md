# Quant › HMM: hidden Markov model regimes trained by the backend

Sidebar › Quant (between Companies and Portfolio, permission COMPANIES) has three pages: **HMM** (`/quant/hmm`),
**GARCH (Later)** and **Backtest (Later)** (placeholders). Request: `instruction/INSTRUCTION.md`.

HMM is the Java version of the research notebooks 9 and 10
(`jupyter_notebook/quant_idx/4_el_nino_markov_models/9-el-nino-hmm.ipynb`,
`5_el_nino_la_nina_markov_model_inverted/10-el-nino-hmm-inverted.ipynb`): a Gaussian hidden Markov model is **trained
in the backend** (no Python) on monthly climate data, its states become BUY / HOLD / SELL, and the signal is backtested
on IHSG, LQ45 or any IDX stock with stored prices.

**Research only.** No score, Screening step or Portfolio › Analysis step reads these runs. Both models failed the
research test protocol (journal sections 16 - 17); the page shows that verdict with every run.

## 1. The models (`quant/hmm/model/HmmModels`)

| Code | Model | Map | Research verdict |
|---|---|---|---|
| `ENSO_HMM` | El Niño / La Niña HMM (notebook 9) | fixed: La Niña-like = BUY, El Niño-like = SELL; learned: best / worst past next-month return of the asset | no robust edge (19% / 35% of variants beat buy-and-hold on IHSG / LQ45 over 2016-2025) |
| `ENSO_HMM_INVERTED` | El Niño / La Niña HMM, inverted (notebook 10) | inverted: El Niño-like = BUY, La Niña-like = SELL; the original map for comparison | rejected (0 of 72 IHSG variants beat buy-and-hold over 2016-2025) |

Both read RONI (`GL_ENSO_RONI`), its 3-month change and the IOD (`GL_IOD_DMI`); the robustness grid adds SOI
(`GL_SOI`) and Indonesia's SPI-3 drought (mean of `ID_SPI3_SUM_PALM`, `ID_SPI3_KAL_PALM`, `ID_SPI3_KAL_COAL`,
`ID_SPI3_JAVA_RICE`). **A new model** (macro data, ...) is one more `HmmModelDef` in `HmmModels`: its features
(`FeatureDef`: a `macro_series` code, a change over n months, or a mean of several codes; monthly, with a
`release_date`), feature sets, states, prior, ordering feature, maps, strategies and grid. It then appears in the model
list and the training form.

## 2. How a run works (`quant/hmm/HmmAnalysis`, `quant/hmm/engine/*`)

| Step | What | Where |
|---|---|---|
| Data | `macro_series`, first revision of each month, **by `release_date`**; a month is known on the latest release of its features. The asset: `index_daily` (IHSG, LQ45) or `price_daily` via `TechnicalRepository.bars` (exchange currency; stocks on a total-return basis by default, or price only) | `QuantHmmRepository.observations`, `FeatureBuilder`, `QuantHmmService.asset` |
| Walk-forward | quarter starts from 2016-01-01 to the asset's last day; each fit uses only the months known before its quarter; clip at the training window's 0.5% / 99.5% quantiles, standardise with its mean / SD | `WalkForward` |
| Training | Gaussian HMM, diagonal covariance, K = 3, sticky transition prior 30, EM (at most 500 iterations, tol 1e-4), best of seeds 0 - 5 by log-likelihood. Same algorithm and same random numbers as hmmlearn 0.3.3: numpy's MT19937 `RandomState` (`NumpyRandom`), scikit-learn's k-means++ / Lloyd (`KMeans`), hmmlearn's EM arithmetic (`HmmTrainer`) | `HmmTrainer`, `KMeans`, `NumpyRandom` |
| States | ordered by their mean RONI after every fit (label switching); filtered probabilities only (forward algorithm, no Viterbi or smoothing) | `GaussianHmm.filter` |
| Regimes | most likely state; below 0.5 probability = HOLD; a month takes effect on the first trading day **after** its release (decided at that close, held from the next day) | `Regimes` |
| Rules | HOLD keeps (starts in cash), HOLD = 50%, SMA 200 + veto; benchmarks buy-and-hold and price > SMA 200 | `Backtest` |
| Returns | held = yesterday's signal, 0.25% per unit of exposure traded, cash 0%; periods: 2016-today, 2016-2020, 2021-today, 2016-(last year - 1) | `Backtest.netReturns`, `stats` |
| Robustness | every feature set x K (2, 3, 4) x prior (10, 30) x map x rule (144 variants for `ENSO_HMM`, 72 + 72 comparison for the inverted model); a variant beats a benchmark by more than 1e-6 | `HmmAnalysis.robustness` |
| Distribution | monthly returns, histogram and normal fit, skew / excess kurtosis / Jarque-Bera (scipy's biased moments), 5% VaR normal and historical, expected shortfall, worst month; daily returns on invested days with a normal Q-Q (Filliben quantiles as scipy's `probplot`) | `HmmAnalysis.distribution`, `Num` |
| Verdict | PASS only if the headline rule beats buy-and-hold **and** SMA 200 over the whole window and without the last year **and** more than half of the variants beat both in both; FAIL otherwise; UNTESTED without the grid | `HmmAnalysis.summary` |

**Fits are stored** (`quant_hmm_fit`): a fit depends only on its training data and settings, not on the asset, so the
first run of a model trains every quarterly fit of every configuration (~50 s with the grid, 1,056 fits), and later runs
for any asset reuse them (under a second). The key is a SHA-256 of the trainer version, the settings and the exact
standardised training data: a new month or a revised value gives a new key. The table can be emptied safely.

Runs are processed one at a time (`QuantHmmQueue`, in memory); the grid trains on `QuantHmmPool`
(`neracalab.quant.hmm.threads`, default the processors less one, at most 4, low-priority threads). Runs left QUEUED or
RUNNING by a restart are marked FAILED at the next start (not in the tests: `neracalab.jobs.recover-on-start=false`).

## 3. Parity with the notebooks

| Check | Result |
|---|---|
| `HmmTrainerTest`: numpy `random_sample` / `dirichlet` (90 rows), scikit-learn k-means centres (24 fits), hmmlearn single-seed fits (24: log-likelihood, iterations, means, transitions) | equal to 1e-15 / 1e-10 / 1e-6; reference values from `instruction/quant/hmm_java_parity/export_reference.py` (numpy 2.5.4, scikit-learn 1.9.1, hmmlearn 0.3.3) |
| `EnsoNotebookParityTest`: the 44 quarterly fits trained in Java vs the notebook's exported fits; monthly regimes, states, probabilities, labels; 2,631 daily exposures of every strategy; CAGR, max DD, Sharpe, exposure, trades of the four periods, notebooks 9 and 10 | means within 2.4e-12; every month, day and figure equal (figures to the CSVs' 5 decimals) |
| `HmmAnalysisTest`: the whole run on the notebook's inputs vs `9_results.csv`, `9_regime_returns.csv`, `9_distribution.csv` (IHSG); the result is valid JSON (no NaN) | equal |
| Live run on the database (2026-12-02): IHSG `ENSO_HMM` vs `9_robustness.csv`, LQ45 `ENSO_HMM_INVERTED` vs `10_robustness.csv` | all 144 variants equal in 2016-2020 and 2016-2025 (within 5e-6); the periods to today differ only by the trading days added after 2026-11-23 |

Fixtures: `backend/src/test/resources/quant/enso/` (the notebooks' `hmm_months.csv`, `hmm_params.csv`,
`ihsg_close.csv` from `4_el_nino_markov_models/java/data`, their `9_*` / `10_*` CSVs, and the `reference_*.csv`).

## 4. API (`QuantHmmController`, permission COMPANIES; the runs are shared research)

| Method | Path | Answer |
|---|---|---|
| GET | `/api/v1/quant/hmm/models` | the models: settings, features, strategies, grid, research verdict, run count, latest run |
| GET | `/api/v1/quant/hmm/assets?query=` | IHSG, LQ45 and the stocks with stored prices matching the query |
| POST | `/api/v1/quant/hmm/runs` `{"model","assetKind"?,"asset","basis"?,"robustness"?}` | 202, the queued run. 400: unknown model / index / ticker, TOTAL_RETURN on an index, a stock without a year of prices after 2016; 409: 20 runs already waiting |
| GET | `/api/v1/quant/hmm/runs?model=` | the latest 200 runs (no result): status, stage, error, the summary figures |
| GET | `/api/v1/quant/hmm/runs/{id}` | the run and, once SUCCEEDED, its result (`HmmResult`, version 1) |
| DELETE | `/api/v1/quant/hmm/runs/{id}` | 204; 409 while it is queued or running |

```bash
curl -H "$AUTH" http://localhost:8080/api/v1/quant/hmm/models
curl -H "$AUTH" -H "Content-Type: application/json" -d '{"model":"ENSO_HMM","asset":"LSIP","basis":"TOTAL_RETURN"}' \
     http://localhost:8080/api/v1/quant/hmm/runs                       # 202 {"runId": ...}
curl -H "$AUTH" http://localhost:8080/api/v1/quant/hmm/runs/<runId>   # status, then the result
```

## 5. Tables (`V1.0.65__schema_quant_hmm.sql`)

| Table | Columns | Notes |
|---|---|---|
| `quant_hmm_run` | `run_id` PK, `model_code`, `asset_kind` (INDEX / STOCK), `asset_code`, `exchange`, `basis` (PRICE / TOTAL_RETURN), `robustness`, `status` (QUEUED / RUNNING / SUCCEEDED / FAILED), `stage`, `error`, `requested_by` → `users` (set null), `requested_by_name`, `created_at`, `started_at`, `finished_at`, `last_day`, `summary` JSONB, `result` JSONB | the result is everything the page shows (~0.9 MB) |
| `quant_hmm_fit` | `fit_key` CHAR(64) PK, `states`, `prior`, `train_months`, `model` JSONB (start, trans, means, vars; standardised units, trainer order), `log_likelihood`, `seed`, `iterations`, `converged`, `created_at` | a cache: safe to empty |

## 6. The page (`frontend/src/components/quant/`)

`/quant/hmm` (`hmm-home.tsx`): the **model list** (description, features and their series, settings, strategies,
robustness grid, research verdict, runs, latest result), **Train a model** (model, an asset searched by ticker or name
or a quick pick: IHSG, LQ45, LSIP, SIMP, AALI, BMRI, BBNI, ASII; basis for stocks; robustness on / off) and the **runs**
(status, verdict, headline vs buy-and-hold, the share of variants beating buy-and-hold without the last year, the regime
now; refreshed while one runs; delete).

`/quant/hmm/{id}` (`hmm-report.tsx`, charts in `hmm-charts.tsx`; polled every 2.5 s while it runs), six tabs:

| Tab | Content |
|---|---|
| Model summary | the verdict and the figures behind it, regime now, exposure now, today's standing per map, the model and its data (inputs, last published), caveats, what the research found |
| Backtest | backtesting HMM result: growth of 1 (log) of every strategy; results by period; the asset with the regime in force (shaded) and the exposure of each rule |
| Regimes | the model's inputs shaded by regime; state probabilities; the asset's return by regime (with Welch's t); the states' means and persistence; the quarterly fits; the monthly regimes |
| Robustness | robustness plots: the share of variants beating buy-and-hold / SMA 200 / both per period; the heatmap of median excess by feature set x states; every variant by map and rule (excess or drawdown); which setting matters |
| Distribution | distribution plots: monthly histogram vs the normal with both 5% VaRs per strategy; the statistics |
| Q-Q & tail risk | Q-Q plots per strategy and all on one plot (in SDs); tail-risk plots (VaR normal and historical, expected shortfall, worst month) and their table |

Colours: benchmarks neutral (buy-and-hold the text ink, SMA 200 gray, dashed), HMM rules the app's validated categorical
order (`--series-1 .. 4`); BUY / HOLD / SELL always named next to their colour.

## 7. Tests

`HmmTrainerTest`, `EnsoNotebookParityTest`, `HmmAnalysisTest` (`backend/src/test/java/com/neracalab/backend/quant/hmm/`):
plain JUnit, no database, about 15 s together:
`cd backend && ./mvnw -o -q test -Dtest='HmmTrainerTest,EnsoNotebookParityTest,HmmAnalysisTest'`.
