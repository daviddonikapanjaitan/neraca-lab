package com.neracalab.backend.quant.hmm.engine;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * The quarterly walk-forward of the research notebooks ({@code walk_forward} in notebook 9): at each quarter start
 * {@code q0} the HMM is fitted on the months whose whole feature vector was released before {@code q0} (clip bounds,
 * mean and SD from that window only), its states are ordered by the mean of the ordering feature (label switching),
 * and the filtered probabilities of every month released before the next refit {@code q1} are computed from the
 * first month of the history on. That fit decides the months released in {@code [q0, q1)}; the first fit also
 * decides the last training month, so a position exists on the first test day.
 */
public final class WalkForward {

    public static final double CLIP_LO = 0.005;
    public static final double CLIP_HI = 0.995;
    /** fewer training months than this: the fit is refused */
    public static final int MIN_TRAINING_MONTHS = 36;

    /**
     * One quarterly fit: its scaling and its model (states ordered).
     *
     * @param trainMonths   months in the training window
     * @param lastTraining  the last training month's period end
     */
    public record Fit(LocalDate refit, int trainMonths, LocalDate lastTraining, double[] clipLo, double[] clipHi,
                      double[] mu, double[] sd, GaussianHmm model, double logLikelihood, int seed, int iterations,
                      boolean converged) {

        /** Clip a raw feature vector to the training bounds, then standardise it. */
        public double[] standardise(double[] raw) {
            double[] z = new double[raw.length];
            for (int f = 0; f < raw.length; f++) {
                double v = Math.min(Math.max(raw[f], clipLo[f]), clipHi[f]);
                z[f] = (v - mu[f]) / sd[f];
            }
            return z;
        }

        /** State means in the features' own units ({@code mean x sd + mu}). */
        public double[][] meansRaw() {
            double[][] m = model.means();
            double[][] out = new double[m.length][m[0].length];
            for (int s = 0; s < m.length; s++) {
                for (int f = 0; f < m[s].length; f++) {
                    out[s][f] = m[s][f] * sd[f] + mu[f];
                }
            }
            return out;
        }
    }

    /** A month as seen by one refit: its filtered probabilities, whether it was a training month, whether this fit decides it. */
    public record FilteredMonth(FeatureMonth month, double[] probs, boolean train, boolean decides) {
    }

    /** One refit and every month it filtered. */
    public record Step(Fit fit, List<FilteredMonth> months) {
    }

    /** Fits the model of one training window (standardised data); may answer from a cache. */
    @FunctionalInterface
    public interface Trainer {
        HmmTrainer.Fit train(LocalDate refit, double[][] standardised);
    }

    private WalkForward() {
    }

    /** Quarter starts from {@code testStart} (rounded up to a quarter start) to {@code lastDay} (pandas {@code freq="QS"}). */
    public static List<LocalDate> refitDates(LocalDate testStart, LocalDate lastDay) {
        LocalDate q = LocalDate.of(testStart.getYear(), ((testStart.getMonthValue() - 1) / 3) * 3 + 1, 1);
        if (q.isBefore(testStart)) {
            q = q.plusMonths(3);
        }
        List<LocalDate> out = new ArrayList<>();
        while (!q.isAfter(lastDay)) {
            out.add(q);
            q = q.plusMonths(3);
        }
        return out;
    }

    /** The training window of a refit: the months known before it (the months must be in order). */
    public static List<FeatureMonth> training(List<FeatureMonth> months, LocalDate refit) {
        return months.stream().filter(m -> m.known().isBefore(refit)).toList();
    }

