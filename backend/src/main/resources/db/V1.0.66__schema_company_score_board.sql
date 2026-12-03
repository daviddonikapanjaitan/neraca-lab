-- =====================================================================
-- Neraca Lab - the score columns of the company list (Companies): Fundamental (Score) and Technical (Score)
--
--   company_score_board   the last computed board of an exchange, one row per kind: FUNDAMENTAL (QuantScoreBoard,
--                         the six fundamental agents) and TECHNICAL (TechnicalScoreBoard, the four technical agents).
--                         Written only by the page's "Refresh scores" button (POST .../quant-scores/refresh and
--                         .../technical-scores/refresh); a visit of the page reads it and computes nothing.
--                         board = the whole JSON the page shows (QuantScoreBoard.Board / TechnicalScoreBoard.Board).
--
-- Executed on every application start by Spring SQL init, after V1.0.65. Every statement is idempotent.
-- =====================================================================

CREATE TABLE IF NOT EXISTS company_score_board (
    exchange      VARCHAR(20)  NOT NULL,
    kind          VARCHAR(12)  NOT NULL CHECK (kind IN ('FUNDAMENTAL', 'TECHNICAL')),
    computed_at   TIMESTAMPTZ  NOT NULL,
    millis        BIGINT       NOT NULL,
    companies     INTEGER      NOT NULL,
    scored        INTEGER      NOT NULL,
    board         JSONB        NOT NULL,
    refreshed_by  VARCHAR(100),
    PRIMARY KEY (exchange, kind)
);
