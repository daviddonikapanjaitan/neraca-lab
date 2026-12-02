package com.neracalab.backend.quant.hmm;

import java.time.Duration;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ExecutorService;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import com.neracalab.backend.auth.AuthenticatedUser;
import com.neracalab.backend.company.Exchange;
import com.neracalab.backend.quant.hmm.QuantHmmRepository.RunRow;
import com.neracalab.backend.quant.hmm.QuantHmmViews.AssetOption;
import com.neracalab.backend.quant.hmm.QuantHmmViews.ModelView;
import com.neracalab.backend.quant.hmm.QuantHmmViews.RunDetail;
import com.neracalab.backend.quant.hmm.QuantHmmViews.RunList;
import com.neracalab.backend.quant.hmm.QuantHmmViews.RunView;
import com.neracalab.backend.quant.hmm.QuantHmmViews.TrainRequest;
import com.neracalab.backend.quant.hmm.engine.PriceSeries;
import com.neracalab.backend.quant.hmm.engine.RegimeMap;
import com.neracalab.backend.quant.hmm.model.FeatureDef;
import com.neracalab.backend.quant.hmm.model.HmmModelDef;
import com.neracalab.backend.quant.hmm.model.HmmModels;
import com.neracalab.backend.quant.hmm.model.StrategyDef;
import com.neracalab.backend.technical.TechnicalRepository;
import com.neracalab.backend.technical.engine.Candle;
import com.neracalab.backend.web.ApiException;

/**
 * Quant &gt; HMM: the model list, the assets that can be traded, training runs (queued, processed one at a time by
 * {@link QuantHmmQueue}) and their results. Research only: nothing here feeds a score, Screening or Portfolio &gt;
 * Analysis.
 */
@Service
public class QuantHmmService {

    private static final Logger log = LoggerFactory.getLogger(QuantHmmService.class);

    /** The indexes of {@code index_daily}. */
    public static final Map<String, String> INDEXES = Map.of(
            "IHSG", "IDX Composite (IHSG)",
            "LQ45", "LQ45 index");
    /** a stock needs at least this many trading days from the test start */
    static final int MIN_TEST_DAYS = 250;
    static final int MAX_QUEUED = 20;
    private static final int LIST_LIMIT = 200;

    private final QuantHmmRepository repository;
    private final TechnicalRepository technical;
    private final ExecutorService computePool;

    public QuantHmmService(QuantHmmRepository repository, TechnicalRepository technical, QuantHmmPool pool) {
        this.repository = repository;
        this.technical = technical;
        this.computePool = pool.executor();
    }

    // ------------------------------------------------------------------ models and assets

    public List<ModelView> models() {
        Map<String, Object[]> counts = repository.runCounts();
        List<ModelView> out = new ArrayList<>();
        for (HmmModelDef m : HmmModels.ALL) {
            List<FeatureDef> head = m.headlineFeatures().stream().map(m::feature).toList();
            Object[] c = counts.get(m.code());
            out.add(new ModelView(m.code(), m.name(), m.summary(), m.description(), m.source(), m.status(),
                    m.researchVerdict(), m.headlineFeatureSet(), m.headlineFeatures(),
                    head.stream().map(FeatureDef::label).toList(),
                    head.stream().flatMap(f -> f.codes().stream()).distinct().toList(), m.k(), m.prior(),
                    m.seeds().length, m.allMaps().stream().map(RegimeMap::label).toList(),
                    m.strategies().stream().map(StrategyDef::name).toList(), List.copyOf(m.featureSets().keySet()),
                    m.gridKs(), m.gridPriors(), m.gridRules().stream().map(r -> r.label()).toList(),
                    m.variantsPerAsset(), c == null ? 0 : (Integer) c[0], c == null ? null : (UUID) c[1]));
        }
        return out;
    }

    /** IHSG / LQ45 and the stocks with stored prices whose ticker or name contains {@code query}. */
    public List<AssetOption> assets(String query) {
        String q = query == null ? "" : query.trim().toUpperCase(Locale.ROOT);
        List<AssetOption> out = new ArrayList<>();
        for (String code : List.of("IHSG", "LQ45")) {
            if (q.isEmpty() || code.contains(q) || INDEXES.get(code).toUpperCase(Locale.ROOT).contains(q)) {
                TechnicalRepository.IndexStats s = technical.indexStats(code);
                out.add(new AssetOption("INDEX", code, INDEXES.get(code), "Index", s.firstDate(), s.lastDate(),
                        s.rows()));
            }
        }
        for (TechnicalRepository.Listing l : technical.search(Exchange.IDX, q, 40)) {
            if (l.tradingDays() != null && l.tradingDays() > 0) {
                out.add(new AssetOption("STOCK", l.ticker(), l.companyName(), l.sector(), l.firstDate(), l.lastDate(),
                        l.tradingDays()));
            }
        }
        return out;
    }

    // ------------------------------------------------------------------ runs

