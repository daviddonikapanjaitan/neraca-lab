package com.neracalab.backend.quant.hmm.engine;

import java.time.LocalDate;

/**
 * One month of model features, point in time.
 *
 * @param periodEnd the month the values describe (its last day)
 * @param known     the day the month's last feature was published: the month may be used only after this day
 * @param x         raw feature values, in the model's feature order
 */
public record FeatureMonth(LocalDate periodEnd, LocalDate known, double[] x) {
}
