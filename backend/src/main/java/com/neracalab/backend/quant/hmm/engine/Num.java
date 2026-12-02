package com.neracalab.backend.quant.hmm.engine;

import java.util.Arrays;

/**
 * Numerics of the quant pages, written to give the same numbers as numpy / pandas / scipy in the research notebooks
 * ({@code quant_idx/4_el_nino_markov_models/9-el-nino-hmm.ipynb}): sample standard deviation (ddof 1), linear
 * quantiles, biased skew and excess kurtosis ({@code scipy.stats.skew} / {@code kurtosis} defaults), the Jarque-Bera
 * p-value, the normal distribution and Filliben's order statistic medians ({@code scipy.stats.probplot}).
 */
public final class Num {

    private static final double SQRT_2PI = Math.sqrt(2 * Math.PI);

    private Num() {
    }

    // ------------------------------------------------------------------ moments

    public static double mean(double[] x) {
        if (x.length == 0) {
            return Double.NaN;
        }
        double s = 0;
        for (double v : x) {
            s += v;
        }
        return s / x.length;
    }

    /** Sample standard deviation (ddof 1, as pandas); NaN below two values. */
    public static double std(double[] x) {
        if (x.length < 2) {
            return Double.NaN;
        }
        double m = mean(x);
        double s = 0;
        for (double v : x) {
            s += (v - m) * (v - m);
        }
        return Math.sqrt(s / (x.length - 1));
    }

    private static double centralMoment(double[] x, double m, int order) {
        double s = 0;
        for (double v : x) {
            s += Math.pow(v - m, order);
        }
        return s / x.length;
    }

    /** Biased sample skewness, {@code scipy.stats.skew(x)}; NaN for fewer than 3 values or a constant series. */
    public static double skew(double[] x) {
        if (x.length < 3) {
            return Double.NaN;
        }
        double m = mean(x);
        double m2 = centralMoment(x, m, 2);
        if (m2 <= 0) {
            return Double.NaN;
        }
        return centralMoment(x, m, 3) / Math.pow(m2, 1.5);
    }

    /** Biased excess kurtosis (Fisher), {@code scipy.stats.kurtosis(x)}; NaN for fewer than 4 values or a constant. */
    public static double excessKurtosis(double[] x) {
        if (x.length < 4) {
            return Double.NaN;
        }
        double m = mean(x);
        double m2 = centralMoment(x, m, 2);
        if (m2 <= 0) {
            return Double.NaN;
        }
        return centralMoment(x, m, 4) / (m2 * m2) - 3;
    }

    /** p-value of the Jarque-Bera normality test ({@code scipy.stats.jarque_bera}: chi-square, 2 degrees of freedom). */
    public static double jarqueBeraP(double[] x) {
        double s = skew(x);
        double k = excessKurtosis(x);
        if (Double.isNaN(s) || Double.isNaN(k)) {
            return Double.NaN;
        }
        double jb = x.length / 6.0 * (s * s + k * k / 4);
        return Math.exp(-jb / 2);
    }

    /** Welch's t statistic of the means of {@code a} and {@code b} ({@code ttest_ind(equal_var=False).statistic}). */
    public static double welchT(double[] a, double[] b) {
        if (a.length < 2 || b.length < 2) {
            return Double.NaN;
        }
        double va = Math.pow(std(a), 2) / a.length;
        double vb = Math.pow(std(b), 2) / b.length;
        double se = Math.sqrt(va + vb);
        return se > 0 ? (mean(a) - mean(b)) / se : Double.NaN;
    }

    /** Quantile with linear interpolation (numpy / pandas default); NaN for an empty array. */
    public static double quantile(double[] x, double q) {
        if (x.length == 0) {
            return Double.NaN;
        }
        double[] s = x.clone();
        Arrays.sort(s);
        return quantileSorted(s, q);
    }

    public static double quantileSorted(double[] sorted, double q) {
        double h = (sorted.length - 1) * q;
        int lo = (int) Math.floor(h);
        int hi = Math.min(lo + 1, sorted.length - 1);
        return sorted[lo] + (h - lo) * (sorted[hi] - sorted[lo]);
    }

    /** Median ignoring NaN; NaN when every value is NaN. */
    public static double nanMedian(double[] x) {
        double[] v = Arrays.stream(x).filter(d -> !Double.isNaN(d)).toArray();
        return v.length == 0 ? Double.NaN : quantile(v, 0.5);
    }

    public static double min(double[] x) {
        return Arrays.stream(x).min().orElse(Double.NaN);
    }

    public static double max(double[] x) {
        return Arrays.stream(x).max().orElse(Double.NaN);
    }

    // ------------------------------------------------------------------ normal distribution

    public static double normPdf(double x) {
        return Math.exp(-0.5 * x * x) / SQRT_2PI;
    }

