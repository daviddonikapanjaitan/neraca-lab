package com.neracalab.backend.quant.hmm;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.NavigableMap;
import java.util.TreeMap;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Consumer;
import java.util.function.Predicate;

import com.neracalab.backend.quant.hmm.HmmResult.Coverage;
import com.neracalab.backend.quant.hmm.HmmResult.DimensionRow;
import com.neracalab.backend.quant.hmm.HmmResult.HeatCell;
import com.neracalab.backend.quant.hmm.HmmResult.Period;
import com.neracalab.backend.quant.hmm.HmmResult.Qq;
import com.neracalab.backend.quant.hmm.HmmResult.RegimeReturn;
import com.neracalab.backend.quant.hmm.HmmResult.RobustSummary;
import com.neracalab.backend.quant.hmm.HmmResult.StrategyDistribution;
import com.neracalab.backend.quant.hmm.HmmResult.StrategyStats;
import com.neracalab.backend.quant.hmm.HmmResult.Variant;
import com.neracalab.backend.quant.hmm.engine.Backtest;
import com.neracalab.backend.quant.hmm.engine.FeatureMonth;
import com.neracalab.backend.quant.hmm.engine.Num;
import com.neracalab.backend.quant.hmm.engine.PositionRule;
import com.neracalab.backend.quant.hmm.engine.PriceSeries;
import com.neracalab.backend.quant.hmm.engine.Regime;
import com.neracalab.backend.quant.hmm.engine.RegimeMap;
import com.neracalab.backend.quant.hmm.engine.Regimes;
import com.neracalab.backend.quant.hmm.engine.Regimes.MonthlySignal;
import com.neracalab.backend.quant.hmm.engine.WalkForward;
import com.neracalab.backend.quant.hmm.model.FeatureBuilder;
import com.neracalab.backend.quant.hmm.model.FeatureBuilder.Obs;
import com.neracalab.backend.quant.hmm.model.FeatureDef;
import com.neracalab.backend.quant.hmm.model.HmmModelDef;
import com.neracalab.backend.quant.hmm.model.StrategyDef;

/**
 * One run of Quant &gt; HMM, the Java version of research notebooks 9 and 10: the quarterly walk-forward of the
 * headline model, its BUY / HOLD / SELL regimes, the headline backtest against buy-and-hold and SMA 200 (whole test
 * window, both halves, and without the last year), the asset's return by regime, the robustness grid, the return
 * distributions, Q-Q and tail risk, today's standing and the model summary. Pure computation: the data comes in,
 * {@link HmmResult} goes out.
 */
public final class HmmAnalysis {

    /** The test window starts here (the research protocol: 2016-01 to today). */
    public static final LocalDate TEST_START = LocalDate.of(2016, 1, 1);
    /** a variant must beat a benchmark by more than this (a variant equal to buy-and-hold does not beat it) */
    static final double TOLERANCE = 1e-6;
    private static final int QQ_TAIL = 60;
    private static final int QQ_MIDDLE = 280;

    /** The asset traded. */
    public record AssetData(String kind, String code, String name, String basis, String basisLabel, PriceSeries px) {
    }

    /** One position series of the headline backtest. */
    private record Run(StrategyDef strategy, double[] signal, Backtest.Returns returns) {
    }

    private final HmmModelDef model;
    private final AssetData asset;
    private final Map<String, NavigableMap<YearMonth, Obs>> series;
    private final FitStore store;
    private final ExecutorService pool;
    private final Consumer<String> progress;
    private final AtomicLong trained = new AtomicLong();
    private final AtomicLong reused = new AtomicLong();

    public HmmAnalysis(HmmModelDef model, AssetData asset, Map<String, NavigableMap<YearMonth, Obs>> series,
                       FitStore store, ExecutorService pool, Consumer<String> progress) {
        this.model = model;
        this.asset = asset;
        this.series = series;
        this.store = store;
        this.pool = pool;
        this.progress = progress == null ? s -> { } : progress;
    }

