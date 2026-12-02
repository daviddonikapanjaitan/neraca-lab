package com.neracalab.backend.quant.hmm;

import java.sql.Types;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.YearMonth;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.NavigableMap;
import java.util.Optional;
import java.util.TreeMap;
import java.util.UUID;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import com.neracalab.backend.quant.hmm.engine.GaussianHmm;
import com.neracalab.backend.quant.hmm.engine.HmmTrainer;
import com.neracalab.backend.quant.hmm.model.FeatureBuilder.Obs;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Reads and writes of Quant &gt; HMM: the climate / macro observations a model reads ({@code macro_series}, first
 * release of each month), the runs ({@code quant_hmm_run}) and the stored fits ({@code quant_hmm_fit}).
 */
@Repository
public class QuantHmmRepository implements FitStore {

    /** A run without its result (the list, the queue). */
    public record RunRow(UUID runId, String modelCode, String assetKind, String assetCode, String exchange,
                         String basis, boolean robustness, String status, String stage, String error,
                         String requestedBy, OffsetDateTime createdAt, OffsetDateTime startedAt,
                         OffsetDateTime finishedAt, LocalDate lastDay, JsonNode summary) {
    }

    private record StoredModel(double[] start, double[][] trans, double[][] means, double[][] vars) {
    }

    private static final String RUN_COLUMNS = """
            run_id, model_code, asset_kind, asset_code, exchange, basis, robustness, status, stage, error,
            requested_by_name, created_at, started_at, finished_at, last_day, summary::text AS summary""";

    private final JdbcClient jdbc;
    private final JsonMapper json;

    public QuantHmmRepository(JdbcClient jdbc, JsonMapper json) {
        this.jdbc = jdbc;
        this.json = json;
    }

    // ------------------------------------------------------------------ inputs

    /**
     * The monthly observations of the given series, keyed by month: the first release of each month (the lowest
     * revision; only the latest vintage is stored today) and the day it was published.
     */
    public Map<String, NavigableMap<YearMonth, Obs>> observations(Collection<String> codes) {
        Map<String, NavigableMap<YearMonth, Obs>> out = new HashMap<>();
        for (String c : codes) {
            out.put(c, new TreeMap<>());
        }
        jdbc.sql("""
                        SELECT DISTINCT ON (series_code, period_end) series_code, period_end, release_date, value
                        FROM macro_series
                        WHERE series_code IN (:codes) AND value IS NOT NULL AND period_end IS NOT NULL
                        ORDER BY series_code, period_end, revision""")
                .param("codes", List.copyOf(codes))
                .query(rs -> {
                    LocalDate periodEnd = rs.getObject("period_end", LocalDate.class);
                    LocalDate released = rs.getObject("release_date", LocalDate.class);
                    out.get(rs.getString("series_code")).put(YearMonth.from(periodEnd),
                            new Obs(rs.getBigDecimal("value").doubleValue(), released == null ? periodEnd : released));
                });
        return out;
    }

    // ------------------------------------------------------------------ runs

    public void insertRun(UUID id, String model, String assetKind, String assetCode, String basis, boolean robustness,
                          Long userId, String username) {
        jdbc.sql("""
                        INSERT INTO quant_hmm_run (run_id, model_code, asset_kind, asset_code, basis, robustness, status,
                            stage, requested_by, requested_by_name)
                        VALUES (:id, :model, :kind, :code, :basis, :robust, 'QUEUED', 'Waiting in the queue', :user, :name)""")
                .param("id", id).param("model", model).param("kind", assetKind).param("code", assetCode)
                .param("basis", basis).param("robust", robustness).param("user", userId, Types.BIGINT)
                .param("name", username, Types.VARCHAR)
                .update();
    }

    /** Marks a queued run RUNNING; false when it is no longer queued (deleted meanwhile). */
    public boolean start(UUID id) {
        return jdbc.sql("""
                        UPDATE quant_hmm_run SET status = 'RUNNING', started_at = now(), stage = 'Loading the data'
                        WHERE run_id = :id AND status = 'QUEUED'""")
                .param("id", id).update() == 1;
    }

    public void stage(UUID id, String stage) {
        jdbc.sql("UPDATE quant_hmm_run SET stage = :stage WHERE run_id = :id AND status = 'RUNNING'")
                .param("id", id).param("stage", stage).update();
    }

    public void succeed(UUID id, LocalDate lastDay, Object summary, HmmResult result) {
        jdbc.sql("""
                        UPDATE quant_hmm_run SET status = 'SUCCEEDED', stage = 'Done', finished_at = now(),
                            last_day = :last, summary = CAST(:summary AS jsonb), result = CAST(:result AS jsonb)
                        WHERE run_id = :id""")
                .param("id", id).param("last", lastDay).param("summary", json.writeValueAsString(summary))
                .param("result", json.writeValueAsString(result))
                .update();
    }