    /** Standard normal CDF (Hart 1968 / West 2005, double precision). */
    public static double normCdf(double x) {
        double xabs = Math.abs(x);
        double c;
        if (xabs > 37) {
            c = 0;
        } else {
            double e = Math.exp(-xabs * xabs / 2);
            if (xabs < 7.07106781186547) {
                double b = 3.52624965998911e-02 * xabs + 0.700383064443688;
                b = b * xabs + 6.37396220353165;
                b = b * xabs + 33.912866078383;
                b = b * xabs + 112.079291497871;
                b = b * xabs + 221.213596169931;
                b = b * xabs + 220.206867912376;
                c = e * b;
                b = 8.83883476483184e-02 * xabs + 1.75566716318264;
                b = b * xabs + 16.064177579207;
                b = b * xabs + 86.7807322029461;
                b = b * xabs + 296.564248779674;
                b = b * xabs + 637.333633378831;
                b = b * xabs + 793.826512519948;
                b = b * xabs + 440.413735824752;
                c = c / b;
            } else {
                double b = xabs + 0.65;
                b = xabs + 4 / b;
                b = xabs + 3 / b;
                b = xabs + 2 / b;
                b = xabs + 1 / b;
                c = e / b / 2.506628274631;
            }
        }
        return x > 0 ? 1 - c : c;
    }

    public static double normCdf(double x, double mu, double sd) {
        return normCdf((x - mu) / sd);
    }

    /** Standard normal quantile: Acklam's approximation and one Halley step on {@link #normCdf} (double precision). */
    public static double normPpf(double p) {
        if (!(p > 0 && p < 1)) {
            if (p == 0) {
                return Double.NEGATIVE_INFINITY;
            }
            if (p == 1) {
                return Double.POSITIVE_INFINITY;
            }
            return Double.NaN;
        }
        final double[] a = {-3.969683028665376e+01, 2.209460984245205e+02, -2.759285104469687e+02,
                1.383577518672690e+02, -3.066479806614716e+01, 2.506628277459239e+00};
        final double[] b = {-5.447609879822406e+01, 1.615858368580409e+02, -1.556989798598866e+02,
                6.680131188771972e+01, -1.328068155288572e+01};
        final double[] c = {-7.784894002430293e-03, -3.223964580411365e-01, -2.400758277161838e+00,
                -2.549732539343734e+00, 4.374664141464968e+00, 2.938163982698783e+00};
        final double[] d = {7.784695709041462e-03, 3.224671290700398e-01, 2.445134137142996e+00,
                3.754408661907416e+00};
        double plow = 0.02425;
        double x;
        if (p < plow) {
            double q = Math.sqrt(-2 * Math.log(p));
            x = (((((c[0] * q + c[1]) * q + c[2]) * q + c[3]) * q + c[4]) * q + c[5])
                    / ((((d[0] * q + d[1]) * q + d[2]) * q + d[3]) * q + 1);
        } else if (p <= 1 - plow) {
            double q = p - 0.5;
            double r = q * q;
            x = (((((a[0] * r + a[1]) * r + a[2]) * r + a[3]) * r + a[4]) * r + a[5]) * q
                    / (((((b[0] * r + b[1]) * r + b[2]) * r + b[3]) * r + b[4]) * r + 1);
        } else {
            double q = Math.sqrt(-2 * Math.log(1 - p));
            x = -(((((c[0] * q + c[1]) * q + c[2]) * q + c[3]) * q + c[4]) * q + c[5])
                    / ((((d[0] * q + d[1]) * q + d[2]) * q + d[3]) * q + 1);
        }
        double e = normCdf(x) - p;
        double u = e * SQRT_2PI * Math.exp(x * x / 2);
        return x - u / (1 + x * u / 2);
    }

    /**
     * The theoretical quantiles of a normal Q-Q plot of {@code n} values: Filliben's estimate of the order statistic
     * medians, as {@code scipy.stats.probplot}.
     */
    public static double[] fillibenQuantiles(int n) {
        double[] out = new double[n];
        if (n == 0) {
            return out;
        }
        double[] m = new double[n];
        m[n - 1] = Math.pow(0.5, 1.0 / n);
        m[0] = 1 - m[n - 1];
        for (int i = 2; i <= n - 1; i++) {
            m[i - 1] = (i - 0.3175) / (n + 0.365);
        }
        if (n == 1) {
            m[0] = 0.5;
        }
        for (int i = 0; i < n; i++) {
            out[i] = normPpf(m[i]);
        }
        return out;
    }

    /** Least-squares slope and intercept of y on x. */
    public static double[] linearFit(double[] x, double[] y) {
        double mx = mean(x);
        double my = mean(y);
        double sxy = 0;
        double sxx = 0;
        for (int i = 0; i < x.length; i++) {
            sxy += (x[i] - mx) * (y[i] - my);
            sxx += (x[i] - mx) * (x[i] - mx);
        }
        double slope = sxx > 0 ? sxy / sxx : Double.NaN;
        return new double[] {slope, my - slope * mx};
    }

    // ------------------------------------------------------------------ log space

    public static double logSumExp(double[] v) {
        double max = Double.NEGATIVE_INFINITY;
        for (double x : v) {
            if (x > max) {
                max = x;
            }
        }
        if (Double.isInfinite(max)) {
            return max;
        }
        double s = 0;
        for (double x : v) {
            s += Math.exp(x - max);
        }
        return max + Math.log(s);
    }

    /** A finite number for JSON (NaN and infinities become null). */
    public static Double finite(double v) {
        return Double.isFinite(v) ? v : null;
    }
}
