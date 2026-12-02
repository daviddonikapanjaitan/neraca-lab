package com.neracalab.backend.quant.hmm.engine;

import java.util.Arrays;

/**
 * How the HMM's states become BUY / HOLD / SELL. The states arrive ordered by the model's ordering feature (for the
 * climate models the mean RONI: state 0 the most La Nina-like, state k-1 the most El Nino-like).
 */
public enum RegimeMap {
    /** fixed in advance: the lowest state BUY, the highest SELL, the others HOLD (notebook 9: La Nina = BUY) */
    ORIGINAL("fixed", "Fixed map"),
    /** the reverse: the lowest state SELL, the highest BUY (notebook 10: El Nino = BUY) */
    INVERTED("inverted", "Inverted map"),
    /**
     * learned in each training window: the state with the best weighted next-month return of the asset = BUY, the
     * worst = SELL (only returns that ended before the refit)
     */
    LEARNED("learned", "Learned map");

    private final String key;
    private final String label;

    RegimeMap(String key, String label) {
        this.key = key;
        this.label = label;
    }

    public String key() {
        return key;
    }

    public String label() {
        return label;
    }

    /** The fixed labels of k ordered states (ORIGINAL or INVERTED). */
    public Regime[] fixedLabels(int k) {
        if (k < 2) {
            throw new IllegalArgumentException("need at least 2 states, got " + k);
        }
        if (this == LEARNED) {
            throw new IllegalStateException("the learned map has no fixed labels");
        }
        Regime[] out = new Regime[k];
        Arrays.fill(out, Regime.HOLD);
        out[0] = this == ORIGINAL ? Regime.BUY : Regime.SELL;
        out[k - 1] = this == ORIGINAL ? Regime.SELL : Regime.BUY;
        return out;
    }

    /** Index of the largest probability (the first on a tie, like numpy's argmax). */
    public static int mostLikely(double[] probs) {
        int best = 0;
        for (int s = 1; s < probs.length; s++) {
            if (probs[s] > probs[best]) {
                best = s;
            }
        }
        return best;
    }
}