    public HmmResult run(boolean withRobustness) {
        PriceSeries px = asset.px();
        LocalDate lastDay = px.last();
        if (lastDay.isBefore(TEST_START)) {
            throw new IllegalStateException(asset.code() + " has no prices after " + TEST_START);
        }
        List<LocalDate> refits = WalkForward.refitDates(TEST_START, lastDay);
        if (refits.isEmpty()) {
            throw new IllegalStateException("no quarterly refit between " + TEST_START + " and " + lastDay);
        }
        List<Period> periods = periods(px, lastDay);
        List<String> headKeys = model.headlineFeatures();
        List<FeatureDef> headFeatures = headKeys.stream().map(model::feature).toList();
        List<FeatureMonth> months = FeatureBuilder.months(headFeatures, series);
        int orderIdx = headKeys.indexOf(model.orderFeature());

        // 1. the headline model
        progress.accept("Training the headline model (" + refits.size() + " quarterly fits)");
        List<WalkForward.Step> head = WalkForward.run(months, refits, lastDay, orderIdx,
                FitStore.cached(store, model.k(), model.prior(), model.seeds(), trained, reused));

        // 2. regimes under every map
        progress.accept("Regimes and the headline backtest");
        Map<RegimeMap, List<MonthlySignal>> monthly = new LinkedHashMap<>();
        Map<RegimeMap, Regime[]> daily = new LinkedHashMap<>();
        for (RegimeMap map : model.allMaps()) {
            List<MonthlySignal> m = Regimes.monthly(head, px, map, Regimes.P_MIN);
            monthly.put(map, m);
            daily.put(map, Regimes.daily(m, px.dates()));
        }

        // 3. the headline backtest
        boolean[] above = Backtest.aboveSma(px.close(), Backtest.SMA_DAYS);
        List<Run> runs = new ArrayList<>();
        for (StrategyDef s : model.strategies()) {
            double[] signal = switch (s.kind()) {
                case BUY_AND_HOLD -> Backtest.ones(px.size());
                case SMA -> Backtest.toDouble(above);
                case HMM -> Backtest.exposure(daily.get(s.map()), s.rule(), above);
            };
            runs.add(new Run(s, signal, Backtest.netReturns(px, signal, TEST_START)));
        }
        List<StrategyStats> results = new ArrayList<>();
        for (Run r : runs) {
            for (Period p : periods) {
                Backtest.Returns slice = r.returns().slice(p.from(), p.to());
                if (slice.size() > 0) {
                    results.add(stats(r.strategy().key(), p.key(), Backtest.stats(slice)));
                }
            }
        }

        List<RegimeMap> strategyMaps = model.strategies().stream().filter(s -> s.map() != null).map(StrategyDef::map)
                .distinct().toList();
        List<RegimeReturn> regimeReturns = regimeReturns(px, daily, strategyMaps, periods);

        // 4. robustness
        HmmResult.Robustness robustness = null;
        if (withRobustness) {
            robustness = robustness(px, refits, lastDay, periods, above, runs, head);
        }

        // 5. distributions, Q-Q, tail risk
        progress.accept("Return distributions, Q-Q and tail risk");
        HmmResult.Distribution distribution = distribution(runs);

        HmmResult.Settings settings = new HmmResult.Settings(model.code(), model.name(), model.headlineFeatureSet(),
                headKeys, headFeatures.stream().map(FeatureDef::label).toList(), model.k(), model.prior(),
                model.seeds().length, Regimes.P_MIN, Backtest.COST, TEST_START, lastDay, refits.size(),
                model.allMaps().stream().map(RegimeMap::key).toList(), withRobustness, model.stateNames()[0],
                model.stateNames()[1]);
        HmmResult.Asset assetInfo = new HmmResult.Asset(asset.kind(), asset.code(), asset.name(), asset.basis(),
                asset.basisLabel(), px.dates().get(0), lastDay, px.size(), px.close()[px.size() - 1]);
        List<HmmResult.Strategy> strategies = model.strategies().stream()
                .map(s -> new HmmResult.Strategy(s.key(), s.name(), s.color(), s.kind().name(),
                        s.map() == null ? null : s.map().key(), s.rule() == null ? null : s.rule().label(),
                        s.benchmark()))
                .toList();

        HmmResult.Today today = today(px, above, monthly, runs);
        HmmResult partial = new HmmResult(HmmResult.VERSION, settings, assetInfo, coverage(), periods, strategies,
                results, states(head, monthly), fits(head), monthRows(monthly, head), daily(px, above, daily, runs),
                regimeReturns, robustness, distribution, today, null);
        return new HmmResult(partial.version(), settings, assetInfo, partial.data(), periods, strategies, results,
                partial.states(), partial.fits(), partial.months(), partial.daily(), regimeReturns, robustness,
                distribution, today, summary(partial));
    }

    // ------------------------------------------------------------------ periods

    private static List<Period> periods(PriceSeries px, LocalDate lastDay) {
        int end = lastDay.getYear();
        List<Period> out = new ArrayList<>();
        out.add(period(px, "WHOLE", TEST_START.getYear() + "-" + end, TEST_START, null));
        out.add(period(px, "FIRST_HALF", "2016-2020", TEST_START, LocalDate.of(2020, 12, 31)));
        out.add(period(px, "SECOND_HALF", "2021-" + end, LocalDate.of(2021, 1, 1), null));
        out.add(period(px, "EX_LAST_YEAR", TEST_START.getYear() + "-" + (end - 1), TEST_START,
                LocalDate.of(end - 1, 12, 31)));
        return out;
    }

    private static Period period(PriceSeries px, String key, String label, LocalDate from, LocalDate to) {
        int days = 0;
        for (LocalDate d : px.dates()) {
            if (!d.isBefore(from) && (to == null || !d.isAfter(to))) {
                days++;
            }
        }
        return new Period(key, label, from, to, days);
    }

    private static StrategyStats stats(String key, String period, Backtest.Stats s) {
        return new StrategyStats(key, period, Num.finite(s.cagr()), Num.finite(s.vol()), Num.finite(s.sharpe()),
                Num.finite(s.maxDd()), Num.finite(s.calmar()), Num.finite(s.exposure()), s.trades(),
                Num.finite(s.growth()));
    }

    // ------------------------------------------------------------------ data coverage

