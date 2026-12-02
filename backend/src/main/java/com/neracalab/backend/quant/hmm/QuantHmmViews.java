package com.neracalab.backend.quant.hmm;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import tools.jackson.databind.JsonNode;

/** Requests and answers of {@code /api/v1/quant/hmm}. */
public final class QuantHmmViews {

    private QuantHmmViews() {
    }

    /** One model of the list. */
    public record ModelView(String code, String name, String summary, String description, String source,
                            String status, String researchVerdict, String featureSet, List<String> features,
                            List<String> featureLabels, List<String> featureSeries, int states, double prior,
                            int seeds, List<String> maps, List<String> strategies, List<String> featureSets,
                            List<Integer> gridStates, List<Double> gridPriors, List<String> gridRules,
                            int variantsPerAsset, int runs, UUID lastRunId) {
    }

    /** An asset that can be traded: IHSG, LQ45 or a stock with stored prices. */
    public record AssetOption(String kind, String code, String name, String sector, LocalDate firstDate,
                              LocalDate lastDate, Integer days) {
    }

    /**
     * Train a model on an asset.
     *
     * @param model      a model code of the list
     * @param assetKind  INDEX or STOCK (optional: IHSG / LQ45 are indexes, anything else a stock)
     * @param asset      IHSG, LQ45 or a ticker
     * @param basis      PRICE or TOTAL_RETURN (stocks; default TOTAL_RETURN); an index is always PRICE
     * @param robustness run the robustness grid too (default true)
     */
    public record TrainRequest(@NotBlank @Size(max = 40) String model, @Size(max = 10) String assetKind,
                               @NotBlank @Size(max = 20) String asset, @Size(max = 15) String basis,
                               Boolean robustness) {
    }

    /** A run in the list (no result). */
    public record RunView(UUID runId, String model, String modelName, String assetKind, String asset, String basis,
                          boolean robustness, String status, String stage, String error, String requestedBy,
                          OffsetDateTime createdAt, OffsetDateTime startedAt, OffsetDateTime finishedAt,
                          LocalDate lastDay, Long durationSeconds, JsonNode summary) {
    }

    /** A run with its result (null until it succeeded). */
    public record RunDetail(RunView run, JsonNode result) {
    }

    public record RunList(List<RunView> runs, int queued, Map<String, Object> limits) {
    }
}