    /** Checks a request and records the run (QUEUED); the caller queues it. */
    public RunView create(TrainRequest request, AuthenticatedUser user) {
        HmmModelDef model = HmmModels.byCode(request.model().trim())
                .orElseThrow(() -> ApiException.badRequest("Unknown model " + request.model()));
        String code = request.asset().trim().toUpperCase(Locale.ROOT);
        String kind = request.assetKind() == null || request.assetKind().isBlank()
                ? (INDEXES.containsKey(code) ? "INDEX" : "STOCK") : request.assetKind().trim().toUpperCase(Locale.ROOT);
        String basis;
        if (kind.equals("INDEX")) {
            if (!INDEXES.containsKey(code)) {
                throw ApiException.badRequest("Unknown index " + code + " (IHSG or LQ45)");
            }
            if (request.basis() != null && request.basis().equalsIgnoreCase("TOTAL_RETURN")) {
                throw ApiException.badRequest("An index is a price index: only the PRICE basis exists");
            }
            basis = "PRICE";
        } else if (kind.equals("STOCK")) {
            TechnicalRepository.Listing l = technical.listing(Exchange.IDX, code)
                    .orElseThrow(() -> ApiException.badRequest("Unknown ticker " + code));
            if (l.tradingDays() == null || l.tradingDays() == 0) {
                throw ApiException.badRequest(code + " has no stored prices");
            }
            if (l.lastDate() == null || l.lastDate().isBefore(HmmAnalysis.TEST_START.plusYears(1))) {
                throw ApiException.badRequest(code + " has no prices for a year after " + HmmAnalysis.TEST_START);
            }
            basis = request.basis() == null || request.basis().isBlank() ? "TOTAL_RETURN"
                    : request.basis().trim().toUpperCase(Locale.ROOT);
            if (!basis.equals("PRICE") && !basis.equals("TOTAL_RETURN")) {
                throw ApiException.badRequest("basis must be PRICE or TOTAL_RETURN");
            }
        } else {
            throw ApiException.badRequest("assetKind must be INDEX or STOCK");
        }
        long active = repository.runs(null, LIST_LIMIT).stream()
                .filter(r -> r.status().equals("QUEUED") || r.status().equals("RUNNING")).count();
        if (active >= MAX_QUEUED) {
            throw ApiException.conflict(active + " runs are already waiting; try again when some have finished");
        }
        UUID id = UUID.randomUUID();
        boolean robustness = request.robustness() == null || request.robustness();
        repository.insertRun(id, model.code(), kind, code, basis, robustness, user == null ? null : user.userId(),
                user == null ? null : user.username());
        log.info("quant HMM run {} queued by {}: {} on {} ({}, robustness {})", id,
                user == null ? "-" : user.username(), model.code(), code, basis, robustness);
        return view(repository.run(id).orElseThrow());
    }

    public RunList runs(String model) {
        List<RunView> runs = repository.runs(model == null || model.isBlank() ? null : model.trim().toUpperCase(Locale.ROOT),
                LIST_LIMIT).stream().map(this::view).toList();
        int queued = (int) runs.stream().filter(r -> r.status().equals("QUEUED")).count();
        Map<String, Object> limits = new LinkedHashMap<>();
        limits.put("maxQueued", MAX_QUEUED);
        limits.put("listLimit", LIST_LIMIT);
        limits.put("testStart", HmmAnalysis.TEST_START);
        return new RunList(runs, queued, limits);
    }

    public RunDetail run(UUID id) {
        RunRow row = repository.run(id).orElseThrow(() -> ApiException.notFound("Run not found", "No HMM run " + id));
        return new RunDetail(view(row), row.status().equals("SUCCEEDED") ? repository.result(id).orElse(null) : null);
    }

    public void delete(UUID id) {
        RunRow row = repository.run(id).orElseThrow(() -> ApiException.notFound("Run not found", "No HMM run " + id));
        if (!repository.delete(id)) {
            throw ApiException.conflict("Run " + id + " is " + row.status().toLowerCase(Locale.ROOT)
                    + ": it can be deleted once it has finished");
        }
    }

    private RunView view(RunRow r) {
        String name = HmmModels.byCode(r.modelCode()).map(HmmModelDef::name).orElse(r.modelCode());
        Long seconds = r.startedAt() == null ? null : Duration.between(r.startedAt(),
                r.finishedAt() == null ? java.time.OffsetDateTime.now() : r.finishedAt()).toSeconds();
        return new RunView(r.runId(), r.modelCode(), name, r.assetKind(), r.assetCode(), r.basis(), r.robustness(),
                r.status(), r.stage(), r.error(), r.requestedBy(), r.createdAt(), r.startedAt(), r.finishedAt(),
                r.lastDay(), seconds, r.summary());
    }

    // ------------------------------------------------------------------ processing

