package com.neracalab.backend.quant.hmm;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/**
 * The stored result of one Quant &gt; HMM run ({@code quant_hmm_run.result}): everything the page shows. Numbers that
 * do not exist (a period without days, a ratio without a denominator) are null. Returns are fractions (0.05 = 5%).
 */
public record HmmResult(
        int version,
        Settings settings,
        Asset asset,
        List<Coverage> data,
        List<Period> periods,
        List<Strategy> strategies,
        List<StrategyStats> results,
        States states,
        List<Fit> fits,
        List<Month> months,
        Daily daily,
        List<RegimeReturn> regimeReturns,
        Robustness robustness,
        Distribution distribution,
        Today today,
        Summary summary) {

    public static final int VERSION = 1;

    /** What was trained. */
    public record Settings(String modelCode, String modelName, String featureSet, List<String> features,
                           List<String> featureLabels, int states, double prior, int seeds, double pMin, double cost,
                           LocalDate testStart, LocalDate lastDay, int refits, List<String> maps, boolean robustness,
                           String stateLow, String stateHigh) {
    }

    /** The traded asset. */
    public record Asset(String kind, String code, String name, String basis, String basisLabel, LocalDate firstDate,
                        LocalDate lastDate, int days, double lastClose) {
    }

    /** One input series: months stored and the last one published. */
    public record Coverage(String feature, String label, String codes, LocalDate firstMonth, LocalDate lastMonth,
                           LocalDate lastRelease, Double lastValue) {
    }

    /** A reporting period: the whole test window, its halves, and the whole window without its last year. */
    public record Period(String key, String label, LocalDate from, LocalDate to, int days) {
    }

    public record Strategy(String key, String name, String color, String kind, String map, String rule,
                           boolean benchmark) {
    }

    public record StrategyStats(String strategy, String period, Double cagr, Double vol, Double sharpe, Double maxDd,
                                Double calmar, Double exposure, int trades, Double growth) {
    }

    /** The headline model's states: means in the features' units, persistence; last refit and the average of all. */
    public record States(List<String> names, Map<String, List<String>> labels, double[][] meansLast,
                         double[][] meansAverage, double[] persistenceLast, double[] persistenceAverage,
                         LocalDate lastRefit, Map<String, Map<String, Integer>> learnedLabelCounts) {
    }

    /** One quarterly fit of the headline model. */
    public record Fit(LocalDate refit, int trainMonths, LocalDate lastTraining, double logLikelihood, int seed,
                      int iterations, boolean converged, double[][] means, double[] persistence) {
    }

    /** A climate month as decided by the headline model, under every map. */
    public record Month(LocalDate periodEnd, LocalDate known, LocalDate effective, LocalDate refit, int state,
                        double pState, double[] probs, Map<String, String> regimes, double[] features) {
    }

    /**
     * The test window day by day: close, SMA 200, the regime in force under each map, each strategy's exposure
     * (decided at that close) and growth of 1 after costs.
     */
    public record Daily(List<LocalDate> dates, double[] close, Double[] sma200, Map<String, String[]> regimes,
                        Map<String, double[]> exposure, Map<String, double[]> equity) {
    }

    /** The asset's daily return on the days a regime was in force (decided the day before). */
    public record RegimeReturn(String map, String period, String regime, int days, Double share, Double annReturn,
                               Double annVol, Double tVsRest) {
    }

    public record Robustness(int configurations, int variants, List<Variant> rows, List<RobustSummary> summary,
                             List<DimensionRow> byDimension, List<HeatCell> heatmap, List<String> featureSets,
                             List<Integer> ks, Map<String, Double> bhCagr, Map<String, Double> smaCagr,
                             Long fitsTrained, Long fitsReused) {
    }

    /** One variant in one period. {@code primary}: one of the model's own maps (not a comparison). */
    public record Variant(String features, int k, double prior, String map, String rule, String period,
                          boolean primary, Double cagr, Double excess, Double excessSma, Double maxDd,
                          Double ddBetter, Double sharpe, Double exposure, int trades) {
    }

    /** {@code scope}: {@code primary} = every variant of the model's own maps; else one map's key. */
    public record RobustSummary(String scope, String period, int n, Double beatBh, Double beatSma, Double beatBoth,
                                Double medianExcess, Double worst, Double best, Double medianDdBetter) {
    }

    public record DimensionRow(String dimension, String value, String period, int n, Double beatBh, Double beatSma,
                               Double medianExcess) {
    }

    public record HeatCell(String period, String features, int k, Double medianExcess) {
    }

    public record Distribution(double[] binEdges, List<StrategyDistribution> strategies) {
    }

    /** Monthly and daily return distribution and tail risk of one strategy, with its Q-Q points. */
    public record StrategyDistribution(String strategy, int months, int[] histogram, double[] monthly,
                                       List<String> monthLabels, Double cashMonths, Double monthlyMean,
                                       Double monthlySd, Double monthlySkew, Double monthlyExcessKurtosis,
                                       Double monthlyJbP, Double var5Normal, Double var5Historical, Double es5Normal,
                                       Double es5Historical, Double worstMonth, String worstMonthDate,
                                       Double bestMonth, int monthsLeMinus10, Double normalExpectsLeMinus10,
                                       int investedDays, Double dailyMean, Double dailySd, Double dailySkew,
                                       Double dailyExcessKurtosis, Double dailyJbP, Double worstDay, Qq qq) {
    }

    /**
     * Normal Q-Q of the daily returns on invested days: theoretical quantiles (Filliben, as scipy's probplot) and
     * the sorted returns, thinned to at most ~400 points (every tail point kept), with the least-squares line.
     */
    public record Qq(double[] theoretical, double[] observed, Double slope, Double intercept, int n) {
    }

    public record Today(LocalDate lastDay, double lastClose, Double sma200, boolean aboveSma,
                        Map<String, MonthSignal> lastSignal, Map<String, Double> exposureNow,
                        Map<String, Double> latestFeatures, Map<String, LocalDate> latestFeatureMonths) {
    }

    public record MonthSignal(LocalDate periodEnd, LocalDate known, LocalDate effective, int state, String stateName,
                              double pState, double[] probs, String regime, List<String> labels) {
    }

    /** The model summary: the verdict by the test protocol, the figures behind it, the caveats. */
    public record Summary(String verdict, String verdictLevel, List<String> findings, List<String> caveats,
                          String researchVerdict, String headlineStrategy) {
    }
}
