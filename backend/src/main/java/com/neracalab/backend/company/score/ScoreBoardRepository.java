package com.neracalab.backend.company.score;

import java.time.OffsetDateTime;
import java.util.Optional;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/**
 * The stored score boards of the company list ({@code company_score_board}, V1.0.66): the last Fundamental and Technical
 * board of an exchange, written only by the page's "Refresh scores" button, read by every visit (which computes
 * nothing).
 */
@Repository
public class ScoreBoardRepository {

    /** The board of the Fundamental (Score) column ({@link QuantScoreBoard}). */
    public static final String FUNDAMENTAL = "FUNDAMENTAL";
    /** The board of the Technical (Score) column ({@link TechnicalScoreBoard}). */
    public static final String TECHNICAL = "TECHNICAL";

    private final JdbcClient jdbc;

    public ScoreBoardRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /** Replaces the stored board of an exchange and kind. */
    public void save(String exchange, String kind, OffsetDateTime computedAt, long millis, int companies, int scored,
                     String boardJson, String refreshedBy) {
        jdbc.sql("""
                        INSERT INTO company_score_board (exchange, kind, computed_at, millis, companies, scored, board,
                                                         refreshed_by)
                        VALUES (:exchange, :kind, :computedAt, :millis, :companies, :scored, CAST(:board AS jsonb), :by)
                        ON CONFLICT (exchange, kind) DO UPDATE SET computed_at = EXCLUDED.computed_at,
                            millis = EXCLUDED.millis, companies = EXCLUDED.companies, scored = EXCLUDED.scored,
                            board = EXCLUDED.board, refreshed_by = EXCLUDED.refreshed_by""")
                .param("exchange", exchange)
                .param("kind", kind)
                .param("computedAt", computedAt)
                .param("millis", millis)
                .param("companies", companies)
                .param("scored", scored)
                .param("board", boardJson)
                .param("by", refreshedBy)
                .update();
    }

    /** The stored board (its JSON) of an exchange and kind; empty before the first refresh. */
    public Optional<String> board(String exchange, String kind) {
        return jdbc.sql("SELECT board::text FROM company_score_board WHERE exchange = :exchange AND kind = :kind")
                .param("exchange", exchange)
                .param("kind", kind)
                .query(String.class)
                .optional();
    }
}
