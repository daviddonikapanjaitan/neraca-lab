package com.neracalab.backend.quant.hmm.engine;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;

/**
 * Positions and returns, as the notebooks' {@code tech_rules} helpers: an exposure decided at the close of day t is
 * held on t+1; 0.25% per unit of exposure traded; cash earns 0%.
 */
public final class Backtest {

    public static final double COST = 0.0025;
    public static final int SMA_DAYS = 200;
    public static final int TRADING_DAYS = 252;

    /**
     * Daily results over the test window (index 0 = the first test day).
     *
     * @param dates the test days
     * @param net   the strategy's return after costs
     * @param held  the exposure held that day
     * @param trade the exposure traded at the start of that day
     */
    public record Returns(List<LocalDate> dates, double[] net, double[] held, double[] trade) {

        public int size() {
            return net.length;
        }

        /** The days in [from, to] (to null = the end). */
        public Returns slice(LocalDate from, LocalDate to) {
            int a = 0;
            while (a < dates.size() && dates.get(a).isBefore(from)) {
                a++;
            }
            int b = a;
            while (b < dates.size() && (to == null || !dates.get(b).isAfter(to))) {
                b++;
            }
            return new Returns(dates.subList(a, b), java.util.Arrays.copyOfRange(net, a, b),
                    java.util.Arrays.copyOfRange(held, a, b), java.util.Arrays.copyOfRange(trade, a, b));
        }
    }

    /** CAGR, volatility, Sharpe, max drawdown, Calmar, exposure, trades and growth of 1 over a span. */
    public record Stats(double cagr, double vol, double sharpe, double maxDd, double calmar, double exposure,
                        int trades, double growth) {
    }

    private Backtest() {
    }

    // ------------------------------------------------------------------ positions

    /** HOLD keeps: 1 after a BUY until a SELL (a null regime changes nothing); starts in cash. */
    public static double[] holdKeeps(Regime[] regime) {
        double[] out = new double[regime.length];
        double pos = 0;
        for (int d = 0; d < regime.length; d++) {
            if (pos == 0 && regime[d] == Regime.BUY) {
                pos = 1;
            } else if (pos == 1 && regime[d] == Regime.SELL) {
                pos = 0;
            }
            out[d] = pos;
        }
        return out;
    }

    /** HOLD = 50%: BUY 1, HOLD 0.5, SELL or no regime yet 0. */
    public static double[] holdHalf(Regime[] regime) {
        double[] out = new double[regime.length];
        for (int d = 0; d < regime.length; d++) {
            out[d] = regime[d] == Regime.BUY ? 1.0 : regime[d] == Regime.HOLD ? 0.5 : 0.0;
        }
        return out;
    }

    /** SMA 200 + veto: above the SMA and the regime is not SELL (no regime yet = no veto). */
    public static double[] smaVeto(Regime[] regime, boolean[] aboveSma) {
        double[] out = new double[regime.length];
        for (int d = 0; d < regime.length; d++) {
            out[d] = aboveSma[d] && regime[d] != Regime.SELL ? 1.0 : 0.0;
        }
        return out;
    }

    public static double[] exposure(Regime[] regime, PositionRule rule, boolean[] aboveSma) {
        return switch (rule) {
            case KEEP -> holdKeeps(regime);
            case HALF -> holdHalf(regime);
            case SMA_VETO -> smaVeto(regime, aboveSma);
        };
    }

    /** close > its simple average of {@code n} days, false while fewer than n closes exist (pandas rolling). */
    public static boolean[] aboveSma(double[] close, int n) {
        boolean[] out = new boolean[close.length];
        double sum = 0;
        for (int d = 0; d < close.length; d++) {
            sum += close[d];
            if (d >= n) {
                sum -= close[d - n];
            }
            if (d >= n - 1) {
                out[d] = close[d] > sum / n;
            }
        }
        return out;
    }

    /** The simple moving average of {@code n} days, NaN while fewer than n closes exist. */
    public static double[] sma(double[] close, int n) {
        double[] out = new double[close.length];
        double sum = 0;
        for (int d = 0; d < close.length; d++) {
            sum += close[d];
            if (d >= n) {
                sum -= close[d - n];
            }
            out[d] = d >= n - 1 ? sum / n : Double.NaN;
        }
        return out;
    }

