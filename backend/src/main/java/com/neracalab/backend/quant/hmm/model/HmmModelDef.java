package com.neracalab.backend.quant.hmm.model;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.neracalab.backend.quant.hmm.engine.PositionRule;
import com.neracalab.backend.quant.hmm.engine.RegimeMap;

/**
 * One HMM model of Quant &gt; HMM: what it reads, how it is fitted, how its states become BUY / HOLD / SELL, the
 * strategies of its headline backtest and its robustness grid. Every parameter is fixed in advance (the research
 * notebook's), not searched on the test years; the grid is the robustness test, reported as a distribution.
 *
 * @param code            stable code, stored with every run ({@code ENSO_HMM})
 * @param name            shown on the page
 * @param summary         one line
 * @param description     what it is and how it decides
 * @param source          the research it reproduces (notebook, journal section)
 * @param status          RESEARCH or REJECTED (the research verdict; the app gives it no vote either way)
 * @param researchVerdict what the research found, in one paragraph
 * @param features        every feature the model or its variants read
 * @param featureSets     named feature sets; {@code headlineFeatureSet} is the model's own
 * @param k               states of the headline model
 * @param prior           sticky transition prior of the headline model
 * @param seeds           random starts of every fit (the best by log-likelihood is kept)
 * @param orderFeature    the feature whose state means order the states (state 0 = its lowest)
 * @param stateNames      a name for the lowest and the highest state ({@code La Nina-like}, {@code El Nino-like})
 * @param strategies      the headline backtest (benchmarks first)
 * @param gridKs          robustness: states
 * @param gridPriors      robustness: sticky priors
 * @param gridMaps        robustness: the model's own maps (the share of variants beating is counted over these)
 * @param comparisonMaps  robustness: maps shown for comparison only
 * @param gridRules       robustness: position rules
 */
public record HmmModelDef(String code, String name, String summary, String description, String source,
                          String status, String researchVerdict, List<FeatureDef> features,
                          LinkedHashMap<String, List<String>> featureSets, String headlineFeatureSet, int k,
                          double prior, int[] seeds, String orderFeature, String[] stateNames,
                          List<StrategyDef> strategies, List<Integer> gridKs, List<Double> gridPriors,
                          List<RegimeMap> gridMaps, List<RegimeMap> comparisonMaps, List<PositionRule> gridRules) {

    public FeatureDef feature(String key) {
        return features.stream().filter(f -> f.key().equals(key)).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("unknown feature " + key + " of " + code));
    }

    public List<String> headlineFeatures() {
        return featureSets.get(headlineFeatureSet);
    }

    /** Every map a run must compute: the strategies' and the grid's. */
    public List<RegimeMap> allMaps() {
        java.util.LinkedHashSet<RegimeMap> maps = new java.util.LinkedHashSet<>();
        strategies.stream().filter(s -> s.map() != null).forEach(s -> maps.add(s.map()));
        maps.addAll(gridMaps);
        maps.addAll(comparisonMaps);
        return List.copyOf(maps);
    }

    public int variantsPerAsset() {
        return featureSets.size() * gridKs.size() * gridPriors.size() * gridMaps.size() * gridRules.size();
    }

    /** The parameters shown in the model list. */
    public Map<String, Object> parameters() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("features", headlineFeatures());
        m.put("states", k);
        m.put("stickyPrior", prior);
        m.put("seeds", seeds.length);
        return m;
    }
}
