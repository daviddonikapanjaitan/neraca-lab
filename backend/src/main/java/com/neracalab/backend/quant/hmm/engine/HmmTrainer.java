package com.neracalab.backend.quant.hmm.engine;

/**
 * Trains a {@link GaussianHmm} by expectation-maximisation exactly as the research notebooks do with hmmlearn 0.3.3
 * ({@code GaussianHMM(n_components=k, covariance_type="diag", n_iter=500, tol=1e-4, random_state=seed,
 * transmat_prior=1 + prior x I)}, the best of seeds 0 - 5 by log-likelihood):
 * <ul>
 *   <li>start: start probabilities and transition rows drawn from Dirichlet(1 / k) by numpy's
 *       {@code RandomState(seed)} ({@link NumpyRandom}), means from scikit-learn's k-means with the same seed
 *       ({@link KMeans}), variances = the data's variance (ddof 1) + 0.001 for every state;</li>
 *   <li>E-step in log space (forward-backward, hmmlearn's {@code _hmmc} arithmetic);</li>
 *   <li>M-step with hmmlearn's priors: transitions {@code max(prior_ij - 1 + xi_ij, 0)} normalised per row (the
 *       sticky prior adds {@code prior} to staying in a state), means {@code sum(gamma x) / sum(gamma)}, variances
 *       {@code (0.01 + sum(gamma x^2) - 2 mean sum(gamma x) + mean^2 sum(gamma)) / sum(gamma)};</li>
 *   <li>stops when the log-likelihood improves by less than {@code tol}, or after {@code maxIterations}.</li>
 * </ul>
 * The likelihood has many local optima, so which seed wins matters: with the same random numbers as numpy the Java
 * fits land on the notebooks' fits ({@code HmmTrainerTest}, {@code EnsoNotebookParityTest}).
 */
public final class HmmTrainer {

    public static final int MAX_ITERATIONS = 500;
    public static final double TOL = 1e-4;
    private static final double MIN_COVAR = 1e-3;
    private static final double COVARS_PRIOR = 1e-2;
    private static final int KMEANS_STARTS = 10;

    /** One trained model and how it was found. */
    public record Fit(GaussianHmm model, double logLikelihood, int seed, int iterations, boolean converged,
                      int seedsTried, int seedsFailed) {
    }

    private HmmTrainer() {
    }

    /**
     * The best of {@code seeds} by log-likelihood (the first seed on a tie, as the notebooks' strict {@code >}).
     *
     * @param x     observations [t][feature] (standardised)
     * @param k     number of states
     * @param prior sticky prior added to the diagonal of the transition prior (hmmlearn: {@code 1 + prior x I})
     * @throws IllegalStateException when no seed gives a finite log-likelihood
     */
    public static Fit fit(double[][] x, int k, double prior, int[] seeds) {
        Fit best = null;
        int failed = 0;
        for (int seed : seeds) {
            Fit f = fitOnce(x, k, prior, seed);
            if (f == null) {
                failed++;
                continue;
            }
            if (best == null || f.logLikelihood() > best.logLikelihood()) {
                best = f;
            }
        }
        if (best == null) {
            throw new IllegalStateException("no seed converged (" + seeds.length + " tried, k = " + k + ", "
                    + x.length + " observations)");
        }
        return new Fit(best.model(), best.logLikelihood(), best.seed(), best.iterations(), best.converged(),
                seeds.length, failed);
    }