    private List<Coverage> coverage() {
        List<Coverage> out = new ArrayList<>();
        for (FeatureDef f : model.features()) {
            List<FeatureMonth> m;
            try {
                m = FeatureBuilder.months(List.of(f), series);
            } catch (IllegalStateException e) {
                continue;
            }
            if (m.isEmpty()) {
                continue;
            }
            LocalDate lastRelease = m.stream().map(FeatureMonth::known).max(LocalDate::compareTo).orElse(null);
            FeatureMonth last = m.get(m.size() - 1);
            out.add(new Coverage(f.key(), f.label(), String.join(", ", f.codes()), m.get(0).periodEnd(),
                    last.periodEnd(), lastRelease, Num.finite(last.x()[0])));
        }
        return out;
    }

    // ------------------------------------------------------------------ states and fits

    private String stateName(int s, int k) {
        if (s == 0) {
            return model.stateNames()[0];
        }
        if (s == k - 1) {
            return model.stateNames()[1];
        }
        return k == 3 ? "neutral" : "neutral " + s;
    }

    private HmmResult.States states(List<WalkForward.Step> head, Map<RegimeMap, List<MonthlySignal>> monthly) {
        int k = model.k();
        int f = model.headlineFeatures().size();
        List<String> names = new ArrayList<>();
        for (int s = 0; s < k; s++) {
            names.add(stateName(s, k));
        }
        Map<String, List<String>> labels = new LinkedHashMap<>();
        for (RegimeMap map : monthly.keySet()) {
            if (map != RegimeMap.LEARNED) {
                labels.put(map.key(), Arrays.stream(map.fixedLabels(k)).map(Enum::name).toList());
            }
        }
        WalkForward.Fit last = head.get(head.size() - 1).fit();
        double[][] avg = new double[k][f];
        double[] persAvg = new double[k];
        for (WalkForward.Step step : head) {
            double[][] m = step.fit().meansRaw();
            for (int s = 0; s < k; s++) {
                for (int j = 0; j < f; j++) {
                    avg[s][j] += m[s][j] / head.size();
                }
                persAvg[s] += step.fit().model().trans()[s][s] / head.size();
            }
        }
        double[] persLast = new double[k];
        for (int s = 0; s < k; s++) {
            persLast[s] = last.model().trans()[s][s];
        }
        Map<String, Map<String, Integer>> learned = new LinkedHashMap<>();
        if (monthly.containsKey(RegimeMap.LEARNED)) {
            Map<LocalDate, String> perRefit = new TreeMap<>();
            for (MonthlySignal m : monthly.get(RegimeMap.LEARNED)) {
                perRefit.putIfAbsent(m.refit(), String.join("/", Arrays.stream(m.labels()).map(Enum::name).toList()));
            }
            Map<String, Integer> counts = new TreeMap<>();
            perRefit.values().forEach(l -> counts.merge(l, 1, Integer::sum));
            learned.put(RegimeMap.LEARNED.key(), counts);
        }
        return new HmmResult.States(names, labels, last.meansRaw(), avg, persLast, persAvg, last.refit(), learned);
    }

    private static List<HmmResult.Fit> fits(List<WalkForward.Step> head) {
        List<HmmResult.Fit> out = new ArrayList<>();
        for (WalkForward.Step step : head) {
            WalkForward.Fit fit = step.fit();
            int k = fit.model().states();
            double[] pers = new double[k];
            for (int s = 0; s < k; s++) {
                pers[s] = fit.model().trans()[s][s];
            }
            out.add(new HmmResult.Fit(fit.refit(), fit.trainMonths(), fit.lastTraining(), fit.logLikelihood(),
                    fit.seed(), fit.iterations(), fit.converged(), fit.meansRaw(), pers));
        }
        return out;
    }

    private static List<HmmResult.Month> monthRows(Map<RegimeMap, List<MonthlySignal>> monthly,
                                                   List<WalkForward.Step> head) {
        Map<LocalDate, double[]> features = new java.util.HashMap<>();
        for (WalkForward.FilteredMonth fm : head.get(head.size() - 1).months()) {
            features.put(fm.month().periodEnd(), fm.month().x());
        }
        for (WalkForward.Step step : head) {
            for (WalkForward.FilteredMonth fm : step.months()) {
                features.putIfAbsent(fm.month().periodEnd(), fm.month().x());
            }
        }
        List<MonthlySignal> base = monthly.values().iterator().next();
        List<HmmResult.Month> out = new ArrayList<>();
        for (int i = 0; i < base.size(); i++) {
            MonthlySignal m = base.get(i);
            Map<String, String> regimes = new LinkedHashMap<>();
            for (Map.Entry<RegimeMap, List<MonthlySignal>> e : monthly.entrySet()) {
                regimes.put(e.getKey().key(), e.getValue().get(i).regime().name());
            }
            out.add(new HmmResult.Month(m.periodEnd(), m.known(), m.effective(), m.refit(), m.state(), m.pState(),
                    m.probs(), regimes, features.get(m.periodEnd())));
        }
        return out;
    }

    // ------------------------------------------------------------------ daily

