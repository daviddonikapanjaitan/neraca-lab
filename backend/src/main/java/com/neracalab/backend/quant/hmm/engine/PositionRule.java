package com.neracalab.backend.quant.hmm.engine;

/** How the daily regime becomes an exposure (0 = cash, 1 = fully invested). */
public enum PositionRule {
    /** BUY -> 100%, SELL -> cash, HOLD keeps the position (like the app's WAIT); starts in cash */
    KEEP("HOLD keeps"),
    /** BUY 100%, HOLD 50%, SELL (or no regime yet) cash */
    HALF("HOLD = 50%"),
    /** invested when the price is above its 200-day average and the regime is not SELL */
    SMA_VETO("SMA 200 + veto");

    private final String label;

    PositionRule(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }
}