    /** One seed; null when the fit breaks down (an empty state, a non-finite likelihood). */
    static Fit fitOnce(double[][] x, int k, double prior, int seed) {
        int n = x.length;
        int f = x[0].length;
        if (n < k + 1) {
            return null;
        }
        // hmmlearn BaseHMM._init: one RandomState(seed) draws the start probabilities, then the transition rows
        NumpyRandom rng = new NumpyRandom(seed);
        double[] alpha = new double[k];
        java.util.Arrays.fill(alpha, 1.0 / k);
        double[] start = rng.dirichlet(alpha);
        double[][] trans = new double[k][];
        for (int i = 0; i < k; i++) {
            trans[i] = rng.dirichlet(alpha);
        }
        // GaussianHMM._init: KMeans(random_state=seed) - a fresh RandomState(seed)
        double[][] means = KMeans.centers(x, k, KMEANS_STARTS, seed);
        double[][] vars = new double[k][f];
        for (int j = 0; j < f; j++) {
            double[] col = new double[n];
            for (int t = 0; t < n; t++) {
                col[t] = x[t][j];
            }
            double sd = Num.std(col);
            double v = sd * sd + MIN_COVAR;
            for (int s = 0; s < k; s++) {
                vars[s][j] = v;
            }
        }
        GaussianHmm model = new GaussianHmm(start, trans, means, vars);

        double previous = Double.NaN;
        boolean converged = false;
        int iterations = 0;
        double[][] fwd = new double[n][k];
        double[][] bwd = new double[n][k];
        double[] terms = new double[k];
        for (int iter = 0; iter < MAX_ITERATIONS; iter++) {
            iterations = iter + 1;
            double[][] logB = model.logEmissionExpanded(x);
            double[][] logA = GaussianHmm.log(model.trans(), 0);
            // forward
            for (int s = 0; s < k; s++) {
                fwd[0][s] = Math.log(model.start()[s]) + logB[0][s];
            }
            for (int t = 1; t < n; t++) {
                for (int j = 0; j < k; j++) {
                    for (int i = 0; i < k; i++) {
                        terms[i] = fwd[t - 1][i] + logA[i][j];
                    }
                    fwd[t][j] = Num.logSumExp(terms) + logB[t][j];
                }
            }
            double logProb = Num.logSumExp(fwd[n - 1]);
            if (!Double.isFinite(logProb)) {
                return null;
            }
            // backward
            java.util.Arrays.fill(bwd[n - 1], 0);
            for (int t = n - 2; t >= 0; t--) {
                for (int i = 0; i < k; i++) {
                    for (int j = 0; j < k; j++) {
                        terms[j] = logA[i][j] + logB[t + 1][j] + bwd[t + 1][j];
                    }
                    bwd[t][i] = Num.logSumExp(terms);
                }
            }
            // sufficient statistics
            double[] post = new double[k];
            double[][] obs = new double[k][f];
            double[][] obs2 = new double[k][f];
            double[] startStats = new double[k];
            double[] gamma = new double[k];
            for (int t = 0; t < n; t++) {
                for (int s = 0; s < k; s++) {
                    gamma[s] = fwd[t][s] + bwd[t][s];
                }
                double norm = Num.logSumExp(gamma);
                for (int s = 0; s < k; s++) {
                    double g = Math.exp(gamma[s] - norm);
                    post[s] += g;
                    if (t == 0) {
                        startStats[s] = g;
                    }
                    for (int j = 0; j < f; j++) {
                        obs[s][j] += g * x[t][j];
                        obs2[s][j] += g * (x[t][j] * x[t][j]);
                    }
                }
            }
            // xi summed in log space (hmmlearn's compute_log_xi_sum)
            double[][] logXi = new double[k][k];
            for (double[] row : logXi) {
                java.util.Arrays.fill(row, Double.NEGATIVE_INFINITY);
            }
            for (int t = 0; t < n - 1; t++) {
                for (int i = 0; i < k; i++) {
                    for (int j = 0; j < k; j++) {
                        double w = fwd[t][i] + logA[i][j] + logB[t + 1][j] + bwd[t + 1][j] - logProb;
                        logXi[i][j] = logAddExp(logXi[i][j], w);
                    }
                }
            }
            // M-step
            double[] newStart = new double[k];
            for (int s = 0; s < k; s++) {
                newStart[s] = model.start()[s] == 0 ? 0 : Math.max(startStats[s], 0);
            }
            normalise(newStart);
            double[][] newTrans = new double[k][k];
            for (int i = 0; i < k; i++) {
                for (int j = 0; j < k; j++) {
                    double priorIj = 1 + (i == j ? prior : 0);
                    newTrans[i][j] = model.trans()[i][j] == 0 ? 0 : Math.max(priorIj - 1 + Math.exp(logXi[i][j]), 0);
                }
                normalise(newTrans[i]);
            }
            double[][] newMeans = new double[k][f];
            double[][] newVars = new double[k][f];
            for (int s = 0; s < k; s++) {
                for (int j = 0; j < f; j++) {
                    double m = obs[s][j] / post[s];
                    double cn = obs2[s][j] - 2 * m * obs[s][j] + m * m * post[s];
                    newMeans[s][j] = m;
                    newVars[s][j] = (COVARS_PRIOR + cn) / Math.max(post[s], 1e-5);
                    if (!Double.isFinite(m) || !(newVars[s][j] > 0)) {
                        return null;
                    }
                }
            }
            model = new GaussianHmm(newStart, newTrans, newMeans, newVars);
            if (iter > 0 && logProb - previous < TOL) {
                converged = true;
                break;
            }
            previous = logProb;
        }
        double score = model.score(x);
        if (!Double.isFinite(score)) {
            return null;
        }
        return new Fit(model, score, seed, iterations, converged, 1, 0);
    }

    /** hmmlearn's {@code _logaddexp}: -inf is the neutral element. */
    private static double logAddExp(double a, double b) {
        if (Double.isInfinite(a) && a < 0) {
            return b;
        }
        if (Double.isInfinite(b) && b < 0) {
            return a;
        }
        return Math.max(a, b) + Math.log1p(Math.exp(-Math.abs(a - b)));
    }

    /** numpy's {@code normalize}: divide by the sum, a zero sum left as it is. */
    private static void normalise(double[] v) {
        double s = 0;
        for (double d : v) {
            s += d;
        }
        if (s == 0) {
            return;
        }
        for (int i = 0; i < v.length; i++) {
            v[i] /= s;
        }
    }
}