    private HmmResult.Daily daily(PriceSeries px, boolean[] above, Map<RegimeMap, Regime[]> regimes, List<Run> runs) {
        int start = px.firstOnOrAfter(TEST_START);
        int n = px.size() - start;
        double[] close = Arrays.copyOfRange(px.close(), start, px.size());
        double[] sma = Backtest.sma(px.close(), Backtest.SMA_DAYS);
        Double[] sma200 = new Double[n];
        for (int i = 0; i < n; i++) {
            sma200[i] = Num.finite(sma[start + i]);
        }
        Map<String, String[]> reg = new LinkedHashMap<>();
        for (Map.Entry<RegimeMap, Regime[]> e : regimes.entrySet()) {
            String[] r = new String[n];
            for (int i = 0; i < n; i++) {
                Regime g = e.getValue()[start + i];
                r[i] = g == null ? null : g.name();
            }
            reg.put(e.getKey().key(), r);
        }
        Map<String, double[]> exposure = new LinkedHashMap<>();
        Map<String, double[]> equity = new LinkedHashMap<>();
        for (Run r : runs) {
            exposure.put(r.strategy().key(), Arrays.copyOfRange(r.signal(), start, px.size()));
            equity.put(r.strategy().key(), Backtest.equity(r.returns().net()));
        }
        return new HmmResult.Daily(px.dates().subList(start, px.size()), close, sma200, reg, exposure, equity);
    }

    // ------------------------------------------------------------------ return by regime

    private static List<RegimeReturn> regimeReturns(PriceSeries px, Map<RegimeMap, Regime[]> daily,
                                                    List<RegimeMap> maps, List<Period> periods) {
        List<RegimeReturn> out = new ArrayList<>();
        for (RegimeMap map : maps) {
            Regime[] reg = daily.get(map);
            for (Period p : periods) {
                if (!p.key().equals("WHOLE") && !p.key().equals("EX_LAST_YEAR")) {
                    continue;
                }
                List<Double> all = new ArrayList<>();
                List<Regime> allReg = new ArrayList<>();
                for (int d = 1; d < px.size(); d++) {
                    LocalDate day = px.dates().get(d);
                    if (day.isBefore(p.from()) || (p.to() != null && day.isAfter(p.to()))) {
                        continue;
                    }
                    Regime r = reg[d - 1];          // the regime known at the close of the day before
                    if (r == null) {
                        continue;
                    }
                    all.add(px.close()[d] / px.close()[d - 1] - 1);
                    allReg.add(r);
                }
                for (Regime g : Regime.values()) {
                    List<Double> in = new ArrayList<>();
                    List<Double> rest = new ArrayList<>();
                    for (int i = 0; i < all.size(); i++) {
                        (allReg.get(i) == g ? in : rest).add(all.get(i));
                    }
                    double[] x = in.stream().mapToDouble(Double::doubleValue).toArray();
                    double[] y = rest.stream().mapToDouble(Double::doubleValue).toArray();
                    Double t = x.length > 20 && y.length > 20 ? Num.finite(Num.welchT(x, y)) : null;
                    out.add(new RegimeReturn(map.key(), p.key(), g.name(), x.length,
                            all.isEmpty() ? null : (double) x.length / all.size(),
                            x.length > 0 ? Num.finite(Num.mean(x) * Backtest.TRADING_DAYS) : null,
                            x.length > 1 ? Num.finite(Num.std(x) * Math.sqrt(Backtest.TRADING_DAYS)) : null, t));
                }
            }
        }
        return out;
    }

    // ------------------------------------------------------------------ robustness

    private record Config(String features, int k, double prior) {
    }

