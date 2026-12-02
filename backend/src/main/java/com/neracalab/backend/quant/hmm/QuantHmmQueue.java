package com.neracalab.backend.quant.hmm;

import java.util.UUID;
import java.util.concurrent.LinkedBlockingQueue;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.SmartLifecycle;
import org.springframework.stereotype.Component;

import com.neracalab.backend.job.WorkerThreads;

/**
 * Quant &gt; HMM training runs, one at a time on one worker thread (a run already trains its robustness grid on
 * {@link QuantHmmPool}'s threads). The queue lives in memory: at start, runs left QUEUED or RUNNING by the previous
 * shutdown are marked FAILED (switched off in the tests, which share the live database:
 * {@code neracalab.jobs.recover-on-start=false}).
 */
@Component
public class QuantHmmQueue implements SmartLifecycle {

    private static final Logger log = LoggerFactory.getLogger(QuantHmmQueue.class);

    static final String INTERRUPTED = "Interrupted: the backend restarted before the run finished. Train it again "
            + "(stored fits are reused).";

    private final QuantHmmService service;
    private final QuantHmmRepository repository;
    private final boolean recoverOnStart;
    private final LinkedBlockingQueue<UUID> pending = new LinkedBlockingQueue<>();
    private final WorkerThreads worker;

    public QuantHmmQueue(QuantHmmService service, QuantHmmRepository repository,
                         @Value("${neracalab.jobs.recover-on-start:true}") boolean recoverOnStart) {
        this.service = service;
        this.repository = repository;
        this.recoverOnStart = recoverOnStart;
        this.worker = new WorkerThreads("quant-hmm", 1, this::work);
    }

    public void enqueue(UUID id) {
        pending.add(id);
    }

    public int pendingCount() {
        return pending.size();
    }

    private void work() {
        while (!Thread.currentThread().isInterrupted()) {
            UUID id;
            try {
                id = pending.take();
            } catch (InterruptedException e) {
                return;
            }
            try {
                service.process(id);
            } catch (RuntimeException e) {
                log.error("quant HMM run {} failed", id, e);
                try {
                    repository.fail(id, e.getMessage());
                } catch (RuntimeException f) {
                    log.error("quant HMM run {}: cannot record the failure", id, f);
                }
            }
        }
    }

    @Override
    public void start() {
        if (recoverOnStart) {
            int failed = repository.failActive(INTERRUPTED);
            if (failed > 0) {
                log.warn("{} quant HMM run(s) were still active from the previous run and are marked FAILED", failed);
            }
        }
        worker.start();
    }

    @Override
    public void stop() {
        worker.stop();
    }

    @Override
    public boolean isRunning() {
        return worker.isRunning();
    }
}
