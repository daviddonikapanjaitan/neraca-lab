package com.neracalab.backend.quant.hmm.model;

import com.neracalab.backend.quant.hmm.engine.PositionRule;
import com.neracalab.backend.quant.hmm.engine.RegimeMap;

/**
 * A strategy of a model's headline backtest: a benchmark or an HMM rule.
 *
 * @param key   stable key ({@code bh}, {@code sma}, {@code fixed_keep} ...)
 * @param name  shown on the page
 * @param color the line colour of its charts (the notebooks' colours)
 * @param kind  BUY_AND_HOLD, SMA (index above its SMA 200) or HMM
 * @param map   HMM only
 * @param rule  HMM only
 */
public record StrategyDef(String key, String name, String color, Kind kind, RegimeMap map, PositionRule rule) {

    public enum Kind {
        BUY_AND_HOLD,
        SMA,
        HMM
    }

    public static StrategyDef buyAndHold() {
        return new StrategyDef("bh", "Buy & hold", "#222222", Kind.BUY_AND_HOLD, null, null);
    }

    public static StrategyDef sma() {
        return new StrategyDef("sma", "SMA 200", "#8a8a8a", Kind.SMA, null, null);
    }

    public static StrategyDef hmm(String name, String color, RegimeMap map, PositionRule rule) {
        return new StrategyDef(map.key() + "_" + rule.name().toLowerCase(), name, color, Kind.HMM, map, rule);
    }

    public boolean benchmark() {
        return kind != Kind.HMM;
    }
}