    private HmmResult.Robustness robustness(PriceSeries px, List<LocalDate> refits, LocalDate lastDay,
                                            List<Period> periods, boolean[] above, List<Run> runs,
                                            List<WalkForward.Step> head) {
        List<Config> configs = new ArrayList<>();
        for (String fs : model.featureSets().keySet()) {
            for (int k : model.gridKs()) {
                for (double prior : model.gridPriors()) {
                    configs.add(new Config(fs, k, prior));
                }
            }
        }
        progress.accept("Robustness: training " + configs.size() + " model configurations");
        Backtest.Returns bh = runs.stream().filter(r -> r.strategy().kind() == StrategyDef.Kind.BUY_AND_HOLD)
                .findFirst().orElseThrow().returns();
        Backtest.Returns sma = runs.stream().filter(r -> r.strategy().kind() == StrategyDef.Kind.SMA)
                .findFirst().orElseThrow().returns();
        List<RegimeMap> maps = new ArrayList<>(model.gridMaps());
        maps.addAll(model.comparisonMaps());

        List<Future<List<Variant>>> futures = new ArrayList<>();
        AtomicLong done = new AtomicLong();
        for (Config c : configs) {
            futures.add(pool.submit(() -> {
                List<Variant> rows = variants(c, px, refits, lastDay, periods, above, bh, sma, maps, head);
                long n = done.incrementAndGet();
                progress.accept("Robustness: " + n + " of " + configs.size() + " configurations done");
                return rows;
            }));
        }
        List<Variant> rows = new ArrayList<>();
        try {
            for (Future<List<Variant>> f : futures) {
                rows.addAll(f.get());
            }
        } catch (InterruptedException e) {
            futures.forEach(f -> f.cancel(true));
            Thread.currentThread().interrupt();
            throw new IllegalStateException("interrupted", e);
        } catch (ExecutionException e) {
            futures.forEach(f -> f.cancel(true));
            Throwable cause = e.getCause();
            throw cause instanceof RuntimeException re ? re : new IllegalStateException(cause);
        }

        List<RobustSummary> summary = new ArrayList<>();
        for (Period p : periods) {
            summary.add(robustSummary("primary", p.key(), rows, v -> v.primary() && v.period().equals(p.key())));
            for (RegimeMap map : maps) {
                summary.add(robustSummary(map.key(), p.key(), rows,
                        v -> v.map().equals(map.key()) && v.period().equals(p.key())));
            }
        }
        summary.removeIf(s -> s.n() == 0);

        List<DimensionRow> byDim = new ArrayList<>();
        for (Period p : periods) {
            if (!p.key().equals("WHOLE") && !p.key().equals("EX_LAST_YEAR")) {
                continue;
            }
            List<Variant> pv = rows.stream().filter(v -> v.primary() && v.period().equals(p.key())).toList();
            dimension(byDim, "rule", pv, Variant::rule, p.key());
            dimension(byDim, "map", pv, Variant::map, p.key());
            dimension(byDim, "features", pv, Variant::features, p.key());
            dimension(byDim, "states", pv, v -> String.valueOf(v.k()), p.key());
            dimension(byDim, "prior", pv, v -> String.format(Locale.ROOT, "%.0f", v.prior()), p.key());
        }

        List<HeatCell> heat = new ArrayList<>();
        for (Period p : periods) {
            for (String fs : model.featureSets().keySet()) {
                for (int k : model.gridKs()) {
                    double[] ex = rows.stream().filter(v -> v.primary() && v.period().equals(p.key())
                                    && v.features().equals(fs) && v.k() == k && v.excess() != null)
                            .mapToDouble(Variant::excess).toArray();
                    if (ex.length > 0) {
                        heat.add(new HeatCell(p.key(), fs, k, Num.finite(Num.quantile(ex, 0.5))));
                    }
                }
            }
        }
        Map<String, Double> bhCagr = new LinkedHashMap<>();
        Map<String, Double> smaCagr = new LinkedHashMap<>();
        for (Period p : periods) {
            Backtest.Returns b = bh.slice(p.from(), p.to());
            if (b.size() > 0) {
                bhCagr.put(p.key(), Num.finite(Backtest.cagr(b.net())));
                smaCagr.put(p.key(), Num.finite(Backtest.cagr(sma.slice(p.from(), p.to()).net())));
            }
        }
        int variants = (int) rows.stream().filter(v -> v.primary() && v.period().equals("WHOLE")).count();
        return new HmmResult.Robustness(configs.size(), variants, rows, summary, byDim, heat,
                List.copyOf(model.featureSets().keySet()), model.gridKs(), bhCagr, smaCagr, trained.get(),
                reused.get());
    }

    private List<Variant> variants(Config c, PriceSeries px, List<LocalDate> refits, LocalDate lastDay,
                                   List<Period> periods, boolean[] above, Backtest.Returns bh,
                                   Backtest.Returns sma, List<RegimeMap> maps, List<WalkForward.Step> head) {
        List<String> keys = model.featureSets().get(c.features());
        List<WalkForward.Step> steps;
        if (c.features().equals(model.headlineFeatureSet()) && c.k() == model.k() && c.prior() == model.prior()) {
            steps = head;
        } else {
            List<FeatureMonth> months = FeatureBuilder.months(keys.stream().map(model::feature).toList(), series);
            steps = WalkForward.run(months, refits, lastDay, keys.indexOf(model.orderFeature()),
                    FitStore.cached(store, c.k(), c.prior(), model.seeds(), trained, reused));
        }
        List<Variant> out = new ArrayList<>();
        for (RegimeMap map : maps) {
            Regime[] reg = Regimes.daily(Regimes.monthly(steps, px, map, Regimes.P_MIN), px.dates());
            boolean primary = model.gridMaps().contains(map);
            for (PositionRule rule : model.gridRules()) {
                Backtest.Returns r = Backtest.netReturns(px, Backtest.exposure(reg, rule, above), TEST_START);
                for (Period p : periods) {
                    Backtest.Returns n = r.slice(p.from(), p.to());
                    if (n.size() == 0) {
                        continue;
                    }
                    Backtest.Returns b = bh.slice(p.from(), p.to());
                    Backtest.Returns s = sma.slice(p.from(), p.to());
                    double cagr = Backtest.cagr(n.net());
                    double dd = Backtest.maxDd(n.net());
                    int trades = 0;
                    for (double t : n.trade()) {
                        if (t > 1e-9) {
                            trades++;
                        }
                    }
                    out.add(new Variant(c.features(), c.k(), c.prior(), map.key(), rule.label(), p.key(), primary,
                            Num.finite(cagr), Num.finite(cagr - Backtest.cagr(b.net())),
                            Num.finite(cagr - Backtest.cagr(s.net())), Num.finite(dd),
                            Num.finite(dd - Backtest.maxDd(b.net())), Num.finite(Backtest.sharpe(n.net())),
                            Num.finite(Num.mean(n.held())), trades));
                }
            }
        }
        return out;
    }

    private static boolean beats(Double excess) {
        return excess != null && excess > TOLERANCE;
    }

