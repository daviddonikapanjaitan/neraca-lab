package com.neracalab.backend.quant.hmm.model;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Optional;

import com.neracalab.backend.quant.hmm.engine.PositionRule;
import com.neracalab.backend.quant.hmm.engine.RegimeMap;

/**
 * The HMM models of Quant &gt; HMM. Today both read climate data only (El Nino / La Nina, the Indian Ocean Dipole,
 * the Southern Oscillation, Indonesia's drought index) - the Java version of the research notebooks 9 and 10
 * ({@code jupyter_notebook/quant_idx/4_el_nino_markov_models}, {@code 5_el_nino_la_nina_markov_model_inverted}).
 * <p>
 * A new model (macro data, ...) is one more entry here: its features ({@code macro_series} codes), feature sets,
 * states, prior, map and strategies. Its features must be monthly series with a {@code release_date}.
 */
public final class HmmModels {

    private static final int[] SEEDS = {0, 1, 2, 3, 4, 5};
    private static final List<String> SPI3 = List.of("ID_SPI3_SUM_PALM", "ID_SPI3_KAL_PALM", "ID_SPI3_KAL_COAL",
            "ID_SPI3_JAVA_RICE");

    /** The climate features of notebooks 9 and 10. */
    private static final List<FeatureDef> CLIMATE = List.of(
            FeatureDef.series("roni", "RONI (El Nino index)", "degC", "GL_ENSO_RONI"),
            FeatureDef.change("droni3", "RONI 3-month change", "degC", "GL_ENSO_RONI", 3),
            FeatureDef.series("dmi", "IOD (DMI)", "degC", "GL_IOD_DMI"),
            FeatureDef.series("soi", "SOI", "index", "GL_SOI"),
            FeatureDef.mean("spi3", "SPI-3 drought, Indonesia (4 regions)", "SPI", SPI3));

    private static LinkedHashMap<String, List<String>> climateSets() {
        LinkedHashMap<String, List<String>> sets = new LinkedHashMap<>();
        sets.put("RONI", List.of("roni", "droni3"));
        sets.put("RONI+IOD", List.of("roni", "droni3", "dmi"));
        sets.put("RONI+IOD+SOI", List.of("roni", "droni3", "dmi", "soi"));
        sets.put("RONI+IOD+SPI3", List.of("roni", "droni3", "dmi", "spi3"));
        return sets;
    }

    private static final List<PositionRule> RULES = List.of(PositionRule.KEEP, PositionRule.HALF,
            PositionRule.SMA_VETO);

    public static final HmmModelDef ENSO = new HmmModelDef(
            "ENSO_HMM",
            "El Nino / La Nina HMM",
            "Climate regimes: La Nina-like = BUY, neutral = HOLD, El Nino-like = SELL",
            "A Gaussian hidden Markov model (diagonal covariance, 3 states, sticky transition prior 30, best of 6 "
                    + "random starts) fitted on climate data only: RONI (NOAA's El Nino index), its 3-month change and "
                    + "the Indian Ocean Dipole (DMI). It is re-fitted every quarter on the months published before "
                    + "the quarter, and each month's state is the filtered probability (forward algorithm: no "
                    + "look-ahead). States are ordered by their mean RONI. Fixed map: the La Nina-like state = BUY, "
                    + "the El Nino-like state = SELL (El Nino: drought, food inflation, a weaker rupiah, no rate cut), "
                    + "below 50% probability = HOLD. Learned map: in each training window the state with the best "
                    + "next-month return of the asset = BUY, the worst = SELL.",
            "Research notebook 9 (quant_idx/4_el_nino_markov_models/9-el-nino-hmm.ipynb), journal section 16, "
                    + "2026-11-23",
            "RESEARCH",
            "No robust edge on IHSG / LQ45: over 2016-2025 only 19% (IHSG) and 35% (LQ45) of the 144 variants beat "
                    + "buy-and-hold; El Nino months earned +0.4% a year against +7.9% for La Nina months, but the "
                    + "difference is not significant (t = -1.0). Not to be used as a buy / sell signal; the "
                    + "physical channel (plantation and coal stocks) is untested.",
            CLIMATE, climateSets(), "RONI+IOD", 3, 30.0, SEEDS, "roni",
            new String[] {"La Nina-like", "El Nino-like"},
            List.of(StrategyDef.buyAndHold(), StrategyDef.sma(),
                    StrategyDef.hmm("ENSO HMM fixed (HOLD keeps)", "#c0392b", RegimeMap.ORIGINAL, PositionRule.KEEP),
                    StrategyDef.hmm("ENSO HMM fixed (HOLD = 50%)", "#e67e22", RegimeMap.ORIGINAL, PositionRule.HALF),
                    StrategyDef.hmm("ENSO HMM learned (HOLD keeps)", "#2a78d6", RegimeMap.LEARNED, PositionRule.KEEP),
                    StrategyDef.hmm("SMA 200 + El Nino veto", "#1baf7a", RegimeMap.ORIGINAL, PositionRule.SMA_VETO)),
            List.of(2, 3, 4), List.of(10.0, 30.0), List.of(RegimeMap.ORIGINAL, RegimeMap.LEARNED), List.of(), RULES);

