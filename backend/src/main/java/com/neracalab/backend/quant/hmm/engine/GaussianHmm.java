package com.neracalab.backend.quant.hmm.engine;

/**
 * A Gaussian hidden Markov model with diagonal covariance (hmmlearn's {@code GaussianHMM(covariance_type="diag")}),
 * in standardised feature units.
 *
 * @param start [state] start probabilities
 * @param trans [from][to] transition probabilities
 * @param means [state][feature] state means
 * @param vars  [state][feature] state variances
 */
public record GaussianHmm(double[] start, double[][] trans, double[][] means, double[][] vars) {

    private static final double LOG_2PI = Math.log(2 * Math.PI);
    /** as the notebooks' filter: log(p + 1e-300) */
    private static final double TINY = 1e-300;

    public int states() {
        return start.length;
    }

    public int features() {
        return means[0].length;
    }

    /** Log density of each observation under each state: [t][state]. */
    double[][] logEmission(double[][] x) {
        int k = states();
        int f = features();
        double[][] out = new double[x.length][k];
        double[] constant = new double[k];
        for (int s = 0; s < k; s++) {
            double c = f * LOG_2PI;
            for (int j = 0; j < f; j++) {
                c += Math.log(vars[s][j]);
            }
            constant[s] = c;
        }
        for (int t = 0; t < x.length; t++) {
            for (int s = 0; s < k; s++) {
                double q = 0;
                for (int j = 0; j < f; j++) {
                    double d = x[t][j] - means[s][j];
                    q += d * d / vars[s][j];
                }
                out[t][s] = -0.5 * (constant[s] + q);
            }
        }
        return out;
    }

    /**
     * Log density as hmmlearn computes it ({@code log_multivariate_normal_density_diag}, the square expanded):
     * {@code -0.5 (f log 2pi + sum log var + sum mean^2 / var - 2 x.(mean / var) + x^2.(1 / var))}.
     */
    double[][] logEmissionExpanded(double[][] x) {
        int k = states();
        int f = features();
        double[][] out = new double[x.length][k];
        double[] constant = new double[k];
        double[][] meanOverVar = new double[k][f];
        double[][] invVar = new double[k][f];
        for (int s = 0; s < k; s++) {
            double logDet = 0;
            double m2 = 0;
            for (int j = 0; j < f; j++) {
                logDet += Math.log(vars[s][j]);
                m2 += means[s][j] * means[s][j] / vars[s][j];
                meanOverVar[s][j] = means[s][j] / vars[s][j];
                invVar[s][j] = 1.0 / vars[s][j];
            }
            constant[s] = f * LOG_2PI + logDet + m2;
        }
        for (int t = 0; t < x.length; t++) {
            for (int s = 0; s < k; s++) {
                double cross = 0;
                double sq = 0;
                for (int j = 0; j < f; j++) {
                    cross += x[t][j] * meanOverVar[s][j];
                    sq += x[t][j] * x[t][j] * invVar[s][j];
                }
                out[t][s] = -0.5 * (constant[s] - 2 * cross + sq);
            }
        }
        return out;
    }

    /** Log-likelihood of the sequence ({@code GaussianHMM.score}): forward algorithm, log(0) = -inf. */
    public double score(double[][] x) {
        if (x.length == 0) {
            return 0;
        }
        int k = states();
        double[][] logB = logEmissionExpanded(x);
        double[][] logA = log(trans, 0);
        double[] alpha = new double[k];
        for (int s = 0; s < k; s++) {
            alpha[s] = Math.log(start[s]) + logB[0][s];
        }
        double[] terms = new double[k];
        for (int t = 1; t < x.length; t++) {
            double[] next = new double[k];
            for (int j = 0; j < k; j++) {
                for (int i = 0; i < k; i++) {
                    terms[i] = alpha[i] + logA[i][j];
                }
                next[j] = Num.logSumExp(terms) + logB[t][j];
            }
            alpha = next;
        }
        return Num.logSumExp(alpha);
    }

    /**
     * Filtered state probabilities P(state_t | x_1 .. x_t): the forward algorithm only, normalised every step (the
     * notebooks' {@code filtered}). Month t never sees a later month - no Viterbi, no smoothing.
     */
    public double[][] filter(double[][] x) {
        int k = states();
        double[][] logB = logEmission(x);
        double[][] logA = log(trans, TINY);
        double[][] out = new double[x.length][];
        double[] alpha = new double[k];
        double[] terms = new double[k];
        for (int t = 0; t < x.length; t++) {
            double[] next = new double[k];
            for (int j = 0; j < k; j++) {
                if (t == 0) {
                    next[j] = Math.log(start[j] + TINY) + logB[t][j];
                } else {
                    for (int i = 0; i < k; i++) {
                        terms[i] = alpha[i] + logA[i][j];
                    }
                    next[j] = Num.logSumExp(terms) + logB[t][j];
                }
            }
            double norm = Num.logSumExp(next);
            double[] probs = new double[k];
            for (int j = 0; j < k; j++) {
                next[j] -= norm;
                probs[j] = Math.exp(next[j]);
            }
            alpha = next;
            out[t] = probs;
        }
        return out;
    }

    /** The model with its states in the given order ({@code order[i]} = the old index of new state i). */
    public GaussianHmm reorder(int[] order) {
        int k = states();
        double[] s = new double[k];
        double[][] a = new double[k][k];
        double[][] m = new double[k][];
        double[][] v = new double[k][];
        for (int i = 0; i < k; i++) {
            s[i] = start[order[i]];
            m[i] = means[order[i]].clone();
            v[i] = vars[order[i]].clone();
            for (int j = 0; j < k; j++) {
                a[i][j] = trans[order[i]][order[j]];
            }
        }
        return new GaussianHmm(s, a, m, v);
    }

    static double[][] log(double[][] p, double tiny) {
        double[][] out = new double[p.length][p[0].length];
        for (int i = 0; i < p.length; i++) {
            for (int j = 0; j < p[i].length; j++) {
                out[i][j] = Math.log(p[i][j] + tiny);
            }
        }
        return out;
    }
}
