package com.neracalab.backend.quant.hmm;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.NavigableMap;
import java.util.TreeMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import com.neracalab.backend.quant.hmm.engine.HmmTrainerTestAccess;
import com.neracalab.backend.quant.hmm.engine.PriceSeries;
import com.neracalab.backend.quant.hmm.engine.RegimeMap;
import com.neracalab.backend.quant.hmm.model.FeatureBuilder.Obs;
import com.neracalab.backend.quant.hmm.model.HmmModelDef;
import com.neracalab.backend.quant.hmm.model.HmmModels;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * The whole run - {@link HmmAnalysis} from the stored observations to the result - against notebook 9's IHSG
 * outputs: the results table, the return by regime, the distribution and tail-risk figures; and the result is valid
 * JSON (no NaN). The observations are rebuilt from the notebook's own feature months (RONI and DMI with the month's
 * release date), so the headline model (RONI + IOD) and the RONI-only variant can run; the grid is cut to those.
 */
class HmmAnalysisTest {

    private static ExecutorService pool;
    private static HmmResult result;

    @BeforeAll
    static void run() throws Exception {
        Map<String, NavigableMap<YearMonth, Obs>> series = new HashMap<>();
        NavigableMap<YearMonth, Obs> roni = new TreeMap<>();
        NavigableMap<YearMonth, Obs> dmi = new TreeMap<>();
        for (String[] r : HmmTrainerTestAccess.csv("hmm_months.csv")) {
            YearMonth m = YearMonth.from(LocalDate.parse(r[0]));
            LocalDate known = LocalDate.parse(r[1]);
            double v = Double.parseDouble(r[2]);
            roni.put(m, new Obs(v, known));
            dmi.put(m, new Obs(Double.parseDouble(r[4]), known));
            // the three months before the first one, from the 3-month change
            roni.putIfAbsent(m.minusMonths(3), new Obs(v - Double.parseDouble(r[3]), known));
        }
        series.put("GL_ENSO_RONI", roni);
        series.put("GL_IOD_DMI", dmi);

        List<LocalDate> days = new ArrayList<>();
        List<Double> close = new ArrayList<>();
        for (String[] r : HmmTrainerTestAccess.csvWithHeader("ihsg_close.csv")) {
            days.add(LocalDate.parse(r[0]));
            close.add(Double.parseDouble(r[1]));
        }
        PriceSeries px = new PriceSeries(days, close.stream().mapToDouble(Double::doubleValue).toArray());

        HmmModelDef e = HmmModels.ENSO;
        LinkedHashMap<String, List<String>> sets = new LinkedHashMap<>();
        sets.put("RONI", e.featureSets().get("RONI"));
        sets.put("RONI+IOD", e.featureSets().get("RONI+IOD"));
        HmmModelDef model = new HmmModelDef(e.code(), e.name(), e.summary(), e.description(), e.source(), e.status(),
                e.researchVerdict(), e.features().subList(0, 3), sets, e.headlineFeatureSet(), e.k(), e.prior(),
                e.seeds(), e.orderFeature(), e.stateNames(), e.strategies(), List.of(3), List.of(30.0),
                e.gridMaps(), e.comparisonMaps(), e.gridRules());
        pool = Executors.newFixedThreadPool(2);
        result = new HmmAnalysis(model, new HmmAnalysis.AssetData("INDEX", "IHSG", "IDX Composite", "PRICE",
                "Price index", px), series, FitStore.NONE, pool, null).run(true);
    }

    @AfterAll
    static void stop() {
        pool.shutdownNow();
    }

    private static final Map<String, String> PERIOD = Map.of("2016-2026", "WHOLE", "2016-2020", "FIRST_HALF",
            "2021-2026", "SECOND_HALF", "2016-2025", "EX_LAST_YEAR");

    private static String key(String notebookName) {
        return result.strategies().stream()
                .filter(s -> s.name().replace("El Nino", "El Niño").equals(notebookName)).findFirst().orElseThrow()
                .key();
    }

    @Test
    void periodsAreTheNotebooks() {
        assertThat(result.periods()).extracting(HmmResult.Period::label)
                .containsExactly("2016-2026", "2016-2020", "2021-2026", "2016-2025");
        assertThat(result.settings().refits()).isEqualTo(44);
    }

    @Test
    void resultsTableIsTheNotebooks() throws Exception {
        int n = 0;
        for (String[] r : HmmTrainerTestAccess.csvWithHeader("9_results.csv")) {
            if (!r[0].equals("IHSG")) {
                continue;
            }
            String strategy = key(r[1]);
            HmmResult.StrategyStats s = result.results().stream()
                    .filter(x -> x.strategy().equals(strategy) && x.period().equals(PERIOD.get(r[2]))).findFirst()
                    .orElseThrow();
            assertThat(s.cagr()).as("%s %s", r[1], r[2]).isCloseTo(Double.parseDouble(r[3]), within(1e-5));
            assertThat(s.vol()).isCloseTo(Double.parseDouble(r[4]), within(1e-5));
            assertThat(s.maxDd()).isCloseTo(Double.parseDouble(r[6]), within(1e-5));
            assertThat(s.trades()).isEqualTo(Integer.parseInt(r[9]));
            assertThat(s.growth()).isCloseTo(Double.parseDouble(r[10]), within(1e-5));
            n++;
        }
        assertThat(n).isEqualTo(24);
    }