    public static final HmmModelDef ENSO_INVERTED = new HmmModelDef(
            "ENSO_HMM_INVERTED",
            "El Nino / La Nina HMM, inverted",
            "Climate regimes reversed: El Nino-like = BUY, La Nina-like = SELL",
            "The same model as the El Nino / La Nina HMM (RONI, its 3-month change and DMI; 3 states, sticky prior "
                    + "30, quarterly walk-forward, filtered probabilities) with the map reversed: the El Nino-like "
                    + "state = BUY, the La Nina-like state = SELL, below 50% probability = HOLD. The original map is "
                    + "shown beside it for comparison. The inversion was chosen after seeing notebook 9's results, so "
                    + "it is not a hypothesis fixed in advance.",
            "Research notebook 10 (quant_idx/5_el_nino_la_nina_markov_model_inverted/10-el-nino-hmm-inverted.ipynb), "
                    + "journal section 17, 2026-11-23",
            "REJECTED",
            "Rejected: over 2016-2025 0 of 72 IHSG variants and 1 of 72 LQ45 variants beat buy-and-hold (median -6.5 "
                    + "points a year on IHSG). It sold the 2020-2023 La Nina, IHSG's best stretch, and held March "
                    + "2020 (-16.8%).",
            CLIMATE, climateSets(), "RONI+IOD", 3, 30.0, SEEDS, "roni",
            new String[] {"La Nina-like", "El Nino-like"},
            List.of(StrategyDef.buyAndHold(), StrategyDef.sma(),
                    StrategyDef.hmm("Inverted HMM (HOLD keeps)", "#c0392b", RegimeMap.INVERTED, PositionRule.KEEP),
                    StrategyDef.hmm("Inverted HMM (HOLD = 50%)", "#e67e22", RegimeMap.INVERTED, PositionRule.HALF),
                    StrategyDef.hmm("SMA 200 + La Nina veto", "#1baf7a", RegimeMap.INVERTED, PositionRule.SMA_VETO),
                    StrategyDef.hmm("Original HMM (HOLD keeps)", "#2a78d6", RegimeMap.ORIGINAL, PositionRule.KEEP)),
            List.of(2, 3, 4), List.of(10.0, 30.0), List.of(RegimeMap.INVERTED), List.of(RegimeMap.ORIGINAL), RULES);

    public static final List<HmmModelDef> ALL = List.of(ENSO, ENSO_INVERTED);

    private HmmModels() {
    }

    public static Optional<HmmModelDef> byCode(String code) {
        return ALL.stream().filter(m -> m.code().equalsIgnoreCase(code)).findFirst();
    }
}
