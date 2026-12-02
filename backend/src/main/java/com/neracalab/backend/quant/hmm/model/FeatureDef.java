package com.neracalab.backend.quant.hmm.model;

import java.util.List;

/**
 * One monthly model feature built from {@code macro_series} (first release of each month, point in time by
 * {@code release_date}).
 *
 * @param key    the feature's name in the model ({@code roni}, {@code droni3} ...)
 * @param label  shown on the page
 * @param unit   of the raw value
 * @param kind   how the value is built from the series
 * @param codes  the {@code macro_series.series_code}s it reads (one, or several for MEAN)
 * @param lag    months of the change (CHANGE only)
 */
public record FeatureDef(String key, String label, String unit, Kind kind, List<String> codes, int lag) {

    public enum Kind {
        /** the series' value of the month; known on its release date */
        SERIES,
        /** the value minus the value {@code lag} calendar months earlier; known when the month itself is released */
        CHANGE,
        /** the plain mean of several series (all must exist); known when the last of them is released */
        MEAN
    }

    public static FeatureDef series(String key, String label, String unit, String code) {
        return new FeatureDef(key, label, unit, Kind.SERIES, List.of(code), 0);
    }

    public static FeatureDef change(String key, String label, String unit, String code, int lag) {
        return new FeatureDef(key, label, unit, Kind.CHANGE, List.of(code), lag);
    }

    public static FeatureDef mean(String key, String label, String unit, List<String> codes) {
        return new FeatureDef(key, label, unit, Kind.MEAN, List.copyOf(codes), 0);
    }
}
