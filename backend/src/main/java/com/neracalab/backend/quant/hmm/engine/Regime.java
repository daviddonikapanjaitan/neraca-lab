package com.neracalab.backend.quant.hmm.engine;

/** The three regimes of an HMM strategy. */
public enum Regime {
    /** go to (or stay at) a full position */
    BUY,
    /** no new decision: by the position rule, keep the position or hold half */
    HOLD,
    /** go to (or stay in) cash */
    SELL
}
