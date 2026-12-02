package com.neracalab.backend.quant.hmm;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import com.neracalab.backend.quant.hmm.engine.Backtest;
import com.neracalab.backend.quant.hmm.engine.FeatureMonth;
import com.neracalab.backend.quant.hmm.engine.HmmTrainer;
import com.neracalab.backend.quant.hmm.engine.PriceSeries;
import com.neracalab.backend.quant.hmm.engine.Regime;
import com.neracalab.backend.quant.hmm.engine.RegimeMap;
import com.neracalab.backend.quant.hmm.engine.Regimes;
import com.neracalab.backend.quant.hmm.engine.WalkForward;
import com.neracalab.backend.quant.hmm.model.HmmModelDef;
import com.neracalab.backend.quant.hmm.model.HmmModels;
import com.neracalab.backend.quant.hmm.model.StrategyDef;

/**
 * The Java training reproduces research notebooks 9 and 10 (quant_idx, run on 2026-11-23) on their own exported
 * inputs ({@code src/test/resources/quant/enso}: the climate months the notebooks used, the IHSG closes, and the
 * notebooks' CSV outputs). The HMMs are trained here in Java - not read from the Python export - so this proves the
 * whole chain: EM training, ordering, filtering, the fixed / learned / inverted maps, the position rules, the
 * returns and the statistics.
 */
class EnsoNotebookParityTest {

    private static final String DIR = "/quant/enso/";

    private static List<FeatureMonth> months;
    private static PriceSeries ihsg;
    private static List<WalkForward.Step> steps;

    @BeforeAll
    static void train() throws IOException {
        months = new ArrayList<>();
        for (String[] r : csv("hmm_months.csv")) {
            months.add(new FeatureMonth(LocalDate.parse(r[0]), LocalDate.parse(r[1]),
                    new double[] {Double.parseDouble(r[2]), Double.parseDouble(r[3]), Double.parseDouble(r[4])}));
        }
        List<LocalDate> days = new ArrayList<>();
        List<Double> close = new ArrayList<>();
        for (String[] r : csv("ihsg_close.csv")) {
            days.add(LocalDate.parse(r[0]));
            close.add(Double.parseDouble(r[1]));
        }
        ihsg = new PriceSeries(days, close.stream().mapToDouble(Double::doubleValue).toArray());
        List<LocalDate> refits = WalkForward.refitDates(HmmAnalysis.TEST_START, ihsg.last());
        HmmModelDef m = HmmModels.ENSO;
        steps = WalkForward.run(months, refits, ihsg.last(), 0,
                (refit, z) -> HmmTrainer.fit(z, m.k(), m.prior(), m.seeds()));
    }

    @Test
    void theJavaFitsLandOnTheNotebooksOptimum() throws IOException {
        Map<String, Map<String, Double>> params = new HashMap<>();   // refit -> "kind:i:j" -> value
        for (String[] r : csv("hmm_params.csv")) {
            params.computeIfAbsent(r[0], x -> new HashMap<>()).put(r[1] + ":" + r[2] + ":" + r[3],
                    Double.parseDouble(r[4]));
        }
        assertThat(steps).hasSize(params.size());
        double maxMean = 0;
        double maxTrans = 0;
        for (WalkForward.Step s : steps) {
            Map<String, Double> p = params.get(s.fit().refit().toString());
            for (int f = 0; f < 3; f++) {
                assertThat(s.fit().mu()[f]).isCloseTo(p.get("mu:" + f + ":0"), within(1e-12));
                assertThat(s.fit().sd()[f]).isCloseTo(p.get("sd:" + f + ":0"), within(1e-12));
                assertThat(s.fit().clipLo()[f]).isCloseTo(p.get("clip_lo:" + f + ":0"), within(1e-12));
                assertThat(s.fit().clipHi()[f]).isCloseTo(p.get("clip_hi:" + f + ":0"), within(1e-12));
            }
            for (int i = 0; i < 3; i++) {
                for (int f = 0; f < 3; f++) {
                    maxMean = Math.max(maxMean, Math.abs(s.fit().model().means()[i][f] - p.get("mean:" + i + ":" + f)));
                }
                for (int j = 0; j < 3; j++) {
                    maxTrans = Math.max(maxTrans, Math.abs(s.fit().model().trans()[i][j] - p.get("trans:" + i + ":" + j)));
                }
            }
        }
        System.out.printf("max |mean diff| %.2e, max |trans diff| %.2e over %d fits%n", maxMean, maxTrans, steps.size());
        assertThat(maxMean).isLessThan(0.01);
        assertThat(maxTrans).isLessThan(0.01);
    }

    @Test
    void notebook9RegimesExposuresAndResults() throws IOException {
        checkModel(HmmModels.ENSO, "9", Map.of("fixed", RegimeMap.ORIGINAL, "learned", RegimeMap.LEARNED));
    }

    @Test
    void notebook10RegimesExposuresAndResults() throws IOException {
        checkModel(HmmModels.ENSO_INVERTED, "10", Map.of("inverted", RegimeMap.INVERTED, "original", RegimeMap.ORIGINAL));
    }