    private static RobustSummary robustSummary(String scope, String period, List<Variant> rows, Predicate<Variant> in) {
        List<Variant> v = rows.stream().filter(in).toList();
        if (v.isEmpty()) {
            return new RobustSummary(scope, period, 0, null, null, null, null, null, null, null);
        }
        double n = v.size();
        double[] ex = v.stream().filter(x -> x.excess() != null).mapToDouble(Variant::excess).toArray();
        double[] dd = v.stream().filter(x -> x.ddBetter() != null).mapToDouble(Variant::ddBetter).toArray();
        return new RobustSummary(scope, period, v.size(),
                v.stream().filter(x -> beats(x.excess())).count() / n,
                v.stream().filter(x -> beats(x.excessSma())).count() / n,
                v.stream().filter(x -> beats(x.excess()) && beats(x.excessSma())).count() / n,
                ex.length == 0 ? null : Num.finite(Num.quantile(ex, 0.5)),
                ex.length == 0 ? null : Num.finite(Num.min(ex)),
                ex.length == 0 ? null : Num.finite(Num.max(ex)),
                dd.length == 0 ? null : Num.finite(Num.quantile(dd, 0.5)));
    }

    private static void dimension(List<DimensionRow> out, String dim, List<Variant> rows,
                                  java.util.function.Function<Variant, String> value, String period) {
        Map<String, List<Variant>> groups = new LinkedHashMap<>();
        rows.forEach(v -> groups.computeIfAbsent(value.apply(v), x -> new ArrayList<>()).add(v));
        if (groups.size() < 2) {
            return;
        }
        for (Map.Entry<String, List<Variant>> e : groups.entrySet()) {
            List<Variant> v = e.getValue();
            double n = v.size();
            double[] ex = v.stream().filter(x -> x.excess() != null).mapToDouble(Variant::excess).toArray();
            out.add(new DimensionRow(dim, e.getKey(), period, v.size(),
                    v.stream().filter(x -> beats(x.excess())).count() / n,
                    v.stream().filter(x -> beats(x.excessSma())).count() / n,
                    ex.length == 0 ? null : Num.finite(Num.quantile(ex, 0.5))));
        }
    }

    // ------------------------------------------------------------------ distribution, Q-Q, tail risk

    private HmmResult.Distribution distribution(List<Run> runs) {
        Map<String, List<Backtest.MonthReturn>> monthly = new LinkedHashMap<>();
        double lo = Double.POSITIVE_INFINITY;
        double hi = Double.NEGATIVE_INFINITY;
        for (Run r : runs) {
            List<Backtest.MonthReturn> m = Backtest.monthly(r.returns());
            monthly.put(r.strategy().key(), m);
            for (Backtest.MonthReturn x : m) {
                lo = Math.min(lo, x.value());
                hi = Math.max(hi, x.value());
            }
        }
        if (!(lo <= hi)) {
            lo = -0.01;
            hi = 0.01;
        }
        double a = Math.floor(lo * 50) / 50;
        double b = Math.ceil(hi * 50) / 50;
        if (b <= a) {
            b = a + 0.02;
        }
        double[] edges = new double[36];
        for (int i = 0; i < edges.length; i++) {
            edges[i] = a + (b - a) * i / (edges.length - 1);
        }
        List<StrategyDistribution> out = new ArrayList<>();
        for (Run r : runs) {
            out.add(strategyDistribution(r, monthly.get(r.strategy().key()), edges));
        }
        return new HmmResult.Distribution(edges, out);
    }

    private static StrategyDistribution strategyDistribution(Run run, List<Backtest.MonthReturn> months,
                                                             double[] edges) {
        double[] m = months.stream().mapToDouble(Backtest.MonthReturn::value).toArray();
        int[] hist = new int[edges.length - 1];
        for (double v : m) {
            int bin = (int) Math.floor((v - edges[0]) / (edges[edges.length - 1] - edges[0]) * hist.length);
            hist[Math.max(0, Math.min(hist.length - 1, bin))]++;
        }
        double mu = Num.mean(m);
        double sd = Num.std(m);
        double z05 = Num.normPpf(0.05);
        double varN = mu + sd * z05;
        double varH = Num.quantile(m, 0.05);
        double esN = mu - sd * Num.normPdf(z05) / 0.05;
        double esH = Double.NaN;
        if (m.length > 0) {
            double sum = 0;
            int cnt = 0;
            for (double v : m) {
                if (v <= varH) {
                    sum += v;
                    cnt++;
                }
            }
            esH = cnt > 0 ? sum / cnt : Double.NaN;
        }
        int worstIdx = 0;
        int cash = 0;
        int crash = 0;
        for (int i = 0; i < m.length; i++) {
            if (m[i] < m[worstIdx]) {
                worstIdx = i;
            }
            if (m[i] == 0) {
                cash++;
            }
            if (m[i] <= -0.10) {
                crash++;
            }
        }
        Backtest.Returns r = run.returns();
        List<Double> inv = new ArrayList<>();
        for (int i = 0; i < r.size(); i++) {
            if (r.held()[i] > 0) {
                inv.add(r.net()[i]);
            }
        }
        double[] daily = inv.stream().mapToDouble(Double::doubleValue).toArray();
        Qq qq = qq(daily);
        return new StrategyDistribution(run.strategy().key(), m.length, hist, m,
                months.stream().map(x -> x.month().toString()).toList(),
                m.length == 0 ? null : (double) cash / m.length, Num.finite(mu), Num.finite(sd),
                Num.finite(Num.skew(m)), Num.finite(Num.excessKurtosis(m)), Num.finite(Num.jarqueBeraP(m)),
                Num.finite(varN), Num.finite(varH), Num.finite(esN), Num.finite(esH),
                m.length == 0 ? null : m[worstIdx], m.length == 0 ? null : months.get(worstIdx).month().toString(),
                m.length == 0 ? null : Num.max(m), crash,
                sd > 0 ? Num.finite(m.length * Num.normCdf(-0.10, mu, sd)) : null, daily.length,
                Num.finite(Num.mean(daily)), Num.finite(Num.std(daily)), Num.finite(Num.skew(daily)),
                Num.finite(Num.excessKurtosis(daily)), Num.finite(Num.jarqueBeraP(daily)),
                daily.length == 0 ? null : Num.min(daily), qq);
    }

