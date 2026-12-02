package com.neracalab.backend.quant.hmm;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.atomic.AtomicInteger;

import org.springframework.beans.factory.DisposableBean;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * The threads that train the robustness grid's model configurations side by side
 * ({@code neracalab.quant.hmm.threads}; default: the processors less one, at most 4). Low priority daemon threads:
 * a training run must not slow the web requests or the ingestion.
 */
@Component
public class QuantHmmPool implements DisposableBean {

    private final ExecutorService executor;
    private final int threads;

    public QuantHmmPool(@Value("${neracalab.quant.hmm.threads:0}") int configured) {
        int cpus = Runtime.getRuntime().availableProcessors();
        this.threads = configured > 0 ? configured : Math.max(1, Math.min(4, cpus - 1));
        AtomicInteger n = new AtomicInteger();
        ThreadFactory factory = r -> {
            Thread t = new Thread(r, "quant-hmm-fit-" + n.incrementAndGet());
            t.setDaemon(true);
            t.setPriority(Thread.MIN_PRIORITY);
            return t;
        };
        this.executor = Executors.newFixedThreadPool(threads, factory);
    }

    public ExecutorService executor() {
        return executor;
    }

    public int threads() {
        return threads;
    }

    @Override
    public void destroy() {
        executor.shutdownNow();
    }
}