    /** Trains one queued run and stores its result (called by the queue's worker). */
    public void process(UUID id) {
        if (!repository.start(id)) {
            return;
        }
        long t0 = System.nanoTime();
        try {
            RunRow row = repository.run(id).orElseThrow();
            HmmModelDef model = HmmModels.byCode(row.modelCode())
                    .orElseThrow(() -> new IllegalStateException("unknown model " + row.modelCode()));
            HmmAnalysis.AssetData asset = asset(row.assetKind(), row.assetCode(), row.basis());
            Set<String> codes = new LinkedHashSet<>();
            model.features().forEach(f -> codes.addAll(f.codes()));
            HmmAnalysis analysis = new HmmAnalysis(model, asset, repository.observations(codes), repository,
                    computePool, stage -> repository.stage(id, stage));
            HmmResult result = analysis.run(row.robustness());
            repository.stage(id, "Saving the result");
            repository.succeed(id, result.asset().lastDate(), summary(result), result);
            log.info("quant HMM run {} ({} on {}) done in {} s", id, model.code(), asset.code(),
                    (System.nanoTime() - t0) / 1_000_000_000);
        } catch (RuntimeException e) {
            log.error("quant HMM run {} failed", id, e);
            repository.fail(id, e.getMessage() != null ? e.getMessage() : e.getClass().getSimpleName());
        }
    }

    /** The asset's closes on the run's basis. */
    HmmAnalysis.AssetData asset(String kind, String code, String basis) {
        List<Candle> bars;
        String name;
        if (kind.equals("INDEX")) {
            bars = technical.indexBars(code);
            name = INDEXES.getOrDefault(code, code);
        } else {
            TechnicalRepository.Listing l = technical.listing(Exchange.IDX, code)
                    .orElseThrow(() -> new IllegalStateException("unknown ticker " + code));
            bars = technical.bars(l.companyId(), Exchange.IDX.currency());
            name = l.companyName();
        }
        if (bars.isEmpty()) {
            throw new IllegalStateException(code + " has no stored prices");
        }
        boolean total = basis.equals("TOTAL_RETURN");
        List<LocalDate> dates = new ArrayList<>(bars.size());
        double[] close = new double[bars.size()];
        for (int i = 0; i < bars.size(); i++) {
            Candle c = bars.get(i);
            dates.add(c.date());
            close[i] = total && c.adjClose() > 0 ? c.adjClose() : c.close();
        }
        PriceSeries px = new PriceSeries(dates, close);
        int testDays = px.size() - px.firstOnOrAfter(HmmAnalysis.TEST_START);
        if (testDays < MIN_TEST_DAYS) {
            throw new IllegalStateException(code + " has only " + testDays + " trading days from "
                    + HmmAnalysis.TEST_START + " (at least " + MIN_TEST_DAYS + " are needed)");
        }
        String label = kind.equals("INDEX") ? "Price index (no dividends)"
                : total ? "Total return (adjusted close: dividends reinvested)" : "Price only (close, no dividends)";
        return new HmmAnalysis.AssetData(kind, code, name, basis, label, px);
    }

    /** The few figures the run list shows. */
    static Map<String, Object> summary(HmmResult r) {
        Map<String, Object> s = new LinkedHashMap<>();
        s.put("verdictLevel", r.summary().verdictLevel());
        s.put("verdict", r.summary().verdict());
        String head = r.summary().headlineStrategy();
        s.put("headlineStrategy", r.strategies().stream().filter(x -> x.key().equals(head)).map(HmmResult.Strategy::name)
                .findFirst().orElse(head));
        for (String period : List.of("WHOLE", "EX_LAST_YEAR")) {
            Map<String, Object> p = new LinkedHashMap<>();
            for (String strategy : List.of(head, "bh", "sma")) {
                r.results().stream().filter(x -> x.strategy().equals(strategy) && x.period().equals(period))
                        .findFirst().ifPresent(x -> p.put(strategy.equals(head) ? "headline" : strategy, x.cagr()));
            }
            r.periods().stream().filter(x -> x.key().equals(period)).findFirst().ifPresent(x -> p.put("label", x.label()));
            if (r.robustness() != null) {
                r.robustness().summary().stream().filter(x -> x.scope().equals("primary") && x.period().equals(period))
                        .findFirst().ifPresent(x -> {
                            p.put("beatBh", x.beatBh());
                            p.put("beatBoth", x.beatBoth());
                            p.put("variants", x.n());
                        });
            }
            s.put(period, p);
        }
        String firstMap = r.strategies().stream().filter(x -> x.key().equals(head)).map(HmmResult.Strategy::map)
                .findFirst().orElse(null);
        HmmResult.MonthSignal now = firstMap == null ? null : r.today().lastSignal().get(firstMap);
        if (now != null) {
            s.put("regime", now.regime());
            s.put("state", now.stateName());
            s.put("probability", now.pState());
            s.put("month", now.periodEnd());
        }
        s.put("exposureNow", r.today().exposureNow().get(head));
        return s;
    }
}