    /** Normal Q-Q points of {@code x}, thinned (both tails kept whole). */
    static Qq qq(double[] x) {
        int n = x.length;
        if (n < 3) {
            return new Qq(new double[0], new double[0], null, null, n);
        }
        double[] sorted = x.clone();
        Arrays.sort(sorted);
        double[] theo = Num.fillibenQuantiles(n);
        double[] fit = Num.linearFit(theo, sorted);
        List<Integer> keep = new ArrayList<>();
        if (n <= 2 * QQ_TAIL + QQ_MIDDLE) {
            for (int i = 0; i < n; i++) {
                keep.add(i);
            }
        } else {
            for (int i = 0; i < QQ_TAIL; i++) {
                keep.add(i);
            }
            int a = QQ_TAIL;
            int b = n - QQ_TAIL;
            for (int j = 0; j < QQ_MIDDLE; j++) {
                int i = a + (int) Math.round((double) j * (b - 1 - a) / (QQ_MIDDLE - 1));
                if (keep.get(keep.size() - 1) < i) {
                    keep.add(i);
                }
            }
            for (int i = b; i < n; i++) {
                if (keep.get(keep.size() - 1) < i) {
                    keep.add(i);
                }
            }
        }
        double[] t = new double[keep.size()];
        double[] o = new double[keep.size()];
        for (int j = 0; j < keep.size(); j++) {
            t[j] = theo[keep.get(j)];
            o[j] = sorted[keep.get(j)];
        }
        return new Qq(t, o, Num.finite(fit[0]), Num.finite(fit[1]), n);
    }

    // ------------------------------------------------------------------ today

    private HmmResult.Today today(PriceSeries px, boolean[] above, Map<RegimeMap, List<MonthlySignal>> monthly,
                                  List<Run> runs) {
        int last = px.size() - 1;
        double[] sma = Backtest.sma(px.close(), Backtest.SMA_DAYS);
        Map<String, HmmResult.MonthSignal> lastSignal = new LinkedHashMap<>();
        for (Map.Entry<RegimeMap, List<MonthlySignal>> e : monthly.entrySet()) {
            List<MonthlySignal> m = e.getValue();
            if (m.isEmpty()) {
                continue;
            }
            MonthlySignal s = m.get(m.size() - 1);
            lastSignal.put(e.getKey().key(), new HmmResult.MonthSignal(s.periodEnd(), s.known(), s.effective(),
                    s.state(), stateName(s.state(), s.probs().length), s.pState(), s.probs(), s.regime().name(),
                    Arrays.stream(s.labels()).map(Enum::name).toList()));
        }
        Map<String, Double> exposureNow = new LinkedHashMap<>();
        for (Run r : runs) {
            exposureNow.put(r.strategy().key(), r.signal()[last]);
        }
        Map<String, Double> latest = new LinkedHashMap<>();
        Map<String, LocalDate> latestMonth = new LinkedHashMap<>();
        for (FeatureDef f : model.features()) {
            try {
                List<FeatureMonth> m = FeatureBuilder.months(List.of(f), series);
                if (!m.isEmpty()) {
                    latest.put(f.key(), m.get(m.size() - 1).x()[0]);
                    latestMonth.put(f.key(), m.get(m.size() - 1).periodEnd());
                }
            } catch (IllegalStateException e) {
                // a variant's series not stored: shown as missing
            }
        }
        return new HmmResult.Today(px.last(), px.close()[last], Num.finite(sma[last]), above[last], lastSignal,
                exposureNow, latest, latestMonth);
    }

    // ------------------------------------------------------------------ summary

