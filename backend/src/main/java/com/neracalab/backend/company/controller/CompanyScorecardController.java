package com.neracalab.backend.company.controller;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.neracalab.backend.auth.AuthenticatedUser;
import com.neracalab.backend.auth.Permission;
import com.neracalab.backend.auth.RequiresPermission;
import com.neracalab.backend.company.CompanyService.CompanyNotFoundException;
import com.neracalab.backend.company.Exchange.UnsupportedExchangeException;
import com.neracalab.backend.company.Tickers.InvalidTickerException;
import com.neracalab.backend.company.score.QuantScoreBoard;
import com.neracalab.backend.company.score.TechnicalScoreBoard;
import com.neracalab.backend.company.score.ScorecardService;
import com.neracalab.backend.company.score.ScorecardService.Scorecards;

/**
 * The Quant Score (permission COMPANIES; preset rules on the stored data, no model call, nothing stored):
 * <ul>
 *   <li>{@code GET /api/v1/companies/{exchange}/{ticker}/scorecards} - the Quant Score tab of a company: the six
 *       fundamental agents' scorecards</li>
 *   <li>{@code GET /api/v1/companies/quant-scores?exchange=IDX} - the overall score of every company of the exchange
 *       (the sortable column of the company list; {@link QuantScoreBoard}): the board stored by the last refresh,
 *       nothing computed (before the first refresh: {@code computedAt} null, no scores)</li>
 *   <li>{@code POST /api/v1/companies/quant-scores/refresh?exchange=IDX} - computes it again and stores it (the
 *       list's "Refresh scores" button; a few seconds)</li>
 *   <li>{@code GET /api/v1/companies/technical-scores?exchange=IDX} - the overall Technical Score of every company of
 *       the exchange (the company list's Technical (Score) column; {@link TechnicalScoreBoard}): stored, as above</li>
 *   <li>{@code POST /api/v1/companies/technical-scores/refresh?exchange=IDX} - computes it again and stores it
 *       (15 - 40 seconds)</li>
 * </ul>
 */
@RestController
@RequestMapping(path = "/api/v1/companies", produces = MediaType.APPLICATION_JSON_VALUE)
public class CompanyScorecardController {

    private final ScorecardService service;
    private final QuantScoreBoard board;
    private final TechnicalScoreBoard technicalBoard;

    public CompanyScorecardController(ScorecardService service, QuantScoreBoard board,
                                      TechnicalScoreBoard technicalBoard) {
        this.service = service;
        this.board = board;
        this.technicalBoard = technicalBoard;
    }

    @RequiresPermission(Permission.COMPANIES)
    @GetMapping("/quant-scores")
    public QuantScoreBoard.Board quantScores(@RequestParam(name = "exchange", defaultValue = "IDX") String exchange) {
        return board.stored(exchange);
    }

    @RequiresPermission(Permission.COMPANIES)
    @PostMapping("/quant-scores/refresh")
    public QuantScoreBoard.Board refreshQuantScores(
            @RequestParam(name = "exchange", defaultValue = "IDX") String exchange, AuthenticatedUser user) {
        return board.refresh(exchange, user.username());
    }

    @RequiresPermission(Permission.COMPANIES)
    @GetMapping("/technical-scores")
    public TechnicalScoreBoard.Board technicalScores(
            @RequestParam(name = "exchange", defaultValue = "IDX") String exchange) {
        return technicalBoard.stored(exchange);
    }

    @RequiresPermission(Permission.COMPANIES)
    @PostMapping("/technical-scores/refresh")
    public TechnicalScoreBoard.Board refreshTechnicalScores(
            @RequestParam(name = "exchange", defaultValue = "IDX") String exchange, AuthenticatedUser user) {
        return technicalBoard.refresh(exchange, user.username());
    }

    @RequiresPermission(Permission.COMPANIES)
    @GetMapping("/{exchange}/{ticker}/scorecards")
    public Scorecards scorecards(@PathVariable("exchange") String exchange, @PathVariable("ticker") String ticker) {
        return service.scorecards(exchange, ticker);
    }

    @ExceptionHandler(UnsupportedExchangeException.class)
    ProblemDetail unsupportedExchange(UnsupportedExchangeException e) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, e.getMessage());
        problem.setTitle("Unsupported exchange");
        problem.setProperty("supportedExchanges", e.supported());
        return problem;
    }

    @ExceptionHandler(InvalidTickerException.class)
    ProblemDetail invalidTicker(InvalidTickerException e) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, e.getMessage());
        problem.setTitle("Invalid ticker");
        return problem;
    }

    @ExceptionHandler(CompanyNotFoundException.class)
    ProblemDetail notFound(CompanyNotFoundException e) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, e.getMessage());
        problem.setTitle("Company not found");
        return problem;
    }
}
