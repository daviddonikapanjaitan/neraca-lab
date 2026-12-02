-- =====================================================================
-- Neraca Lab - Quant > HMM (instruction/INSTRUCTION.md): hidden Markov model regimes trained by the Java backend
--
--   quant_hmm_run   one training run: the model (HmmModels: ENSO_HMM, ENSO_HMM_INVERTED, ...), the asset traded
--                   (an index: IHSG / LQ45, or a stock of price_daily), its status, and the whole result the page
--                   shows (backtest, regimes, robustness, distributions, Q-Q, tail risk, today's standing, summary)
--   quant_hmm_fit   the trained HMMs, one per quarterly training window and setting. A fit depends only on its
--                   training data and settings (not on the asset), so later runs reuse it; the key is a SHA-256 of
--                   the settings and the exact standardised training data (new or revised data = a new key)
--
-- Research only: no score, screening or portfolio step reads these tables (no vote).
-- Executed on every application start by Spring SQL init, after V1.0.62. Every statement is idempotent.
-- =====================================================================

CREATE TABLE IF NOT EXISTS quant_hmm_run (
    run_id             UUID PRIMARY KEY,
    model_code         VARCHAR(40)  NOT NULL,
    asset_kind         VARCHAR(10)  NOT NULL CHECK (asset_kind IN ('INDEX', 'STOCK')),
    asset_code         VARCHAR(20)  NOT NULL,
    exchange           VARCHAR(20)  NOT NULL DEFAULT 'IDX',
    basis              VARCHAR(15)  NOT NULL CHECK (basis IN ('PRICE', 'TOTAL_RETURN')),
    robustness         BOOLEAN      NOT NULL DEFAULT TRUE,
    status             VARCHAR(12)  NOT NULL CHECK (status IN ('QUEUED', 'RUNNING', 'SUCCEEDED', 'FAILED')),
    stage              TEXT,
    error              TEXT,
    requested_by       BIGINT REFERENCES users (user_id) ON DELETE SET NULL,
    requested_by_name  VARCHAR(100),
    created_at         TIMESTAMPTZ  NOT NULL DEFAULT now(),
    started_at         TIMESTAMPTZ,
    finished_at        TIMESTAMPTZ,
    last_day           DATE,
    summary            JSONB,
    result             JSONB
);

CREATE INDEX IF NOT EXISTS ix_quant_hmm_run_created ON quant_hmm_run (created_at DESC);
CREATE INDEX IF NOT EXISTS ix_quant_hmm_run_model ON quant_hmm_run (model_code, created_at DESC);

COMMENT ON TABLE quant_hmm_run IS 'Quant > HMM: one training run of an HMM model on an asset (V1.0.65); research only, no vote in any score.';
COMMENT ON COLUMN quant_hmm_run.model_code IS 'The model of HmmModels (ENSO_HMM = notebook 9, ENSO_HMM_INVERTED = notebook 10).';
COMMENT ON COLUMN quant_hmm_run.asset_code IS 'IHSG or LQ45 (index_daily), or a ticker of price_daily.';
COMMENT ON COLUMN quant_hmm_run.basis IS 'PRICE: close; TOTAL_RETURN: adjusted close (dividends reinvested), stocks only.';
COMMENT ON COLUMN quant_hmm_run.robustness IS 'Whether the robustness grid (every feature set x states x prior x map x rule) was run.';
COMMENT ON COLUMN quant_hmm_run.summary IS 'The few figures of the run list: verdict, headline and benchmark CAGR, share of variants beating, regime now.';
COMMENT ON COLUMN quant_hmm_run.result IS 'Everything the page shows (HmmResult, version 1).';

CREATE TABLE IF NOT EXISTS quant_hmm_fit (
    fit_key         CHAR(64)         PRIMARY KEY,
    states          SMALLINT         NOT NULL,
    prior           DOUBLE PRECISION NOT NULL,
    train_months    INTEGER          NOT NULL,
    model           JSONB            NOT NULL,
    log_likelihood  DOUBLE PRECISION NOT NULL,
    seed            INTEGER          NOT NULL,
    iterations      INTEGER          NOT NULL,
    converged       BOOLEAN          NOT NULL,
    created_at      TIMESTAMPTZ      NOT NULL DEFAULT now()
);

COMMENT ON TABLE quant_hmm_fit IS 'Quant > HMM: trained Gaussian HMMs (diagonal covariance) by training window and setting, reused by later runs (V1.0.65). Safe to empty: fits are trained again.';
COMMENT ON COLUMN quant_hmm_fit.fit_key IS 'SHA-256 of the trainer version, states, prior, seeds, iterations, tolerance and the exact standardised training data.';
COMMENT ON COLUMN quant_hmm_fit.model IS 'start, trans, means, vars in standardised units, states in the trainer''s order (ordered by the run).';