    public void fail(UUID id, String error) {
        jdbc.sql("""
                        UPDATE quant_hmm_run SET status = 'FAILED', stage = 'Failed', finished_at = now(), error = :error
                        WHERE run_id = :id""")
                .param("id", id).param("error", error == null ? "failed" : error.length() > 2000
                        ? error.substring(0, 2000) : error)
                .update();
    }

    /** Fails every run left QUEUED or RUNNING by the previous shutdown (the queue lives in memory). */
    public int failActive(String message) {
        return jdbc.sql("""
                        UPDATE quant_hmm_run SET status = 'FAILED', stage = 'Failed', finished_at = now(), error = :msg
                        WHERE status IN ('QUEUED', 'RUNNING')""")
                .param("msg", message).update();
    }

    public List<RunRow> runs(String modelCode, int limit) {
        return jdbc.sql("SELECT " + RUN_COLUMNS + " FROM quant_hmm_run"
                        + (modelCode == null ? "" : " WHERE model_code = :model")
                        + " ORDER BY created_at DESC LIMIT :limit")
                .params(modelCode == null ? Map.of("limit", limit) : Map.of("model", modelCode, "limit", limit))
                .query((rs, i) -> runRow(rs))
                .list();
    }

    public Optional<RunRow> run(UUID id) {
        return jdbc.sql("SELECT " + RUN_COLUMNS + " FROM quant_hmm_run WHERE run_id = :id")
                .param("id", id).query((rs, i) -> runRow(rs)).optional();
    }

    /** The stored result (null before the run succeeded). */
    public Optional<JsonNode> result(UUID id) {
        return jdbc.sql("SELECT result::text FROM quant_hmm_run WHERE run_id = :id AND result IS NOT NULL")
                .param("id", id).query(String.class).optional().map(json::readTree);
    }

    public boolean delete(UUID id) {
        return jdbc.sql("DELETE FROM quant_hmm_run WHERE run_id = :id AND status NOT IN ('QUEUED', 'RUNNING')")
                .param("id", id).update() == 1;
    }

    /** Runs per model and the latest finished one: model code -> [count, latest run id]. */
    public Map<String, Object[]> runCounts() {
        Map<String, Object[]> out = new HashMap<>();
        jdbc.sql("""
                        SELECT model_code, count(*) AS n,
                               (array_agg(run_id ORDER BY created_at DESC) FILTER (WHERE status = 'SUCCEEDED'))[1] AS last
                        FROM quant_hmm_run GROUP BY model_code""")
                .query(rs -> {
                    out.put(rs.getString("model_code"), new Object[] {rs.getInt("n"), rs.getObject("last", UUID.class)});
                });
        return out;
    }

    private RunRow runRow(java.sql.ResultSet rs) throws java.sql.SQLException {
        String summary = rs.getString("summary");
        return new RunRow(rs.getObject("run_id", UUID.class), rs.getString("model_code"), rs.getString("asset_kind"),
                rs.getString("asset_code"), rs.getString("exchange"), rs.getString("basis"),
                rs.getBoolean("robustness"), rs.getString("status"), rs.getString("stage"), rs.getString("error"),
                rs.getString("requested_by_name"), rs.getObject("created_at", OffsetDateTime.class),
                rs.getObject("started_at", OffsetDateTime.class), rs.getObject("finished_at", OffsetDateTime.class),
                rs.getObject("last_day", LocalDate.class), summary == null ? null : json.readTree(summary));
    }

    // ------------------------------------------------------------------ stored fits

    @Override
    public Optional<HmmTrainer.Fit> find(String key) {
        return jdbc.sql("""
                        SELECT model::text AS model, log_likelihood, seed, iterations, converged
                        FROM quant_hmm_fit WHERE fit_key = :key""")
                .param("key", key)
                .query((rs, i) -> {
                    StoredModel m = json.readValue(rs.getString("model"), StoredModel.class);
                    return new HmmTrainer.Fit(new GaussianHmm(m.start(), m.trans(), m.means(), m.vars()),
                            rs.getDouble("log_likelihood"), rs.getInt("seed"), rs.getInt("iterations"),
                            rs.getBoolean("converged"), 0, 0);
                })
                .optional();
    }

    @Override
    public void save(String key, HmmTrainer.Fit fit, int k, double prior, int trainMonths) {
        GaussianHmm m = fit.model();
        jdbc.sql("""
                        INSERT INTO quant_hmm_fit (fit_key, states, prior, train_months, model, log_likelihood, seed,
                            iterations, converged)
                        VALUES (:key, :k, :prior, :n, CAST(:model AS jsonb), :ll, :seed, :iter, :conv)
                        ON CONFLICT (fit_key) DO NOTHING""")
                .param("key", key).param("k", k).param("prior", prior).param("n", trainMonths)
                .param("model", json.writeValueAsString(new StoredModel(m.start(), m.trans(), m.means(), m.vars())))
                .param("ll", fit.logLikelihood()).param("seed", fit.seed()).param("iter", fit.iterations())
                .param("conv", fit.converged())
                .update();
    }
}