    private void checkModel(HmmModelDef model, String nb, Map<String, RegimeMap> maps) throws IOException {
        // monthly regimes
        Map<RegimeMap, List<Regimes.MonthlySignal>> monthly = new LinkedHashMap<>();
        for (RegimeMap map : maps.values()) {
            monthly.put(map, Regimes.monthly(steps, ihsg, map, Regimes.P_MIN));
        }
        int checked = 0;
        for (String[] r : csv(nb + "_regimes.csv")) {
            if (!r[1].equals("IHSG")) {
                continue;
            }
            RegimeMap map = maps.get(r[2]);
            Regimes.MonthlySignal s = monthly.get(map).stream()
                    .filter(x -> x.periodEnd().toString().equals(r[0])).findFirst().orElseThrow();
            assertThat(s.known().toString()).isEqualTo(r[3]);
            assertThat(s.effective() == null ? "" : s.effective().toString()).isEqualTo(r[4]);
            assertThat(s.refit().toString()).isEqualTo(r[8]);
            assertThat(s.regime().name()).as("%s %s %s", nb, r[2], r[0]).isEqualTo(r[7]);
            assertThat(s.state()).as("state %s %s", r[2], r[0]).isEqualTo(Integer.parseInt(r[5]));
            assertThat(s.pState()).as("p %s %s", r[2], r[0]).isCloseTo(Double.parseDouble(r[6]), within(0.002));
            String labels = String.join("/", java.util.Arrays.stream(s.labels()).map(Enum::name).toList());
            assertThat(labels).as("labels %s %s", r[2], r[0]).isEqualTo(r[9]);
            checked++;
        }
        assertThat(checked).isEqualTo(monthly.values().iterator().next().size() * maps.size());

        // daily exposures and the results table
        Map<RegimeMap, Regime[]> daily = new LinkedHashMap<>();
        monthly.forEach((map, m) -> daily.put(map, Regimes.daily(m, ihsg.dates())));
        boolean[] above = Backtest.aboveSma(ihsg.close(), Backtest.SMA_DAYS);
        List<String[]> expo = csv(nb + "_exposure.csv");
        Map<String, String[]> resultRows = new HashMap<>();
        for (String[] r : csv(nb + "_results.csv")) {
            if (r[0].equals("IHSG")) {
                resultRows.put(r[1] + "|" + r[2], r);
            }
        }
        int start = ihsg.firstOnOrAfter(HmmAnalysis.TEST_START);
        for (int si = 0; si < model.strategies().size(); si++) {
            StrategyDef s = model.strategies().get(si);
            double[] signal = switch (s.kind()) {
                case BUY_AND_HOLD -> Backtest.ones(ihsg.size());
                case SMA -> Backtest.toDouble(above);
                case HMM -> Backtest.exposure(daily.get(s.map()), s.rule(), above);
            };
            for (int d = 0; d < expo.size(); d++) {
                assertThat(signal[start + d]).as("%s %s %s", nb, s.name(), expo.get(d)[0])
                        .isCloseTo(Double.parseDouble(expo.get(d)[1 + si]), within(0.0006));
            }
            Backtest.Returns ret = Backtest.netReturns(ihsg, signal, HmmAnalysis.TEST_START);
            Map<String, LocalDate[]> periods = Map.of("2016-2026", new LocalDate[] {LocalDate.of(2016, 1, 1), null},
                    "2016-2020", new LocalDate[] {LocalDate.of(2016, 1, 1), LocalDate.of(2020, 12, 31)},
                    "2021-2026", new LocalDate[] {LocalDate.of(2021, 1, 1), null},
                    "2016-2025", new LocalDate[] {LocalDate.of(2016, 1, 1), LocalDate.of(2025, 12, 31)});
            for (Map.Entry<String, LocalDate[]> p : periods.entrySet()) {
                String[] row = resultRows.get(notebookName(s.name()) + "|" + p.getKey());
                assertThat(row).as("results row %s %s", s.name(), p.getKey()).isNotNull();
                Backtest.Stats st = Backtest.stats(ret.slice(p.getValue()[0], p.getValue()[1]));
                assertThat(st.cagr()).as("CAGR %s %s", s.name(), p.getKey())
                        .isCloseTo(Double.parseDouble(row[3]), within(1e-5));
                assertThat(st.maxDd()).as("max DD %s %s", s.name(), p.getKey())
                        .isCloseTo(Double.parseDouble(row[6]), within(1e-5));
                assertThat(st.sharpe()).isCloseTo(Double.parseDouble(row[5]), within(1e-5));
                assertThat(st.exposure()).isCloseTo(Double.parseDouble(row[8]), within(1e-5));
                assertThat(st.trades()).isEqualTo(Integer.parseInt(row[9]));
            }
        }
    }

    /** The notebooks write the accented name. */
    private static String notebookName(String name) {
        return name.replace("El Nino", "El Niño").replace("La Nina", "La Niña");
    }

    private static org.assertj.core.data.Offset<Double> within(double d) {
        return org.assertj.core.data.Offset.offset(d);
    }

    private static List<String[]> csv(String name) throws IOException {
        List<String[]> rows = new ArrayList<>();
        try (InputStream in = EnsoNotebookParityTest.class.getResourceAsStream(DIR + name);
             BufferedReader r = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
            r.readLine();
            String line;
            while ((line = r.readLine()) != null) {
                if (!line.isBlank()) {
                    rows.add(line.split(",", -1));
                }
            }
        }
        return rows;
    }
}