    @Test
    void returnByRegimeIsTheNotebooks() throws Exception {
        int n = 0;
        for (String[] r : HmmTrainerTestAccess.csvWithHeader("9_regime_returns.csv")) {
            if (!r[0].equals("IHSG")) {
                continue;
            }
            HmmResult.RegimeReturn x = result.regimeReturns().stream()
                    .filter(y -> y.map().equals(r[1]) && y.period().equals(PERIOD.get(r[2])) && y.regime().equals(r[3]))
                    .findFirst().orElseThrow();
            assertThat(x.days()).as("%s %s %s", r[1], r[2], r[3]).isEqualTo(Integer.parseInt(r[4]));
            assertThat(x.share()).isCloseTo(Double.parseDouble(r[5]), within(1e-5));
            if (!r[6].isEmpty()) {
                assertThat(x.annReturn()).isCloseTo(Double.parseDouble(r[6]), within(1e-5));
            }
            if (!r[7].isEmpty()) {
                assertThat(x.annVol()).isCloseTo(Double.parseDouble(r[7]), within(1e-5));
            }
            if (r[8].isEmpty()) {
                assertThat(x.tVsRest()).isNull();
            } else {
                assertThat(x.tVsRest()).isCloseTo(Double.parseDouble(r[8]), within(1e-5));
            }
            n++;
        }
        assertThat(n).isEqualTo(12);
    }

    @Test
    void distributionAndTailRiskAreTheNotebooks() throws Exception {
        int n = 0;
        for (String[] r : HmmTrainerTestAccess.csvWithHeader("9_distribution.csv")) {
            if (!r[0].equals("IHSG")) {
                continue;
            }
            String strategy = key(r[1]);
            HmmResult.StrategyDistribution d = result.distribution().strategies().stream()
                    .filter(x -> x.strategy().equals(strategy)).findFirst().orElseThrow();
            String as = r[1];
            assertThat(d.months()).as(as).isEqualTo(Integer.parseInt(r[2]));
            assertThat(d.cashMonths()).as(as).isCloseTo(Double.parseDouble(r[3]), within(1e-5));
            assertThat(d.monthlyMean()).as(as).isCloseTo(Double.parseDouble(r[4]), within(1e-5));
            assertThat(d.monthlySd()).as(as).isCloseTo(Double.parseDouble(r[5]), within(1e-5));
            assertThat(d.monthlySkew()).as(as).isCloseTo(Double.parseDouble(r[6]), within(1e-5));
            assertThat(d.monthlyExcessKurtosis()).as(as).isCloseTo(Double.parseDouble(r[7]), within(1e-5));
            assertThat(d.monthlyJbP()).as(as).isCloseTo(Double.parseDouble(r[8]), within(1e-5));
            assertThat(d.var5Normal()).as(as).isCloseTo(Double.parseDouble(r[9]), within(1e-5));
            assertThat(d.var5Historical()).as(as).isCloseTo(Double.parseDouble(r[10]), within(1e-5));
            assertThat(d.es5Normal()).as(as).isCloseTo(Double.parseDouble(r[11]), within(1e-5));
            assertThat(d.es5Historical()).as(as).isCloseTo(Double.parseDouble(r[12]), within(1e-5));
            assertThat(d.worstMonth()).as(as).isCloseTo(Double.parseDouble(r[13]), within(1e-5));
            assertThat(d.worstMonthDate()).as(as).isEqualTo(r[14]);
            assertThat(d.bestMonth()).as(as).isCloseTo(Double.parseDouble(r[15]), within(1e-5));
            assertThat(d.monthsLeMinus10()).as(as).isEqualTo(Integer.parseInt(r[16]));
            assertThat(d.normalExpectsLeMinus10()).as(as).isCloseTo(Double.parseDouble(r[17]), within(1e-5));
            assertThat(d.investedDays()).as(as).isEqualTo(Integer.parseInt(r[18]));
            assertThat(d.dailySkew()).as(as).isCloseTo(Double.parseDouble(r[19]), within(1e-5));
            assertThat(d.dailyExcessKurtosis()).as(as).isCloseTo(Double.parseDouble(r[20]), within(1e-5));
            assertThat(d.worstDay()).as(as).isCloseTo(Double.parseDouble(r[22]), within(1e-5));
            n++;
        }
        assertThat(n).isEqualTo(6);
    }

    @Test
    void robustnessTodayAndSummaryAreFilled() {
        HmmResult.Robustness rob = result.robustness();
        // 2 feature sets x 1 K x 1 prior x 2 maps (fixed, learned) x 3 rules = 12 variants per period
        assertThat(rob.configurations()).isEqualTo(2);
        assertThat(rob.variants()).isEqualTo(12);
        assertThat(rob.rows()).hasSize(12 * 4);
        assertThat(rob.summary()).anySatisfy(s -> {
            assertThat(s.scope()).isEqualTo("primary");
            assertThat(s.n()).isEqualTo(12);
        });
        assertThat(result.today().lastSignal()).containsKeys(RegimeMap.ORIGINAL.key(), RegimeMap.LEARNED.key());
        // 2026-11-23 in the notebook: strong El Nino, the fixed map says SELL with probability 1.00
        HmmResult.MonthSignal fixed = result.today().lastSignal().get("fixed");
        assertThat(fixed.regime()).isEqualTo("SELL");
        assertThat(fixed.stateName()).isEqualTo("El Nino-like");
        assertThat(fixed.pState()).isGreaterThan(0.99);
        assertThat(result.summary().verdictLevel()).isIn("PASS", "FAIL", "UNTESTED");
        assertThat(result.summary().findings()).isNotEmpty();
        assertThat(result.daily().dates()).hasSize(result.daily().close().length);
        assertThat(result.months()).isNotEmpty();
    }

    @Test
    void theResultIsValidJson() {
        JsonMapper json = JsonMapper.builder().build();
        String text = json.writeValueAsString(result);
        JsonNode back = json.readTree(text);
        assertThat(back.get("version").asInt()).isEqualTo(HmmResult.VERSION);
        assertThat(text).doesNotContain("NaN").doesNotContain("Infinity");
    }
}