    /**
     * Clip bounds, mean and SD of a training window and its standardised data:
     * {@code [clipLo, clipHi, mu, sd]} and the matrix.
     */
    public static Scaling scaling(List<FeatureMonth> train) {
        int n = train.size();
        int f = train.get(0).x().length;
        double[] lo = new double[f];
        double[] hi = new double[f];
        double[] mu = new double[f];
        double[] sd = new double[f];
        double[][] clipped = new double[n][f];
        for (int j = 0; j < f; j++) {
            double[] col = new double[n];
            for (int t = 0; t < n; t++) {
                col[t] = train.get(t).x()[j];
            }
            lo[j] = Num.quantile(col, CLIP_LO);
            hi[j] = Num.quantile(col, CLIP_HI);
            for (int t = 0; t < n; t++) {
                col[t] = Math.min(Math.max(col[t], lo[j]), hi[j]);
                clipped[t][j] = col[t];
            }
            mu[j] = Num.mean(col);
            sd[j] = Num.std(col);
            if (!(sd[j] > 0)) {
                throw new IllegalStateException("feature " + j + " is constant in the training window");
            }
        }
        double[][] z = new double[n][f];
        for (int t = 0; t < n; t++) {
            for (int j = 0; j < f; j++) {
                z[t][j] = (clipped[t][j] - mu[j]) / sd[j];
            }
        }
        return new Scaling(lo, hi, mu, sd, z);
    }

    /** Training-window scaling and the standardised training data. */
    public record Scaling(double[] clipLo, double[] clipHi, double[] mu, double[] sd, double[][] z) {
    }

    /**
     * The whole walk-forward.
     *
     * @param months       the feature history, ordered by month
     * @param refits       quarter starts ({@link #refitDates})
     * @param lastDay      the last trading day: the newest fit decides the months released up to it
     * @param orderFeature the feature whose state means order the states (ascending)
     * @param trainer      fits one window
     */
    public static List<Step> run(List<FeatureMonth> months, List<LocalDate> refits, LocalDate lastDay,
                                 int orderFeature, Trainer trainer) {
        List<Step> out = new ArrayList<>();
        for (int i = 0; i < refits.size(); i++) {
            LocalDate q0 = refits.get(i);
            LocalDate q1 = i + 1 < refits.size() ? refits.get(i + 1) : lastDay.plusDays(1);
            List<FeatureMonth> train = training(months, q0);
            if (train.size() < MIN_TRAINING_MONTHS) {
                throw new IllegalStateException("only " + train.size() + " months of features were released before "
                        + q0 + " (at least " + MIN_TRAINING_MONTHS + " are needed)");
            }
            Scaling sc = scaling(train);
            HmmTrainer.Fit trained = trainer.train(q0, sc.z());
            int[] order = orderBy(trained.model().means(), orderFeature);
            GaussianHmm model = trained.model().reorder(order);
            FeatureMonth lastTraining = train.get(train.size() - 1);
            Fit fit = new Fit(q0, train.size(), lastTraining.periodEnd(), sc.clipLo(), sc.clipHi(), sc.mu(), sc.sd(),
                    model, trained.logLikelihood(), trained.seed(), trained.iterations(), trained.converged());

            List<FeatureMonth> upto = months.stream().filter(m -> m.known().isBefore(q1)).toList();
            double[][] z = new double[upto.size()][];
            for (int t = 0; t < upto.size(); t++) {
                z[t] = fit.standardise(upto.get(t).x());
            }
            double[][] probs = model.filter(z);
            List<FilteredMonth> fm = new ArrayList<>(upto.size());
            for (int t = 0; t < upto.size(); t++) {
                FeatureMonth m = upto.get(t);
                boolean train0 = m.known().isBefore(q0);
                boolean decides = !train0 || (i == 0 && m == lastTraining);
                fm.add(new FilteredMonth(m, probs[t], train0, decides));
            }
            out.add(new Step(fit, fm));
        }
        return out;
    }

    /** State indexes sorted by the mean of one feature, ascending (numpy argsort; a stable sort on ties). */
    static int[] orderBy(double[][] means, int feature) {
        Integer[] idx = new Integer[means.length];
        for (int i = 0; i < idx.length; i++) {
            idx[i] = i;
        }
        Arrays.sort(idx, (a, b) -> Double.compare(means[a][feature], means[b][feature]));
        return Arrays.stream(idx).mapToInt(Integer::intValue).toArray();
    }
}
