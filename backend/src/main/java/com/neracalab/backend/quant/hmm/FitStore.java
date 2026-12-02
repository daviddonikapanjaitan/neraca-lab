package com.neracalab.backend.quant.hmm;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicLong;

import com.neracalab.backend.quant.hmm.engine.HmmTrainer;
import com.neracalab.backend.quant.hmm.engine.WalkForward;

/**
 * Stored HMM fits. A fit depends only on its training data and its settings, not on the asset traded, so a quarter's
 * fit is trained once and reused by every later run (another stock, the same stock again). The key is a SHA-256 of
 * the settings and the exact standardised training data: new or revised data gives a new key, never a stale fit.
 */
public interface FitStore {

    Optional<HmmTrainer.Fit> find(String key);

    void save(String key, HmmTrainer.Fit fit, int k, double prior, int trainMonths);

    /** Bumped when the trainer changes in a way that changes its fits. */
    int TRAINER_VERSION = 1;

    static String key(int k, double prior, int[] seeds, double[][] standardised) {
        try {
            MessageDigest sha = MessageDigest.getInstance("SHA-256");
            String head = "quant-hmm-fit|v" + TRAINER_VERSION + "|diag|k=" + k + "|prior=" + prior + "|seeds="
                    + java.util.Arrays.toString(seeds) + "|iter=" + HmmTrainer.MAX_ITERATIONS + "|tol="
                    + HmmTrainer.TOL + "|n=" + standardised.length + "|f=" + standardised[0].length;
            sha.update(head.getBytes(StandardCharsets.UTF_8));
            ByteBuffer buf = ByteBuffer.allocate(8 * standardised[0].length);
            for (double[] row : standardised) {
                buf.clear();
                for (double v : row) {
                    buf.putDouble(v);
                }
                sha.update(buf.array());
            }
            return HexFormat.of().formatHex(sha.digest());
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    /** A {@link WalkForward.Trainer} that answers from the store and saves what it trains. */
    static WalkForward.Trainer cached(FitStore store, int k, double prior, int[] seeds, AtomicLong trained,
                                      AtomicLong reused) {
        return (refit, z) -> {
            String key = key(k, prior, seeds, z);
            Optional<HmmTrainer.Fit> hit = store.find(key);
            if (hit.isPresent()) {
                reused.incrementAndGet();
                return hit.get();
            }
            HmmTrainer.Fit fit = HmmTrainer.fit(z, k, prior, seeds);
            store.save(key, fit, k, prior, z.length);
            trained.incrementAndGet();
            return fit;
        };
    }

    /** No storage: every fit is trained (tests). */
    FitStore NONE = new FitStore() {
        @Override
        public Optional<HmmTrainer.Fit> find(String key) {
            return Optional.empty();
        }

        @Override
        public void save(String key, HmmTrainer.Fit fit, int k, double prior, int trainMonths) {
        }
    };
}
