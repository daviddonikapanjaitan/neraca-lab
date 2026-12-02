package com.neracalab.backend.quant.hmm;

import java.util.List;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.neracalab.backend.auth.AuthenticatedUser;
import com.neracalab.backend.auth.Permission;
import com.neracalab.backend.auth.RequiresPermission;
import com.neracalab.backend.quant.hmm.QuantHmmViews.AssetOption;
import com.neracalab.backend.quant.hmm.QuantHmmViews.ModelView;
import com.neracalab.backend.quant.hmm.QuantHmmViews.RunDetail;
import com.neracalab.backend.quant.hmm.QuantHmmViews.RunList;
import com.neracalab.backend.quant.hmm.QuantHmmViews.RunView;
import com.neracalab.backend.quant.hmm.QuantHmmViews.TrainRequest;

import jakarta.validation.Valid;

/**
 * Quant &gt; HMM (permission COMPANIES; the runs are shared research, every user sees them):
 * <ul>
 *   <li>{@code GET /api/v1/quant/hmm/models} - the HMM models (El Nino / La Nina, inverted, ...) with their
 *       settings, research verdict and runs</li>
 *   <li>{@code GET /api/v1/quant/hmm/assets?query=} - IHSG, LQ45 and the stocks with stored prices</li>
 *   <li>{@code POST /api/v1/quant/hmm/runs} - train a model on an asset ({@code {"model", "asset", "basis",
 *       "robustness"}}); 202 with the queued run</li>
 *   <li>{@code GET /api/v1/quant/hmm/runs?model=} - the latest runs</li>
 *   <li>{@code GET /api/v1/quant/hmm/runs/{id}} - one run and, once it succeeded, its result</li>
 *   <li>{@code DELETE /api/v1/quant/hmm/runs/{id}} - delete a finished run</li>
 * </ul>
 * Research only: no score, Screening or Portfolio &gt; Analysis step reads these runs.
 */
@RestController
@RequestMapping(path = "/api/v1/quant/hmm", produces = MediaType.APPLICATION_JSON_VALUE)
public class QuantHmmController {

    private final QuantHmmService service;
    private final QuantHmmQueue queue;

    public QuantHmmController(QuantHmmService service, QuantHmmQueue queue) {
        this.service = service;
        this.queue = queue;
    }

    @RequiresPermission(Permission.COMPANIES)
    @GetMapping("/models")
    public List<ModelView> models() {
        return service.models();
    }

    @RequiresPermission(Permission.COMPANIES)
    @GetMapping("/assets")
    public List<AssetOption> assets(@RequestParam(name = "query", required = false) String query) {
        return service.assets(query);
    }

    @RequiresPermission(Permission.COMPANIES)
    @PostMapping(path = "/runs", consumes = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.ACCEPTED)
    public RunView train(@Valid @RequestBody TrainRequest request, AuthenticatedUser user) {
        RunView run = service.create(request, user);
        queue.enqueue(run.runId());
        return run;
    }

    @RequiresPermission(Permission.COMPANIES)
    @GetMapping("/runs")
    public RunList runs(@RequestParam(name = "model", required = false) String model) {
        return service.runs(model);
    }

    @RequiresPermission(Permission.COMPANIES)
    @GetMapping("/runs/{id}")
    public RunDetail run(@PathVariable("id") UUID id) {
        return service.run(id);
    }

    @RequiresPermission(Permission.COMPANIES)
    @DeleteMapping("/runs/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable("id") UUID id) {
        service.delete(id);
    }
}