    public static double[] ones(int n) {
        double[] out = new double[n];
        java.util.Arrays.fill(out, 1.0);
        return out;
    }

    public static double[] toDouble(boolean[] b) {
        double[] out = new double[b.length];
        for (int i = 0; i < b.length; i++) {
            out[i] = b[i] ? 1 : 0;
        }
        return out;
    }

    // ------------------------------------------------------------------ returns

    /**
     * Net returns over the test window (from {@code testStart}): held = the signal of the previous trading day (0
     * before the first), return = close / previous close - 1 (0 on the asset's first day), cost on the change of
     * exposure (the first test day pays for its whole exposure).
     */
    public static Returns netReturns(PriceSeries px, double[] signal, LocalDate testStart) {
        int start = px.firstOnOrAfter(testStart);
        int n = px.size() - start;
        double[] net = new double[n];
        double[] held = new double[n];
        double[] trade = new double[n];
        for (int i = 0; i < n; i++) {
            int d = start + i;
            held[i] = d > 0 ? signal[d - 1] : 0;
            double r = d > 0 ? px.close()[d] / px.close()[d - 1] - 1 : 0;
            trade[i] = i == 0 ? Math.abs(held[i]) : Math.abs(held[i] - held[i - 1]);
            net[i] = held[i] * r - trade[i] * COST;
        }
        return new Returns(px.dates().subList(start, px.size()), net, held, trade);
    }

    public static double cagr(double[] net) {
        if (net.length == 0) {
            return Double.NaN;
        }
        double g = 1;
        for (double r : net) {
            g *= 1 + r;
        }
        return Math.pow(g, (double) TRADING_DAYS / net.length) - 1;
    }

    public static double maxDd(double[] net) {
        double eq = 1;
        double peak = 1;
        double dd = 0;
        for (double r : net) {
            eq *= 1 + r;
            peak = Math.max(peak, eq);
            dd = Math.min(dd, eq / peak - 1);
        }
        return dd;
    }

    public static double[] equity(double[] net) {
        double[] out = new double[net.length];
        double eq = 1;
        for (int i = 0; i < net.length; i++) {
            eq *= 1 + net[i];
            out[i] = eq;
        }
        return out;
    }

    public static double sharpe(double[] net) {
        double sd = Num.std(net);
        return sd > 0 ? Num.mean(net) / sd * Math.sqrt(TRADING_DAYS) : Double.NaN;
    }

    public static Stats stats(Returns r) {
        double g = cagr(r.net());
        double dd = maxDd(r.net());
        double sd = Num.std(r.net());
        int trades = 0;
        for (double t : r.trade()) {
            if (t > 1e-9) {
                trades++;
            }
        }
        double[] eq = equity(r.net());
        return new Stats(g, sd * Math.sqrt(TRADING_DAYS), sharpe(r.net()), dd, dd < 0 ? g / Math.abs(dd) : Double.NaN,
                Num.mean(r.held()), trades, eq.length == 0 ? Double.NaN : eq[eq.length - 1]);
    }

    /** A month's compounded return. */
    public record MonthReturn(YearMonth month, double value) {
    }

    /**
     * Compounded calendar-month returns (pandas {@code resample("ME").prod() - 1}): every month from the first to the
     * last day, a month without a trading day = 0.
     */
    public static List<MonthReturn> monthly(Returns r) {
        List<MonthReturn> out = new ArrayList<>();
        if (r.size() == 0) {
            return out;
        }
        YearMonth first = YearMonth.from(r.dates().get(0));
        YearMonth last = YearMonth.from(r.dates().get(r.size() - 1));
        int i = 0;
        for (YearMonth m = first; !m.isAfter(last); m = m.plusMonths(1)) {
            double g = 1;
            while (i < r.size() && YearMonth.from(r.dates().get(i)).equals(m)) {
                g *= 1 + r.net()[i];
                i++;
            }
            out.add(new MonthReturn(m, g - 1));
        }
        return out;
    }
}
