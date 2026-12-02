package com.neracalab.backend.quant.hmm.engine;

/**
 * numpy's legacy {@code np.random.RandomState(seed)}: the MT19937 generator seeded as {@code mt19937_seed}, and the
 * legacy samplers the research notebooks' libraries draw from ({@code random_sample}, {@code uniform},
 * {@code choice} with probabilities, {@code dirichlet} through {@code legacy_standard_gamma} /
 * {@code legacy_gauss}). Same seed, same numbers as numpy - so hmmlearn's random starts and scikit-learn's k-means++
 * seeding can be reproduced exactly ({@code NumpyRandomTest} checks it against numpy 2.5.4).
 */
final class NumpyRandom {

    private static final int N = 624;
    private static final int M = 397;
    private static final int MATRIX_A = 0x9908b0df;
    private static final int UPPER_MASK = 0x80000000;
    private static final int LOWER_MASK = 0x7fffffff;

    private final int[] mt = new int[N];
    private int pos;
    private boolean hasGauss;
    private double gauss;

    NumpyRandom(long seed) {
        if (seed < 0 || seed > 0xffffffffL) {
            throw new IllegalArgumentException("seed must be between 0 and 2^32 - 1");
        }
        long s = seed & 0xffffffffL;
        for (int i = 0; i < N; i++) {
            mt[i] = (int) s;
            s = (1812433253L * (s ^ (s >>> 30)) + i + 1) & 0xffffffffL;
        }
        pos = N;
    }

    /** The next 32 random bits (genrand_int32). */
    int next32() {
        if (pos >= N) {
            int kk;
            int y;
            for (kk = 0; kk < N - M; kk++) {
                y = (mt[kk] & UPPER_MASK) | (mt[kk + 1] & LOWER_MASK);
                mt[kk] = mt[kk + M] ^ (y >>> 1) ^ ((y & 1) != 0 ? MATRIX_A : 0);
            }
            for (; kk < N - 1; kk++) {
                y = (mt[kk] & UPPER_MASK) | (mt[kk + 1] & LOWER_MASK);
                mt[kk] = mt[kk + (M - N)] ^ (y >>> 1) ^ ((y & 1) != 0 ? MATRIX_A : 0);
            }
            y = (mt[N - 1] & UPPER_MASK) | (mt[0] & LOWER_MASK);
            mt[N - 1] = mt[M - 1] ^ (y >>> 1) ^ ((y & 1) != 0 ? MATRIX_A : 0);
            pos = 0;
        }
        int y = mt[pos++];
        y ^= (y >>> 11);
        y ^= (y << 7) & 0x9d2c5680;
        y ^= (y << 15) & 0xefc60000;
        y ^= (y >>> 18);
        return y;
    }

    /** {@code random_sample()}: a double in [0, 1) from 53 random bits. */
    double randomSample() {
        long a = (next32() & 0xffffffffL) >>> 5;
        long b = (next32() & 0xffffffffL) >>> 6;
        return (a * 67108864.0 + b) / 9007199254740992.0;
    }

    /** {@code legacy_gauss}: the polar Box-Muller method, keeping the second value for the next call. */
    double gauss() {
        if (hasGauss) {
            hasGauss = false;
            double tmp = gauss;
            gauss = 0;
            return tmp;
        }
        double x1;
        double x2;
        double r2;
        do {
            x1 = 2.0 * randomSample() - 1.0;
            x2 = 2.0 * randomSample() - 1.0;
            r2 = x1 * x1 + x2 * x2;
        } while (r2 >= 1.0 || r2 == 0.0);
        double f = Math.sqrt(-2.0 * Math.log(r2) / r2);
        gauss = f * x1;
        hasGauss = true;
        return f * x2;
    }

    /** {@code legacy_standard_exponential}. */
    double standardExponential() {
        return -Math.log(1.0 - randomSample());
    }

    /** {@code legacy_standard_gamma}. */
    double standardGamma(double shape) {
        if (shape == 1.0) {
            return standardExponential();
        }
        if (shape == 0.0) {
            return 0.0;
        }
        if (shape < 1.0) {
            while (true) {
                double u = randomSample();
                double v = standardExponential();
                if (u <= 1.0 - shape) {
                    double x = Math.pow(u, 1.0 / shape);
                    if (x <= v) {
                        return x;
                    }
                } else {
                    double y = -Math.log((1 - u) / shape);
                    double x = Math.pow(1.0 - shape + shape * y, 1.0 / shape);
                    if (x <= v + y) {
                        return x;
                    }
                }
            }
        }
        double b = shape - 1.0 / 3.0;
        double c = 1.0 / Math.sqrt(9 * b);
        while (true) {
            double x;
            double v;
            do {
                x = gauss();
                v = 1.0 + c * x;
            } while (v <= 0.0);
            v = v * v * v;
            double u = randomSample();
            if (u < 1.0 - 0.0331 * (x * x) * (x * x)) {
                return b * v;
            }
            if (Math.log(u) < 0.5 * x * x + b * (1.0 - v + Math.log(v))) {
                return b * v;
            }
        }
    }

    /** {@code dirichlet(alpha)}: one draw (legacy: gammas divided by their sum). */
    double[] dirichlet(double[] alpha) {
        double[] out = new double[alpha.length];
        double acc = 0;
        for (int j = 0; j < alpha.length; j++) {
            out[j] = standardGamma(alpha[j]);
            acc += out[j];
        }
        double inv = 1 / acc;
        for (int j = 0; j < alpha.length; j++) {
            out[j] *= inv;
        }
        return out;
    }

    /**
     * {@code choice(n, p=[1/n] * n)}: the cumulative probabilities (summed one after the other, divided by the last)
     * searched for one {@code random_sample} (side right).
     */
    int choiceUniform(int n) {
        double[] cdf = new double[n];
        double p = 1.0 / n;
        double acc = 0;
        for (int i = 0; i < n; i++) {
            acc += p;
            cdf[i] = acc;
        }
        double last = cdf[n - 1];
        for (int i = 0; i < n; i++) {
            cdf[i] /= last;
        }
        double u = randomSample();
        int lo = 0;
        int hi = n;
        while (lo < hi) {
            int mid = (lo + hi) >>> 1;
            if (cdf[mid] <= u) {
                lo = mid + 1;
            } else {
                hi = mid;
            }
        }
        return lo;
    }
}
