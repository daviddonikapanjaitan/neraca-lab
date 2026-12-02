package com.neracalab.backend.quant.hmm.engine;

import java.time.LocalDate;
import java.util.List;

/**
 * Daily closes of the asset a strategy trades, oldest first: an index, or a stock on a price-only or total-return
 * basis. The dates are its trading calendar.
 */
public record PriceSeries(List<LocalDate> dates, double[] close) {

    public PriceSeries {
        if (dates.size() != close.length) {
            throw new IllegalArgumentException(dates.size() + " dates for " + close.length + " closes");
        }
        for (int i = 0; i < close.length; i++) {
            if (!(close[i] > 0)) {
                throw new IllegalArgumentException("non-positive close on " + dates.get(i));
            }
            if (i > 0 && !dates.get(i).isAfter(dates.get(i - 1))) {
                throw new IllegalArgumentException("dates not ascending at " + dates.get(i));
            }
        }
    }

    public int size() {
        return close.length;
    }

    public LocalDate last() {
        return dates.get(dates.size() - 1);
    }

    /** Index of the first day on or after {@code from} ({@link #size()} if none). */
    public int firstOnOrAfter(LocalDate from) {
        int lo = 0;
        int hi = close.length;
        while (lo < hi) {
            int mid = (lo + hi) >>> 1;
            if (dates.get(mid).isBefore(from)) {
                lo = mid + 1;
            } else {
                hi = mid;
            }
        }
        return lo;
    }
}