    private HmmResult.Summary summary(HmmResult r) {
        StrategyDef headline = model.strategies().stream().filter(s -> !s.benchmark()).findFirst().orElseThrow();
        List<String> findings = new ArrayList<>();
        boolean headlinePasses = true;
        for (String period : List.of("WHOLE", "EX_LAST_YEAR")) {
            StrategyStats h = find(r.results(), headline.key(), period);
            StrategyStats b = find(r.results(), "bh", period);
            StrategyStats s = find(r.results(), "sma", period);
            String label = label(r.periods(), period);
            if (h == null || b == null || s == null || h.cagr() == null || b.cagr() == null || s.cagr() == null) {
                headlinePasses = false;
                findings.add(label + ": not enough prices to compare.");
                continue;
            }
            boolean beatsBoth = h.cagr() - b.cagr() > TOLERANCE && h.cagr() - s.cagr() > TOLERANCE;
            headlinePasses &= beatsBoth;
            findings.add(String.format(Locale.ROOT,
                    "%s, %s: %s a year (max drawdown %s) vs buy-and-hold %s (%s) and SMA 200 %s (%s): %s.",
                    label, headline.name(), pct(h.cagr()), pct(h.maxDd()), pct(b.cagr()), pct(b.maxDd()),
                    pct(s.cagr()), pct(s.maxDd()), beatsBoth ? "beats both" : "does not beat both"));
        }
        Boolean robust = null;
        if (r.robustness() != null) {
            robust = true;
            for (String period : List.of("WHOLE", "EX_LAST_YEAR")) {
                RobustSummary s = r.robustness().summary().stream()
                        .filter(x -> x.scope().equals("primary") && x.period().equals(period)).findFirst()
                        .orElse(null);
                if (s == null) {
                    robust = false;
                    continue;
                }
                robust &= s.beatBoth() != null && s.beatBoth() > 0.5;
                findings.add(String.format(Locale.ROOT,
                        "Robustness, %s: %s of %d variants beat buy-and-hold, %s beat SMA 200, %s beat both; "
                                + "median excess over buy-and-hold %s a year.",
                        label(r.periods(), period), share(s.beatBh()), s.n(), share(s.beatSma()),
                        share(s.beatBoth()), pts(s.medianExcess())));
            }
        }
        String firstMap = headline.map().key();
        for (String period : List.of("WHOLE", "EX_LAST_YEAR")) {
            RegimeReturn buy = r.regimeReturns().stream().filter(x -> x.map().equals(firstMap)
                    && x.period().equals(period) && x.regime().equals("BUY")).findFirst().orElse(null);
            RegimeReturn sell = r.regimeReturns().stream().filter(x -> x.map().equals(firstMap)
                    && x.period().equals(period) && x.regime().equals("SELL")).findFirst().orElse(null);
            if (buy != null && sell != null && buy.annReturn() != null && sell.annReturn() != null) {
                findings.add(String.format(Locale.ROOT,
                        "%s, %s map: the asset returned %s a year on BUY days (%s of days) and %s on SELL days "
                                + "(%s of days)%s.", label(r.periods(), period), firstMap, pct(buy.annReturn()),
                        share(buy.share()), pct(sell.annReturn()), share(sell.share()),
                        sell.tVsRest() == null ? "" : String.format(Locale.ROOT, "; t of SELL vs the rest %.2f",
                                sell.tVsRest())));
            }
        }
        String verdict;
        String level;
        if (headlinePasses && Boolean.TRUE.equals(robust)) {
            level = "PASS";
            verdict = "Beats buy-and-hold and SMA 200 on " + asset.code() + " in both test periods and in most "
                    + "variants. The protocol also asks for IHSG and LQ45 before it may be considered for the app.";
        } else if (headlinePasses && robust == null) {
            level = "UNTESTED";
            verdict = "The headline rule beats both benchmarks on " + asset.code() + ", but robustness was not run: "
                    + "one rule is not evidence. Run it with the robustness grid.";
        } else if (headlinePasses) {
            level = "FAIL";
            verdict = "No robust edge on " + asset.code() + ": the headline rule beats both benchmarks, but most "
                    + "variants do not.";
        } else {
            level = "FAIL";
            verdict = "No edge on " + asset.code() + ": the headline rule does not beat both buy-and-hold and "
                    + "SMA 200 in both test periods.";
        }
        List<String> caveats = new ArrayList<>(List.of(
                "Research signal only: no vote in any score, in Screening or in Portfolio > Analysis.",
                "Climate data is stored as its latest revised version, not as first published (RONI's history was "
                        + "revised in September 2026), so the backtest is slightly optimistic.",
                "Cash earns 0% (about 4 - 5% a year was available); 0.25% cost per unit of exposure traded.",
                "Few climate episodes (3 - 4 El Nino events since 2016) and few trades: results are fragile.",
                "Multiple testing: about 48 rules and 2,180 variants were tried in the research before this page."));
        if ("INDEX".equals(asset.kind())) {
            caveats.add("A price index: no dividends (about 2 - 3% a year).");
        } else {
            caveats.add("The stock was chosen today (survivorship): price_daily holds today's listings only. "
                    + ("TOTAL_RETURN".equals(asset.basis()) ? "Total return (dividends reinvested)."
                    : "Price only, without dividends."));
        }
        if ("REJECTED".equals(model.status())) {
            caveats.add("This map was chosen after seeing the original map's results: not a hypothesis fixed in "
                    + "advance.");
        }
        return new HmmResult.Summary(verdict, level, findings, caveats, model.researchVerdict(), headline.key());
    }

    private static StrategyStats find(List<StrategyStats> rows, String strategy, String period) {
        return rows.stream().filter(x -> x.strategy().equals(strategy) && x.period().equals(period)).findFirst()
                .orElse(null);
    }

    private static String label(List<Period> periods, String key) {
        return periods.stream().filter(p -> p.key().equals(key)).map(Period::label).findFirst().orElse(key);
    }

    private static String pct(Double v) {
        return v == null ? "n/a" : String.format(Locale.ROOT, "%+.1f%%", v * 100);
    }

    private static String pts(Double v) {
        return v == null ? "n/a" : String.format(Locale.ROOT, "%+.1f points", v * 100);
    }

    private static String share(Double v) {
        return v == null ? "n/a" : String.format(Locale.ROOT, "%.0f%%", v * 100);
    }
}
