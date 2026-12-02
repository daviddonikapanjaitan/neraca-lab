package com.neracalab.backend.quant.hmm.engine;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * From the walk-forward's filtered probabilities to BUY / HOLD / SELL: monthly ({@code monthly_regimes} of notebook
 * 9) and in force on each trading day ({@code daily_regime}).
 */
public final class Regimes {

    /** Below this filtered probability a month is HOLD (fixed in the notebooks). */
    public static final double P_MIN = 0.5;

    /**
     * The decision of one month.
     *
     * @param effective the first trading day after {@code known}; the signal is set at that day's close and held from
     *                  the next trading day; null when there is no such day (before the asset's history, or not yet)
     * @param labels    the regime of each state under this fit's map
     */
    public record MonthlySignal(LocalDate periodEnd, LocalDate known, LocalDate effective, LocalDate refit, int state,
                                double pState, double[] probs, Regime regime, Regime[] labels) {
    }

    private Regimes() {
    }

    /**
     * The monthly signals of one map.
     *
     * @param steps  the walk-forward
     * @param prices the asset (its trading calendar and, for the learned map, its returns)
     */
    public static List<MonthlySignal> monthly(List<WalkForward.Step> steps, PriceSeries prices, RegimeMap map,
                                              double pMin) {
        List<MonthlySignal> out = new ArrayList<>();
        for (WalkForward.Step step : steps) {
            List<WalkForward.FilteredMonth> fm = step.months();
            int k = step.fit().model().states();
            LocalDate q0 = step.fit().refit();
            LocalDate[] eff = new LocalDate[fm.size()];
            for (int t = 0; t < fm.size(); t++) {
                eff[t] = effectiveDate(fm.get(t).month().known(), prices.dates());
            }
            Regime[] labels = map == RegimeMap.LEARNED ? learnedLabels(fm, eff, prices, q0, k) : map.fixedLabels(k);
            for (int t = 0; t < fm.size(); t++) {
                WalkForward.FilteredMonth m = fm.get(t);
                if (!m.decides()) {
                    continue;
                }
                int s = RegimeMap.mostLikely(m.probs());
                double p = m.probs()[s];
                out.add(new MonthlySignal(m.month().periodEnd(), m.month().known(), eff[t], q0, s, p, m.probs(),
                        p >= pMin ? labels[s] : Regime.HOLD, labels));
            }
        }
        return out;
    }

    /**
     * The learned map of one fit: each state's probability-weighted next-month log return of the asset over the
     * training months whose next month took effect before the refit; best = BUY, worst = SELL, the rest HOLD. A state
     * with no weight gets the median of the others.
     */
    static Regime[] learnedLabels(List<WalkForward.FilteredMonth> fm, LocalDate[] eff, PriceSeries prices,
                                  LocalDate refit, int k) {
        Map<LocalDate, Double> logp = new HashMap<>();
        for (int d = 0; d < prices.size(); d++) {
            logp.put(prices.dates().get(d), Math.log(prices.close()[d]));
        }
        double[] num = new double[k];
        double[] wsum = new double[k];
        for (int t = 0; t < fm.size(); t++) {
            LocalDate next = t + 1 < fm.size() ? eff[t + 1] : null;
            if (!fm.get(t).train() || eff[t] == null || next == null || !next.isBefore(refit)) {
                continue;
            }
            double fwd = logp.get(next) - logp.get(eff[t]);
            for (int s = 0; s < k; s++) {
                double w = fm.get(t).probs()[s];
                num[s] += w * fwd;
                wsum[s] += w;
            }
        }
        double[] r = new double[k];
        for (int s = 0; s < k; s++) {
            r[s] = wsum[s] > 1e-6 ? num[s] / Math.max(wsum[s], 1e-12) : Double.NaN;
        }
        double med = Num.nanMedian(r);
        for (int s = 0; s < k; s++) {
            if (Double.isNaN(r[s])) {
                r[s] = med;
            }
        }
        Regime[] lab = new Regime[k];
        Arrays.fill(lab, Regime.HOLD);
        if (Double.isNaN(med)) {
            // no training month with a known forward return (an asset listed after the refit): no learned view yet
            return lab;
        }
        Integer[] idx = new Integer[k];
        for (int i = 0; i < k; i++) {
            idx[i] = i;
        }
        Arrays.sort(idx, (a, b) -> Double.compare(r[a], r[b]));
        lab[idx[0]] = Regime.SELL;
        lab[idx[k - 1]] = Regime.BUY;
        return lab;
    }

    /** The first trading day strictly after {@code known}; null before the calendar starts or after it ends. */
    public static LocalDate effectiveDate(LocalDate known, List<LocalDate> days) {
        if (days.isEmpty() || known.isBefore(days.get(0))) {
            return null;
        }
        int lo = 0;
        int hi = days.size();
        while (lo < hi) {
            int mid = (lo + hi) >>> 1;
            if (days.get(mid).isAfter(known)) {
                hi = mid;
            } else {
                lo = mid + 1;
            }
        }
        return lo < days.size() ? days.get(lo) : null;
    }

    /**
     * The regime in force on each trading day: a month's regime from its effective day on, until the next one (null
     * before the first). Two months with the same effective day: the later one in the list wins.
     */
    public static Regime[] daily(List<MonthlySignal> signals, List<LocalDate> days) {
        Map<LocalDate, Regime> byDay = new HashMap<>();
        for (MonthlySignal s : signals) {
            if (s.effective() != null) {
                byDay.put(s.effective(), s.regime());
            }
        }
        Regime[] out = new Regime[days.size()];
        Regime current = null;
        for (int d = 0; d < out.length; d++) {
            Regime r = byDay.get(days.get(d));
            if (r != null) {
                current = r;
            }
            out[d] = current;
        }
        return out;
    }
}
