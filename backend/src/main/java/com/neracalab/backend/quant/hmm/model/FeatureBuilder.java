package com.neracalab.backend.quant.hmm.model;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.NavigableMap;

import com.neracalab.backend.quant.hmm.engine.FeatureMonth;

/**
 * Builds the monthly feature vectors of a feature set from the stored observations, as the notebooks do: every month
 * from the first to the last stored month of the series read, a month kept only when every feature exists, and known
 * on the latest release date of its features.
 */
public final class FeatureBuilder {

    /** One stored observation: the month's value and the day it was published. */
    public record Obs(double value, LocalDate released) {
    }

    private FeatureBuilder() {
    }

    /**
     * @param features the features in model order
     * @param series   observations by series code, keyed by month (first release of each month)
     */
    public static List<FeatureMonth> months(List<FeatureDef> features, Map<String, NavigableMap<YearMonth, Obs>> series) {
        YearMonth first = null;
        YearMonth last = null;
        for (FeatureDef f : features) {
            for (String code : f.codes()) {
                NavigableMap<YearMonth, Obs> s = series.get(code);
                if (s == null || s.isEmpty()) {
                    throw new IllegalStateException("no stored values of " + code + " (" + f.label() + ")");
                }
                first = first == null || s.firstKey().isBefore(first) ? s.firstKey() : first;
                last = last == null || s.lastKey().isAfter(last) ? s.lastKey() : last;
            }
        }
        List<FeatureMonth> out = new ArrayList<>();
        for (YearMonth m = first; !m.isAfter(last); m = m.plusMonths(1)) {
            double[] x = new double[features.size()];
            LocalDate known = null;
            boolean complete = true;
            for (int i = 0; i < features.size() && complete; i++) {
                FeatureDef f = features.get(i);
                Value v = value(f, series, m);
                if (v == null) {
                    complete = false;
                } else {
                    x[i] = v.value();
                    known = known == null || v.released().isAfter(known) ? v.released() : known;
                }
            }
            if (complete) {
                out.add(new FeatureMonth(m.atEndOfMonth(), known, x));
            }
        }
        return out;
    }

    private record Value(double value, LocalDate released) {
    }

    private static Value value(FeatureDef f, Map<String, NavigableMap<YearMonth, Obs>> series, YearMonth m) {
        switch (f.kind()) {
            case SERIES -> {
                Obs o = series.get(f.codes().get(0)).get(m);
                return o == null ? null : new Value(o.value(), o.released());
            }
            case CHANGE -> {
                NavigableMap<YearMonth, Obs> s = series.get(f.codes().get(0));
                Obs now = s.get(m);
                Obs before = s.get(m.minusMonths(f.lag()));
                return now == null || before == null ? null : new Value(now.value() - before.value(), now.released());
            }
            case MEAN -> {
                double sum = 0;
                LocalDate released = null;
                for (String code : f.codes()) {
                    Obs o = series.get(code).get(m);
                    if (o == null) {
                        return null;
                    }
                    sum += o.value();
                    released = released == null || o.released().isAfter(released) ? o.released() : released;
                }
                return new Value(sum / f.codes().size(), released);
            }
            default -> throw new IllegalStateException(f.kind().name());
        }
    }
}
