# Neraca Lab

Application for analyzing financial statements using LLM, with an AI stock screener that ranks
IDX stocks through the eyes of Warren Buffett, Charlie Munger, Peter Lynch, Philip Fisher,
Keith Gill (Roaring Kitty) and a Risk agent, and an in-depth AI analysis of one stock from its
stored filings, documents and news.

- Backend using: Spring Boot 4 (Java 21) + PostgreSQL 17 with pgvector + Redis 7 + Spring AI 2.0 (OpenRouter)
- Frontend using: Next.js 16 (React 19, TypeScript) + shadcn/ui with the shadcn-fintech theme + Tailwind CSS 4

Assistant developer: Claude Code (Opus 5.5 LLM Model)

## Quick start: full stack in Docker

One script builds and starts everything (postgres, redis, backend, frontend) in Docker, waits
until it is ready and opens <http://localhost:3000>. Only Docker is required (Docker Desktop on
Windows / macOS, Docker Engine with the Compose plugin 2.20+ on Linux); no Java or Node.js.

| OS      | Start                                            | Stop                                            |
|---------|--------------------------------------------------|-------------------------------------------------|
| Windows | `scripts\start-windows.bat` (or double-click it) | `scripts\stop-windows.bat` (or double-click it) |
| macOS   | `./scripts/start-mac.sh`                         | `./scripts/stop-mac.sh`                         |
| Linux   | `./scripts/start-linux.sh`                       | `./scripts/stop-linux.sh`                       |

Stopping removes the containers but keeps the database data; it does nothing (and does not start
Docker) when nothing is running. The start scripts also take `restart`, `status`,
`logs [frontend|backend|postgres|redis]` and `help`.
The first start downloads images and builds both apps (several minutes); later starts take seconds.
The AI upload, the AI screening and the AI analysis need `backend/.env` with `OPENAI_API_KEY` (OpenRouter; copy
`backend/.env.example`), the screening's news search also `TAVILY_API_KEY`; the rest works without them. Options, ports and troubleshooting:
[`docs/v1_docs/DOCKER_DOCS.md`](docs/v1_docs/DOCKER_DOCS.md).

**Log in** at <http://localhost:3000> with the root user **`admin` / `admin`** (created at the first
start), then change its password in Admin Center > User Management.

| Service  | URL / port                                         |
|----------|----------------------------------------------------|
| frontend | <http://localhost:3000>                            |
| backend  | <http://localhost:8080> (e.g. `/api/v1/health`)    |
| postgres | localhost:5432 (db/user/password `neracalab`)      |
| redis    | localhost:6379 (password `neracalab`)              |

## Documentation

| Document                                                    | Content                                                                   |
|-------------------------------------------------------------|---------------------------------------------------------------------------|
| [`DOCKER_DOCS.md`](docs/v1_docs/DOCKER_DOCS.md)             | start / stop scripts, containers, compose files, options, troubleshooting |
| [`FRONTEND_DOCS.md`](docs/v1_docs/FRONTEND_DOCS.md)         | web app: pages, tabs, data flow, formatting, structure                    |
| [`COMPANY_API_DOCS.md`](docs/v1_docs/COMPANY_API_DOCS.md)   | exchange and company APIs: parameters, every response field, errors       |
| [`COMPANY_PROFILE_DOCS.md`](docs/v1_docs/COMPANY_PROFILE_DOCS.md) | IDX company profiles (listing date, board, IDX-IC sector) and their upload, the Profile tab's dividends (yield, payout ratio), the Fundamental (Score) tab (formerly Quant Score: six rule-based agent scorecards) and the sortable Fundamental (Score) column of the company list |
| [`PORTFOLIO_DOCS.md`](docs/v1_docs/PORTFOLIO_DOCS.md)       | Portfolio › Position: your stocks with the Fundamentals (the columns of the Position sheet), metrics, allocation by sector; intraday prices of the held stocks every 5 minutes during the IDX session; Portfolio › Performance (the years, the 17:00 WIB daily snapshot, the chart vs IHSG / LQ45); Portfolio › Analysis (AI recommendations: fundamental then technical steps, DeepSeek agents, Opus synthesis, 33% limits, half-Kelly); API, tables, tests |
| [`QUANT_DOCS.md`](docs/v1_docs/QUANT_DOCS.md)               | Quant › HMM: hidden Markov model regimes trained by the Java backend (the El Niño / La Niña models of research notebooks 9 and 10, parity proven), the model list, training on IHSG / LQ45 / any stock, backtest, robustness, distribution, Q-Q and tail-risk plots, model summary; API, tables, tests (research only, no vote) |
| [`AI_INGESTION_DOCS.md`](docs/v1_docs/AI_INGESTION_DOCS.md) | AI upload endpoint: agent design, tools, workbook mapping, tests          |
| [`PRICE_INGESTION_DOCS.md`](docs/v1_docs/PRICE_INGESTION_DOCS.md) | daily price ingestion: endpoints, providers, polite crawling, settings |
| [`INGESTION_JOBS_DOCS.md`](docs/v1_docs/INGESTION_JOBS_DOCS.md) | async ingestion: stored uploads (checksum), job progress, list and download APIs |
| [`SCREENING_DOCS.md`](docs/v1_docs/SCREENING_DOCS.md)       | AI stock screening: daily ETL, Stage 1, agents (tool calling, ReAct, Reflection, Reflexion), cost, report, PDF |
| [`ANALYSIS_DOCS.md`](docs/v1_docs/ANALYSIS_DOCS.md)         | AI analysis of one stock: company data, research agent over its documents (RAG), agents, cost, report, PDF |
| [`AUTH_DOCS.md`](docs/v1_docs/AUTH_DOCS.md)                 | login, users, roles, permissions, profile: rules, APIs, root user, sessions |
| [`RAG_DOCS.md`](docs/v1_docs/RAG_DOCS.md)                   | RAG vector store (pgvector): PDF and news ingestion of the companies, macro PDFs of a country, chunking, embeddings, search API |
| [`REGISTRATION_DOCS.md`](docs/v1_docs/REGISTRATION_DOCS.md) | Companies › Registration: monthly registration reports (LBRE) uploaded as Registration PDFs, the directors' and commissioners' shares month by month, buy / sell, API, tests |
| [`OWNERSHIP_DOCS.md`](docs/v1_docs/OWNERSHIP_DOCS.md)       | Companies › Ownership (>=5%): KSEI's daily lists of the shareholders of more than 5% uploaded on Ingestion › Excel Documents (RAG), buys / sells / crossings of 5% day by day, accounts, aliases, the vector store and the AI analysis, API, tests |
| [`OWNERSHIP_ONE_PERCENT_DOCS.md`](docs/v1_docs/OWNERSHIP_ONE_PERCENT_DOCS.md) | Companies › Ownership (>=1%): KSEI's monthly lists of the shareholders of more than 1%, investor types, the same investor listed twice, totals that do not add up, matching month to month (same name, renamed, moved block), out-of-order months, the vector store and the AI analysis, API, tests |
| [`DB_SCHEMA_DOCS.md`](docs/v1_docs/DB_SCHEMA_DOCS.md)       | database: every table, column, constraint and view, loading data          |
| [`TECHNICAL_DOCS.md`](docs/v1_docs/TECHNICAL_DOCS.md)       | technical analysis: Companies › Technicals page, indicator engine (ta4j), IDX tick sizes and ARA / ARB, APIs, refresh, tests; the Technical (Score) tab and the company list's Technical (Score) column (section 10) |
| [`MACRO_DOCS.md`](docs/v1_docs/MACRO_DOCS.md)               | macro data (Ingestion › Macro): series and sources (FRED, Bank Indonesia, CNBC, CFTC), point in time, signals and the liquidity / risk regimes; the Macro › Outlook and Macro › Data pages |
| [`MACRO_ANALYSIS_DOCS.md`](docs/v1_docs/MACRO_ANALYSIS_DOCS.md) | AI macro analysis (Macro › AI Analysis): research agent over the stored macro data, commodities, Forex, indexes and the macro documents (RAG), the Tudor Jones / Druckenmiller / Soros / Dalio agents, investability 0 - 100, cost, report, PDF |
| [`DEV_CONTEXT_DOCS.md`](docs/v1_docs/DEV_CONTEXT_DOCS.md)   | development context of Claude Code (`dev_context`, RAG): issues, data gaps of tickers, fixes, decisions and procedures saved and searched by meaning and keywords, API `/api/v1/dev-context` |
| [`TECHNICAL_SCREENING_DOCS.md`](docs/v1_docs/TECHNICAL_SCREENING_DOCS.md) | AI technical screening (Screening › Technicals (All) / (Selected)): the price history of every listing, Stage 1 rules, the Gill / Murphy / Tudor Jones / Druckenmiller agents, Reflection, trade plans (buy, sell, stop loss), synthesis, cost, API, tables |
| [`indicator-snapshot.md`](docs/indicator-snapshot.md)       | the versioned IndicatorSnapshot JSON (schemaVersion 3, technical only) the technical screening agents read |
| [`macro.md`](macro.md)                                      | requirements of the macro data (Druckenmiller, Tudor Jones) and how they were implemented |
| [`commodities.md`](commodities.md)                          | which further commodities matter for screening IDX stocks (nickel, copper, tin, HBA, ...): insight, not built yet |

## Project structure

```text
neraca_lab/
├── docker-compose.yaml          full stack: includes backend/docker-compose.yaml + frontend
├── scripts/                     start-* and stop-* for Windows (.bat), macOS and Linux (.sh)
├── backend/                     Spring Boot application
│   ├── Dockerfile
│   ├── docker-compose.yaml      postgres + redis + backend
│   ├── postgres/Dockerfile      postgres:17-alpine + pgvector (RAG vector store)
│   ├── .env.example             template for backend/.env (AI key; .env is git-ignored)
│   └── src/main/
│       ├── java/.../company/    company list / detail APIs, exchange and ticker codes
│       ├── java/.../ingestion/  AI upload endpoint: xlsx reader, mapper, agent, tools, repository,
│       │                        stored files (checksum), background upload queue
│       ├── java/.../price/      daily price ingestion: queue, providers, valuation refresh
│       ├── java/.../portfolio/  Portfolio › Position: positions, cash, the Fundamentals columns, allocation;
│       │                        intraday/ (Yahoo 5-minute prices of the held stocks, IDX session, schedule);
│       │                        performance/ (Performance: the years, the 17:00 WIB daily snapshot, chart vs IHSG / LQ45);
│       │                        analysis/ (Analysis: fundamental then technical steps, DeepSeek agents, Opus synthesis, 33% limits)
│       ├── java/.../quant/hmm/  Quant › HMM: HMM models (HmmModels), the Java trainer (hmmlearn EM, numpy RandomState,
│       │                        scikit-learn k-means), walk-forward, regimes, backtest, robustness, distributions; queue, API
│       ├── java/.../technical/  technical analysis: indicator engine (ta4j + custom), IDX rules, macro signals,
│       │                        preset summaries, APIs, refresh
│       ├── java/.../market/     Forex pairs and commodities: catalog, ingestion (Yahoo, World Bank), bad-print cleaning
│       ├── java/.../macro/      macro data: catalog, sources (FRED, Bank Indonesia, SEKI, CNBC, CFTC, Yahoo), queue, API;
│       │                        outlook/ (the Macro page's rules, commodities board), analysis/ (AI macro analysis:
│       │                        research agent, macro agents, reflection, Reflexion, synthesis, queue, PDF)
│       ├── java/.../crawl/      the polite HTTP client of the crawlers (one request per host, 2 s apart)
│       ├── java/.../job/        ingestion job progress (ingestion_job): list / detail / file download APIs
│       ├── java/.../auth/       login, sessions, access check of every API, root user bootstrap
│       ├── java/.../user/       user management, role management, profile (avatar)
│       ├── java/.../screening/  AI stock screening: data/ (Yahoo ETL), quant/ (Stage 1), news/
│       │                        (crawlers, Tavily), agent/ (research, investor agents, reflection,
│       │                        Reflexion, synthesis), report/ (PDF), queue, service, controller
│       ├── java/.../rag/        RAG vector store: PDF text, chunker, embeddings, news collector,
│       │                        pgvector repository, queue, controller
│       ├── java/.../registration/ monthly registration reports: PDF words by position, parser, repository,
│       │                        controller (Companies › Registration)
│       ├── java/.../ownership/  KSEI daily lists of the shareholders of more than 5%: parser, repository, digest,
│       │                        ingestion service and queue, controller (Companies › Ownership (>=5%));
│       │                        onepercent/: the monthly lists of more than 1% (parser, matcher, repository,
│       │                        digest, ingestion service; controller of Companies › Ownership (>=1%))
│       ├── java/.../analysis/   AI analysis of one stock: fact sheet, insider ownership, research agent and its
│       │                        tools (RAG search, statements), synthesis, report/ (PDF), queue, service, controller
│       └── resources/
│           ├── application.yaml
│           └── db/              SQL scripts (no Flyway)
│               ├── V1.0.1__schema.sql
│               ├── V1.0.2__schema_market_valuation.sql
│               ├── V1.0.3__views.sql
│               ├── V1.0.7__schema_ingestion.sql   (schema script, runs after V1.0.3)
│               ├── V1.0.8__schema_auth.sql        (schema script: users, roles, sessions)
│               ├── V1.0.9__schema_ingestion_created_by.sql   (who started an ingestion job)
│               ├── V1.0.10__schema_screening.sql  (AI screening: universe, snapshots, news, runs, usage)
│               ├── V1.0.11__schema_fx.sql         (fx_rate_daily: ECB rates for listings quoted in another currency)
│               ├── V1.0.14__schema_rag.sql        (RAG vector store: rag_document, rag_chunk; needs pgvector)
│               ├── V1.0.15__schema_analysis.sql   (AI analysis of one stock: analysis_run, analysis_agent_score)
│               ├── V1.0.16__schema_syirkah.sql    (banks: balance_sheet.temporary_syirkah_funds)
│               ├── V1.0.17__schema_screening_selection.sql (screening of selected stocks: screening_run.tickers)
│               ├── V1.0.18__schema_ingestion_error.sql (error log of the .xlsx ingestion API: ingestion_error)
│               ├── V1.0.19__schema_ingestion_cost.sql  (model cost of the .xlsx ingestion: llm_usage.job_id)
│               ├── V1.0.20__schema_screening_currency.sql (fundamental_snapshot.financial_currency: USD reporters)
│               ├── V1.0.23__schema_technical.sql  (technical analysis: IHSG, events, macro, snapshots, chart settings)
│               ├── V1.0.25__schema_markets_macro.sql (Forex / commodity bars, macro catalog, release dates)
│               ├── V1.0.27__schema_macro_analysis.sql (AI macro analysis: runs, agent scores, lessons, llm_usage)
│               ├── V1.0.28__schema_rag_macro.sql  (macro documents of a country in the RAG vector store)
│               ├── V1.0.29__schema_registration.sql (company PDF types; registration_report, registration_insider)
│               ├── V1.0.32__schema_registration_holders.sql (registration_holder; shares by type of holder)
│               ├── V1.0.33__schema_ownership.sql  (ownership_report, ownership_holder, ownership_account, v_ownership_movement)
│               ├── V1.0.34__schema_ownership_one_percent.sql  (ownership_one_report, ownership_one_holder, v_ownership_one_movement)
│               ├── V1.0.4__data_HRTA_financials.sql
│               ├── V1.0.5__data_HRTA_market.sql
│               ├── V1.0.12__data_SMDR_shares.sql  (SMDR share counts from public sources, 2023 stock split)
│               ├── V1.0.13__data_BNGA_shares.sql  (BNGA audited share counts from its annual reports)
│               ├── V1.0.21__data_RAJA_shares.sql  (RAJA share counts and its 1:5 stock split of 2026-07-16)
│               ├── V1.0.22__data_TUGU_shares.sql  (TUGU's 1:2 stock split of 2023-05-24, no filing restates it)
│               ├── V1.0.24__data_BACH_shares.sql  (BACH share count after its IPO of 2026-07-08)
│               ├── V1.0.31__data_BNBR_shares.sql  (BNBR share counts: five par-value series, the 2024 placement, the 2026 rights issue)
│               ├── V1.0.35__data_ENRG_shares.sql  (ENRG share counts: its USD filings give none, the June 2026 placement)
│               ├── V1.0.36__schema_valuation_ebitda_basis.sql  (valuation_snapshot.ebitda_basis)
│               ├── V1.0.37__data_RANS_shares.sql  (RANS share counts before and after its IPO of 2026-07-10)
│               ├── V1.0.38__data_ABDA_expenses.sql  (ABDA FY2021 / FY2022 G&A its FY2022 filing tags as interest)
│               ├── V1.0.39__data_ACRO_AGAR_AISA_shares.sql  (share counts their filings and Yahoo Finance do not give)
│               ├── V1.0.41__data_ALKA_AMAN_AREA_ATAP_BATR_shares.sql  (share counts from KSEI and the listing records)
│               ├── V1.0.42__data_BBHI_shares.sql  (the 2025-06-30 count its annualized H1 EPS halved)
│               ├── V1.0.43__data_BMBL_BOAT_shares.sql  (share counts from the share capital, KSEI and the listing records)
│               ├── V1.0.44__data_MSIN_RMKE_SMGA_WIFI_INET_PACK_shares.sql  (wrong par values, RMKE's split, share issues)
│               ├── V1.0.45__data_KOIN_HILL_shares.sql  (KOIN, HILL, FLMC counts from share capital and KSEI)
│               ├── V1.0.47__data_VIVA_balance.sql  (VIVA FY2022 liabilities / NCI filed a thousand times too small)
│               ├── V1.0.48__data_KSEI_share_capital_shares.sql  (23 companies' counts from share capital / par and KSEI)
│               ├── V1.0.49__data_MKTR_NAYZ_VICO_WAPO_shares.sql  (counts stored at par Rp 1 corrected)
│               ├── V1.0.50__data_PBSA_MORA_WGSH_PRDL_shares.sql  (PBSA split 1:2, 2026 share issues)
│               ├── V1.0.51__data_SOUL_shares.sql  (SOUL IPO of 2023-01-06)
│               ├── V1.0.55__data_MKNT_shares.sql  (MKNT PMTHMETD of 2026-09-30)
│               ├── V1.0.56__data_HILL_split.sql  (HILL split 1:5 of 2025-03-14)
│               ├── V1.0.57__data_ELTY_shares.sql  (ELTY two par series)
│               ├── V1.0.58__data_CMNP_shares.sql  (CMNP counts of 2025 - 2026)
│               ├── V1.0.64__data_KSEI_registry_shares.sql  (16 counts: KSEI's registry and a second record)
│               ├── V1.0.62__schema_macro_weather.sql  (weather sources; macro_analysis_agent_score.climate)
│               ├── V1.0.63__data_macro_weather.sql  (24 weather series: global GL_*, Indonesia ID_*)
│               ├── V1.0.40__schema_dev_context.sql  (dev_context: the development context of Claude Code, with embeddings)
│               ├── V1.0.46__schema_rag_xbrl.sql  (source type XBRL: the uploaded IDX XBRL workbooks in the RAG vector store)
│               ├── V1.0.6__data_metrics_valuation.sql
│               └── V1.0.26__data_markets_macro.sql (catalog: 35 instruments, 25 macro series)
├── frontend/                    Next.js web app (login, companies, screening, ingestion, admin center, profile)
│   ├── Dockerfile               standalone Next.js server (node server.js)
│   ├── .env.example             template for frontend/.env.local (NERACA_API_URL)
│   └── src/                     app/ (pages, api/ route handlers), components/ (ui = shadcn-fintech), lib/ (API client)
├── data/                        local only, not in the repository (.gitignore): see "Where to get the data for ingestion"
├── data/IDX_XBRL/<TICKER>/      source data per company: xlsx/ (IDX XBRL filings), pdf/, price/
├── data/IDX_OWNERSHIP/<TICKER>/ monthly registration reports of securities holders (registrasi_<ticker>_<bulan>.pdf)
├── data/ICMD/                   Indonesian Capital Market Directory PDFs, 2010 .. 2019 (reference, not ingested)
├── data/macro/<country>/        macro PDFs of a country (indonesia/: Bank Indonesia, Ministry of Finance) for the macro upload
│   ├── xlsx/                    IDX XBRL financial statements (FinancialStatement-<period>-<TICKER>.xlsx)
│   ├── pdf/                     the same filings as PDF (upload them on Ingestion > PDF Documents (RAG))
│   └── price/                   daily prices (<TICKER>.JK_daily_yahoo.csv)
│                                HRTA: xlsx, pdf and prices, loaded as seed data on every start;
│                                HRTA 2022 .. 2024 annual, INDF (2022 .. 2026-II), GGRM (2022, 2024, 2025, 2026-II)
│                                INDY (2022 .. 2025 annual, 2026-II)
│                                SMDR (2022 .. 2025 annual, 2026-II, Infrastructure Industry taxonomy)
│                                BNGA, BMRI (2022 .. 2025 annual, 2026-II) and BTPN (2022 .. 2025 annual), banks:
│                                Financial and Sharia Industry taxonomy
│                                ASGR, SIMP and CEKA (2022 .. 2025 annual, 2026-II; quirks: full amounts under "In Million",
│                                EPS filed in millions, revenue not tagged, one amount reported twice, a product in two
│                                revenue slots, a cash flow section without activity)
│                                MYOR, PTSN (2022 .. 2025 annual, 2026-II) and NCKL (2023 .. 2025 annual, 2026-II)
│                                CMRY, CPIN (2022 .. 2025 annual, 2026-II)
│                                BRIS (2022 .. 2025 annual, 2026-II; sharia bank, syirkah share filed negative)
│                                STAA (2022 .. 2025 annual), PWON (2022 .. 2025 annual, 2026-II; cash flow cash
│                                includes deposits) and CBDK (2024, 2025 annual, 2026-II; Property and Real Estate
│                                Industry taxonomy)
│                                NSSS (2022 .. 2025 annual, 2026-II; profit or loss by nature: stored by the
│                                full-text extraction, share counts from Yahoo Finance checked against its EPS)
│                                AUTO, DKFT, DMAS, IMPC, PTBA, RAJA, SMSM, WIIM (2022 .. 2025 annual, 2026-II),
│                                MSIN (the same; profit or loss by nature, 1322000) and MSTI (2023, 2025 annual,
│                                2026-II) - RAJA: share counts and its 1:5 split of 2026-07-16 from V1.0.21
│                                (NCKL FY2024: EPS one decimal place off, see AI_INGESTION_DOCS)
│                                TUGU (2022 .. 2025 annual, 2026-II; insurer, Insurance Industry taxonomy 6xxxxxx,
│                                decided by the full-text extraction; 2:1 split of 2023-05-24 from V1.0.22),
│                                MOLI (the same years; EPS filed in other units per filing), CNMA (2023 .. 2025
│                                annual, 2026-II; balance sheet by order of liquidity)
│                                BBYB, BTPS, NOBU (banks), MARK, NRCA, GOTO (also pdf/) (2022 .. 2025 annual,
│                                2026-II), BLES (2024, 2025 annual, 2026-II), DWGL (2022, 2024, 2025 annual, 2026-II)
│                                ACES, ASSA, BIRD, BJTM (bank), EKAD, ERAA, MPMX, MTDL, OMED, WINS, TPIA (USD) and WIFI
│                                (2022 .. 2025 annual, 2026-II; WIFI: a financing total without its dividends, amounts
│                                entered twice, a 3 rupiah slip), DCII and UNVR (the same, also pdf/), BREN (2023 ..
│                                2025 annual, 2026-II, also pdf/), DATA, DGWG, ERAL (2024, 2025 annual, 2026-II), BACH
│                                (2026-II only: listed 2026-07-08, IPO share count from V1.0.24, no TTM yet)
│                                BEST, BUKA, MAIN, NICL, PRDA, SMRA (2022 .. 2025 annual, 2026-II); BKSL (the same;
│                                its 2024-Tahunan file is a ratio-analysis export, not XBRL: refused, FY2024 comes
│                                from FY2025's comparative; shares of several par values, counts from Yahoo Finance);
│                                DSSA (USD; splits 1:10 of 2024-07-18 and 1:25 of 2026-04-09 from Yahoo Finance);
│                                CUAN (USD from FY2024; 2023-Tahunan is in IDR and refused, FY2023 comes from
│                                FY2024's USD comparative, no FY2022; split 1:10 of 2025-07-15)
│                                BAJA (also pdf/), KRAS (USD; also pdf/), BULL (USD), GJTL, GMFI (USD), JKON, PNLF (insurer,
│                                decided by the full-text extraction), RISE (Property Industry taxonomy), SMBR
│                                (2022 .. 2025 annual, 2026-II), DOOH, INET (2023 .. 2025 annual, 2026-II), FORE
│                                (2025 annual, 2026-II); BBCA's pdf/ (2022 .. 2025 annual, 2026-II)
│                                ADMR, ADRO, AKRA, AMRT, ASII, BBTN (bank), BRMS (USD; EPS filed per 1,000 shares),
│                                UNTR, TLKM (P&L by nature, no gross profit) and TRUK (the last two also pdf/) (2022 ..
│                                2025 annual, 2026-II), AMMN (2023 .. 2025 annual, 2026-II), AADI (2024, 2025 annual,
│                                2026-II), ARTO (sharia bank; 2022, 2025 annual, 2026-II - its 2024 file and TRUK's
│                                2024 xlsx were broken downloads and are not committed)
│                                BRPT, ENRG, ESSA, HRUM, INCO, INKP (USD), BSDE, CTRA (Property and Real Estate
│                                Industry taxonomy), BUVA (P&L by nature, gross profit from its cost of sales note), DEWA, EMTK, HEAL and EXCL
│                                (Infrastructure Industry taxonomy, P&L by nature; FY2023 tags its revenue only in
│                                the breakdown) (2022 .. 2025 annual, 2026-II), COIN, EMAS (USD) (2025 annual, 2026-II)
│                                BUMI, ITMG (FY2023 full amounts under 'In Thousand'), MDKA, MEDC, PGAS (2026-I),
│                                PGEO (USD; PGEO P&L by nature up to FY2024), ISAT (Infrastructure Industry taxonomy,
│                                P&L by nature, no gross profit), KLBF, MAPI, SCMA (2022 .. 2025 annual, 2026-II),
│                                MBMA (USD; 2023 .. 2025 annual, 2026-II) - MDKA's and PGAS's 2024 xlsx are Excel
│                                lock files (165 bytes), not workbooks, and are not committed
│                                ABMM (USD; also pdf/), BJBR (bank), BWPT, IRSX, KETR (Infrastructure Industry
│                                taxonomy), LPPF (FY2023 leaves rows off the face of its balance sheet), MNCN (P&L by
│                                nature, gross profit from its cost of sales note from FY2025), RMKE (2022 .. 2025 annual, 2026-II - RMKE's 2024 xlsx is an
│                                Excel lock file and is not committed), CYBR (2023 .. 2025 annual, 2026-II), RANS
│                                (2026-II); GGRM's pdf/ (2022 .. 2025 annual, 2026-II)
│                                xlsx: load them with the upload (Ingestion page)
└── docs/v1_docs/                DOCKER_DOCS.md, FRONTEND_DOCS.md, COMPANY_API_DOCS.md,
                                 AI_INGESTION_DOCS.md, PRICE_INGESTION_DOCS.md,
                                 INGESTION_JOBS_DOCS.md, AUTH_DOCS.md, DB_SCHEMA_DOCS.md,
                                 SCREENING_DOCS.md, ANALYSIS_DOCS.md, RAG_DOCS.md, TECHNICAL_DOCS.md
                                 (see Documentation); docs/indicator-snapshot.md
```

## Running the backend only

Requires Docker. Uses the same containers and database as the full stack (compose project
`backend`), so start one or the other. While the full stack runs, stop it with the stop script:
`docker compose down` here only knows postgres, redis and backend, not the frontend.

```bash
cd backend
docker compose up -d --build     # start postgres, redis and backend
docker compose logs -f backend   # follow logs
docker compose down              # stop (add -v to also delete the database volume: all data)
```

| Service  | Port | Default credentials          |
|----------|------|------------------------------|
| backend  | 8080 | -                            |
| postgres | 5432 | db/user/password `neracalab` |
| redis    | 6379 | password `neracalab`         |

Configuration lives in `backend/.env` (copy `backend/.env.example`). It holds the AI settings
(`OPENAI_API_KEY`, `OPENAI_BASE_URL`, `OPENAI_MODEL`) and optional overrides (`DB_NAME`,
`DB_USERNAME`, `DB_PASSWORD`, `REDIS_PASSWORD`, `JAVA_OPTS`). The file is ignored by git and docker;
never commit keys. Use real passwords outside local development. The AI upload sends `OPENAI_MODEL` with every
request (Spring AI 2.0 otherwise substitutes its default `gpt-5-mini`, which earlier versions of the
upload did); each job's `metrics.models` shows the model OpenRouter answered with.

**OpenCode Go.** With `OPENCODE_GO_API_KEY` set, the models listed in `OPENCODE_GO_MODELS` (OpenRouter id =
OpenCode Go id) are called through OpenCode Go, a monthly subscription, instead of OpenRouter
(`OpenCodeGoRouting`): by default DeepSeek V4.1 Flash (`deepseek-v4.1-flash`) and Claude Haiku 5.5
(`claude-haiku-5-5`, the full-text extraction). Every other model (Claude Opus of the screening synthesis) and the
RAG embeddings stay on OpenRouter. A routed request leaves out OpenRouter's own fields (`provider`, `usage`), turns
`"reasoning": {"enabled": false}` into DeepSeek's `"thinking": {"type": "disabled"}` and a reasoning effort into
`reasoning_effort`, and carries the `x-opencode-session` header OpenCode Go requires. Go reports a cost of 0, so
`llm_usage` records 0 for its calls. OpenCode Go serves its DeepSeek models only to a workspace whose Privacy
settings allow Global regions ("This Go model requires Global regions"); until then route only Haiku:
`OPENCODE_GO_MODELS=anthropic/claude-haiku-5.5=claude-haiku-5-5`. Empty key: every call goes to OpenRouter. Only the
OpenRouter client (`OpenAiChatModel`) is routed: a test's scripted or mocked `ChatModel` keeps its calls.

To run the backend from the IDE instead, start only the infrastructure with
`docker compose up -d postgres redis` (in `backend/`); `application.yaml` defaults to `localhost`.
The IDE backend uses port 8080, so stop the full stack (or the backend container) first.

## Login, users, roles and permissions

Every page and API needs a login (username and password); only `POST /api/v1/auth/login`,
`POST /api/v1/auth/logout` and `GET /api/v1/health` are public. A user has one or more roles, a
role has one or more permissions, and the backend checks them on every API request:

| Permission  | Opens                                                                    |
|-------------|--------------------------------------------------------------------------|
| `ADMIN`     | Admin Center (User Management, Role Management) and `/api/v1/admin/**`   |
| `INGESTION` | Ingestion pages, upload / price / RAG / job APIs (and the company list)  |
| `COMPANIES` | Companies, Portfolio and Macro pages and their APIs (each user sees only their own portfolio) |
| `SCREENING` | Screening pages (Fundamental (All), Fundamental (Selected), Technicals (All), Technicals (Selected), Analysis): runs, analyses, reports, PDF export |

The root user `admin` (initial password `admin`, dummy profile data) has the built-in
Administrator role with every permission; it cannot be deleted, deactivated or lose that role.
Usernames and emails are unique. On the profile page (avatar in the sidebar footer) users change
only their picture, address, phone and date of birth.

```bash
TOKEN=$(curl -s -H "Content-Type: application/json" -d '{"username":"admin","password":"admin"}' \
        http://localhost:8080/api/v1/auth/login | python -c "import sys,json;print(json.load(sys.stdin)['token'])")
AUTH="Authorization: Bearer $TOKEN"     # used by the examples below
```

Details: [`docs/v1_docs/AUTH_DOCS.md`](docs/v1_docs/AUTH_DOCS.md).

## Where to get the data for ingestion

`data/` is not in the repository (`.gitignore`). Download the files to ingest from the Indonesia
Stock Exchange (IDX) website, put them under `data/` as in [Project structure](#project-structure),
and upload them on the Ingestion page (or with the APIs below):

| Source (idx.co.id)                                                                                                       | What to download                                                                                         | Put it in                                  | Upload it with                                                                  |
|--------------------------------------------------------------------------------------------------------------------------|----------------------------------------------------------------------------------------------------------|--------------------------------------------|---------------------------------------------------------------------------------|
| [Laporan Keuangan dan Tahunan](https://www.idx.co.id/id/perusahaan-tercatat/laporan-keuangan-dan-tahunan)               | financial statements of a listed company: the XBRL workbook (`FinancialStatement-<period>-<TICKER>.xlsx`) and the PDF | `data/IDX_XBRL/<TICKER>/xlsx/`, `pdf/`     | xlsx: `POST /api/v1/financial-statements/upload`; PDF: `POST /api/v1/rag/pdf`    |
| [Keterbukaan Informasi](https://www.idx.co.id/id/perusahaan-tercatat/keterbukaan-informasi)                             | information disclosures of listed companies (company announcements and reports filed with IDX)           | `data/IDX_OWNERSHIP/<TICKER>/` (registration reports) | registration reports: `POST /api/v1/rag/pdf` with `documentType=REGISTRATION` |
| [Data Kepemilikan Saham](https://www.idx.co.id/id/perusahaan-tercatat/data-kepemilikan-saham/)                           | share ownership data of listed companies                                                                 | `data/IDX_OWNERSHIP/<TICKER>/`             | registration reports: `POST /api/v1/rag/pdf` with `documentType=REGISTRATION` |
| [Pengumuman](https://www.idx.co.id/id/berita/pengumuman/) (KSEI: Kepemilikan Efek Diatas 5%)                              | KSEI's daily list of the shareholders of more than 5% of every listed company, by investor (`peng-<date>-<no>-lima-persen.xlsx`) | `data/IDX_OWNERSHIP_FIVE_PERCENTAGE/` | `POST /api/v1/rag/xlsx` with `documentType=OWNERSHIP_5_PERCENT` |
| [Profil Perusahaan Tercatat](https://www.idx.co.id/id/perusahaan-tercatat/profil-perusahaan-tercatat/) | every listed company's profile (listing date, board, IDX-IC sector, business activity) and its dividend history: run the collector script of the "IDX company profiles" card in the browser's console of a www.idx.co.id tab, it saves `company-profiles-<date>.json` | anywhere (not stored) | Ingestion › Screening Data IDX › Upload profiles (`POST /api/v1/companies/profiles/upload`) |
| [Pengumuman](https://www.idx.co.id/id/berita/pengumuman/) (KSEI: pemegang saham di atas 1%) | KSEI's monthly list of the shareholders of more than 1% of every listed company at the month end (`peng-<yyyy>-<mm>-<no>-satu-persen.xlsx`) | `data/IDX_OWNERSHIP_ONE_PERCENTAGE/` | `POST /api/v1/rag/xlsx` with `documentType=OWNERSHIP_1_PERCENT` |

The monthly registration reports of securities holders (registrasi / LBRE PDFs) are what the
Companies › Registration page reads ([`REGISTRATION_DOCS.md`](docs/v1_docs/REGISTRATION_DOCS.md)).

Daily prices are not downloaded by hand: the price ingestion fetches them (see
[Daily price ingestion](#daily-price-ingestion)). Macro documents of a country (Bank Indonesia,
Ministry of Finance) go to `data/macro/<country>/` and the Macro document upload
(see [RAG vector store](#rag-vector-store-pdf-documents-news-and-macro-documents)).

## Uploading financial statements (AI ingestion)

```bash
curl -H "$AUTH" -F "file=@data/IDX_XBRL/HRTA/xlsx/FinancialStatement-2026-II-HRTA.xlsx" \
     http://localhost:8080/api/v1/financial-statements/upload
```

`POST /api/v1/financial-statements/upload` takes an IDX XBRL workbook (`.xlsx` from idx.co.id).
Java parses and validates it (Apache POI, accounting identity checks); a Spring AI agent with tool
calling then stores the company, periods, statements, revenue segments and share counts, refreshes
the derived metrics and verifies the result. It uses Plan-and-Execute, a tool calling loop with
ReAct, sequential / parallel / conditional tool calling and a reflection review. Amounts never pass
through the model, and the final status comes from a database read-back. The job result contains
the plan, every tool call and the verification. Details: [`docs/v1_docs/AI_INGESTION_DOCS.md`](docs/v1_docs/AI_INGESTION_DOCS.md).

The upload is asynchronous. The workbook is checked, stored once per SHA-256 checksum in
`ingestion_file` (re-uploading the same file reuses the stored copy and extracts it again), and the
agent runs in the background. A filing holds no prices, and without prices a company has no market cap
and no valuation: when a filing is stored, the daily prices of its company are queued too (the whole
history for a new company, else the missing days; nothing when they are up to date), and that price job
ends with the company's valuations. Every ingestion (uploads and prices) records its progress and the
user who started it in `ingestion_job`; `GET /api/v1/ingestions` lists them, `GET /api/v1/ingestions/{id}` returns one
with its result and `GET /api/v1/ingestions/{id}/file` downloads the uploaded workbook. Details: [`docs/v1_docs/INGESTION_JOBS_DOCS.md`](docs/v1_docs/INGESTION_JOBS_DOCS.md).

At the end of every upload job the **workbook's text goes into the RAG vector store**, as a PDF financial statement
does on PDF Documents (RAG): every sheet (general information, statements, notes) as lines of label | amounts |
English label, chunked per sheet with the sheet's title and value columns in front of each chunk, embedded and stored
as a document of the company (`rag_document` source type `XBRL`, document type `FINANCIAL_STATEMENT`, one per file).
The IDX XBRL page lists them with a search test (`GET /api/v1/rag/search?source=XBRL&ticker=HRTA&q=...`); the job
detail shows the chunks stored. A failure there never changes the upload's outcome; the same file again is not
embedded again; `neracalab.ingestion.rag-after-upload: false` switches it off. The workbooks uploaded before were
stored once by a Python script that rebuilt the same text and chunks. Details:
[`docs/v1_docs/RAG_DOCS.md`](docs/v1_docs/RAG_DOCS.md), section 2b.

When the standard extraction does not store a workbook - it cannot map it ("No balance sheet data"), a
statement fails a validation (INCOMPLETE), it fails, or it runs longer than 3 minutes - the **full-text
extraction** takes over: its own model (Claude Haiku 5.5 since 2026-10-30, through OpenCode Go when its key is set,
before that Claude Sonnet 5.5 on OpenRouter; `neracalab.ingestion.fallback.model` /
`INGESTION_FALLBACK_MODEL`; the standard extraction stays on `OPENAI_MODEL`, DeepSeek) gets the text of the
whole workbook - every sheet of the file, whatever its taxonomy - and **decides every value that is not stored
yet** - which rows make up every database field. A workbook of a taxonomy the rules do not map (Financing Industry, e.g. BFIN: sheets
8220000 / 8322000 / 8510000; Insurance Industry, e.g. TUGU: 6220000 / 6312000 / 6510000) goes straight to the model; its share
capital, per-share unit and notes are still read by the rules, so its share counts come from the filing. No rule of the Java code decides or
overrules a value there: the code reads the amounts of the rows the model names from the workbook's cells
(so a stored figure always exists in the workbook), shows the model where its own mapping contradicts itself
(assets = liabilities + equity, ...) so it can correct it, and stores its last answer; what still does not
add up is saved, reported (INCOMPLETE) and logged, never dropped. A field for which the model names a row
that cannot be used (a row of a notes sheet, a row that does not exist) is left empty instead of being stored
as the sum of its other rows, and the model is asked again; a profit or loss presented by nature (e.g. NSSS:
no cost of sales and no gross profit row) gets its `cost_of_revenue` and `gross_profit` only from the filing's own cost
of sales note (1670000, 'Cost of sales and revenue': BIPI, BUVA, BUKA, NSSS, MSIN, NICL, RAFI ...; a cost less than a
filed unit above the expenses is the same amount, RAFI FY2021; the positive expense rows hold it, BUKA FY2025; the
model's own cost rows equal to it, PGEO FY2023; without a revenue on the face the cost is still stored), never from
expense rows by nature; revenue must be the
profit or loss's own 'Sales and revenue' row (EXCL, BUVA, TLKM: the model had added 'Other income'), and a row left
empty on the face is shown to the model with the total of the filing's revenue breakdown (EXCL FY2023); a revenue made
only of finance income, other income, gains or dividends is not stored (PEGE, an investment company, files none). An
insurer's or financing company's gross profit is revenue - cost of revenue; a financing company whose 'Cash and cash
equivalents' row leaves out its current accounts and placements with banks (ADMF, DEFI) gets the cash flow's cash when
those rows make up the difference exactly; an insurer's comparative restated for PSAK 117 that reconciles only without
the cells it alone fills has them left out (ABDA); a cash flow without a capital expenditure row has capex 0 (FUJI). In
the rule-based extraction, EBITDA is EBIT + depreciation where amortization is not derivable but the intangible assets
are under 1% of it, and a slip of under a billionth of the amount is a warning in every unit (AGRO). Operating income
is checked against the filing: rows below operating profit counted in it (ISAT's 'Other gains (losses)') and, by nature,
operating expenses other than the expense rows it subtracts (ISAT FY2023, PGEO FY2023) are shown to the model when the
corrected figure and the rows below it give the filed profit before tax - by nature, where none of the model's rows do,
the template's own figures - and the correction is used when the model keeps its answer. In a filing by nature, rows the model names as cost of revenue that its operating income subtracts are counted in operating expenses (MNCN's 'Program and broadcasting expenses'). The result is saved
and verified by the standard steps (`neracalab.ingestion.fallback.*`). Every upload that was refused, taken
over, INCOMPLETE or FAILED is recorded in the table **`ingestion_error`** - the work list of Claude Code, with
`fixed_by_claude_code` set once the cause is fixed:

```sql
SELECT error_id, file_name, ticker, period, error_type, message FROM ingestion_error WHERE NOT fixed_by_claude_code;
```

A workbook the model decides by design - the Financing or Insurance Industry taxonomy, a profit or loss presented by
nature (NSSS, MSIN), a General Industry balance sheet by order of liquidity (CNMA) - that is stored and verified is not
an error and leaves no row. The FY2021 template differs from later ones: short-term borrowings on one row 'Short-term
loans' (counted as short-term debt since 2026-11-08) and no cost of sales note - a by-nature FY2021 filing keeps the cost
and gross profit a later filing's note stored for that year (upload the FY2022 filing first). A row of the error log names the model of the full-text extraction and every model call of the job that
failed, with what the provider said (`details.failedModelCalls`).

**Development context (`dev_context`).** What Claude Code learns while fixing ingestion errors and data gaps - a
ticker's missing workbook, a value its filings lack, a fix and its reason, a working rule - is saved one fact per row
in `dev_context` with an embedding (pgvector, the RAG store's model) and a full-text vector, so a later session
searches it before investigating again: `POST /api/v1/dev-context`, `PUT` / `GET` / `DELETE /api/v1/dev-context/{id}`,
`GET /api/v1/dev-context?ticker=&kind=&status=&tag=`, `GET /api/v1/dev-context/search?q=` (by meaning and keywords),
`POST /api/v1/dev-context/reembed`. Details: [`docs/v1_docs/DEV_CONTEXT_DOCS.md`](docs/v1_docs/DEV_CONTEXT_DOCS.md).

**Model cost per upload.** Every model call of an upload - the standard extraction's plan, tool turns and
review (DeepSeek) and the full-text extraction's answers (Haiku) - is a row of `llm_usage` tied to the job
(`llm_usage.job_id`), with its stage, model, tokens and the cost OpenRouter reports, as for a screening run.
The IDX XBRL Ingestion page shows the cost of each job in the jobs table and the breakdown per stage and model
under "Model cost" in the job details; `GET /api/v1/ingestions` returns it as `cost`,
`GET /api/v1/ingestions/{id}` also as `usage`. A failed call is recorded with its error and no cost (what the
provider billed for it, if anything, is not known); uploads from before this was added show no cost.

```sql
SELECT u.model, count(DISTINCT u.job_id) AS uploads, count(*) AS calls, round(sum(u.cost_usd), 4) AS cost_usd
FROM llm_usage u WHERE u.job_id IS NOT NULL GROUP BY u.model;
```

Details: [`docs/v1_docs/AI_INGESTION_DOCS.md`](docs/v1_docs/AI_INGESTION_DOCS.md), sections 6 and 7.

Ingestion jobs run in parallel: the upload queue has `neracalab.jobs.upload-workers` worker threads (50 since
2026-10-31, env `INGESTION_UPLOAD_WORKERS`) and every other queue (prices, RAG PDF / news, screening data)
`neracalab.jobs.workers` (default 5, env `INGESTION_WORKERS`), so 50 filings uploaded together are stored at the
same time - filings of different companies; a filing that maps cleanly takes about 2 s (the fast path, no agent;
`neracalab.ingestion.fast-path`), and an upload refreshes only its own company's derived data. 50 uploads at once
took 105 - 129 s on 2026-10-31 (details: `docs/v1_docs/AI_INGESTION_DOCS.md`, "Speed and 50 uploads at once"). The
filings of one company
are stored one after the other in upload order (`neracalab.ingestion.same-company-in-order`, default `true`
since 2026-10-31: run at the same time, each filing passed the currency check before any of them was stored, and
ANJT's FY2025 filing in USD was stored beside its rupiah periods). Upload order does not change what is stored for
revenue breakdowns either: a later filing's breakdown of a restated revenue is never stored beside the revenue of the
period's own filing (`IngestionTools.saveRevenueSegments` keeps it out; the own filing removes one stored before it -
BHIT FY2024, BMHS FY2023). The requests to Yahoo Finance and to each news
site stay paced one at a time. Details: [`docs/v1_docs/INGESTION_JOBS_DOCS.md`](docs/v1_docs/INGESTION_JOBS_DOCS.md), section 4.

| HTTP | Meaning                                                                         |
|------|---------------------------------------------------------------------------------|
| 202  | job queued; final status `SUCCEEDED`, `INCOMPLETE` or `FAILED` in the job       |
| 200  | the same file is already queued / being stored: that job                        |
| 422  | not an `.xlsx` or not an IDX XBRL workbook (nothing stored; logged in `ingestion_error`). A workbook the standard extraction cannot map is accepted and goes to the full-text extraction |

The IDX layouts are read: the current one (2023 onwards), the 2025 taxonomy template (the same sheets, every name
ending in `m`: `1000000m`, `3410000mPY`; CASS 9M 2026) and the pre-2023 one of FY2022 and earlier
filings (date column headers, sheets `1410000 1 CurrentYear` / `2 PriorYear`, highly compressed
styles). Three IDX taxonomies are supported: General Industry (`1xxxxxx` sheets), Infrastructure
Industry (`3xxxxxx` sheets, e.g. SMDR), which has the same statements under other codes, and Financial
and Sharia Industry (`4xxxxxx` sheets, banks, e.g. BNGA), mapped with bank definitions (revenue =
interest + non-interest operating income; current items, short-term debt and EBITDA left NULL).
When a filing gives no share counts (several share classes, treasury shares, imprecise EPS), the
ingestion takes Yahoo Finance's published counts, but only those that reproduce the filing's own EPS - also
on the count of before a split Yahoo publishes after the filing (CUAN 1:10 in 2025, DSSA 1:10 in 2024 and 1:25 in
2026; the split is then recorded with its date and earlier EPS split-adjusted), or, for a period with a buyback,
when the EPS lies between profit / the start and the end count (BUKA FY2025);
they never replace a stored count (`neracalab.ingestion.web-share-counts`, on by default). A par value only one
column's EPS fits is not used (BKSL FY2025: par 50 gave 50% too many shares). A filing in another currency than the
company's stored data is refused with 422 (CUAN's FY2023 filing in IDR; CUAN reports in USD from FY2024).
Workbooks are not trusted blindly: a declared rounding level contradicted by the amounts (ASGR FY2023:
"In Million" over full amounts) is corrected when the filing's own EPS confirms it, and an amount a
filing reports twice in one column (ASGR H1 2025: "Other expenses" and "Other gains (losses)") is
counted once when only that makes profit before tax reconcile; a bank's insurance claims shown for
information beside premiums already net of them (BMRI's FY2024 comparative) are not deducted again when
only that makes profit from operation reconcile; lines outside the filing's own totals are not counted when the
totals reconcile exactly without them - a residual line that repeats the net of the others (TINS FY2024), a cash
flow line the filed section total excludes (TINS, BRI), unclassified insurance lines shown for information (BRI
H1 2025) - while a line the totals do include stays with the agent (BBCA); an EPS takes the sign of its profit
(TINS FY2023: a loss filed without it); an EPS filed in the rounding unit (SIMP
H1 2026: 0.0000564 for Rp 56.35; MSIN, by nature: 0.00000655 for Rp 6.55) is scaled; an amount filed on two
lines of the same kind (WIIM H1 2025: 'Finance income' and 'Interest income') is counted once; a 'Proforma
equity' row of a restated comparative (IMPC FY2023, MSIN FY2021) is counted with the non-controlling interests; a filing that tags only gross profit (SIMP FY2023) is stored
without revenue, which a later filing's comparative fills (comparatives fill empty fields, never change
stored values; an EPS and its share count always come from one filing, and a share split a later filing
restates - BMRI 2:1, MAPA 1:10 in 2023 - adjusts the per-share figures and share counts of that and earlier
periods, whatever the upload order, and is recorded in `corporate_action`; a split after a company's latest filing, which no filing restates yet, is recorded by a data script and treated the same - RAJA 1:5 on 2026-07-16; a year with treasury stock gets no
weighted share count - ULTJ FY2022 - and a line filed as 0 needs no classification). A bank's temporary
syirkah funds are stored beside its liabilities (`temporary_syirkah_funds`), not in them. A filed EPS is checked against the filing's share count: a workbook whose two EPS columns
contradict each other (NCKL FY2024) gives no share counts and its EPS is cleared, and an EPS off by a power of
ten is corrected (INDF H1 2024: 0.000439 -> 439); a comparative EPS filed in the rounding unit beside a current EPS in rupiah is read in that unit (BJTM 9M 2026: 0.00007062 million -> Rp 70.62), an EPS that would give more shares than any listed company has is not stored (a large EPS on few shares before an IPO is kept: MORA FY2019 1,005,543); a workbook declaring a larger unit over full amounts is read in full when the stored figure of its period end proves it (PURE FY2019: "In Thousand" over 842,614,668,686); a balance sheet whose assets are all current needs no non-current total (AIMS FY2019); and the full-text extraction never stores a profit after tax as profit before tax (ASGR FY2020); a workbook re-run refreshes the periods it wrote. All of
these are reported as warnings. A period's revenue breakdown always comes from one filing: the period's own filing replaces
it, a later filing's comparative only fills a period without one (issuers re-cut segments between
years, mixing them counts revenue twice). Cash flow ending cash net of bank overdrafts (e.g. GGRM) or
including deposits held among other current financial assets (e.g. PWON) is accepted as filed; a model call that times out or hits a provider error is retried
(`neracalab.ingestion.model-retries`, default 2; a call stalled for 45 s is retried, `model-call-timeout`), the
agent runs the model without reasoning (`model-reasoning: false`: a plan in 10 s instead of 69 s; a filing in 1-2
minutes instead of 4-15), a model that fails mid-run after its retries no longer fails the job (the remaining
standard steps are done deterministically and verified), and an upload job that runs longer than
`neracalab.ingestion.job-timeout` (default 5 minutes, queue time excluded) is stopped and FAILED; what it
saved before the limit is kept. Values are verified at the stored column scale (e.g. INDY's 16-decimal
USD EPS as `NUMERIC(20,8)`); the pre-2023 revenue sheets are read too. When no par value fits (USD
share capital, INDY), shares outstanding come from an exact EPS denominator (INDY FY2023: 5,202,692,000)
and periods without a count of their own use the latest share snapshot. Details: [`docs/v1_docs/AI_INGESTION_DOCS.md`](docs/v1_docs/AI_INGESTION_DOCS.md), section 4.

A company exists once per `(ticker, exchange)`: the upload upserts it on the database constraint
`uq_company_ticker_exchange`, and both codes are stored upper case (checks `ck_company_ticker`,
`ck_company_exchange`), so uploading the same company again, or concurrently, never creates a
second row.

## Company APIs

```bash
curl -H "$AUTH"  http://localhost:8080/api/v1/exchanges                 # supported exchanges
curl -H "$AUTH" "http://localhost:8080/api/v1/companies?exchange=IDX"   # companies of an exchange
curl -H "$AUTH"  http://localhost:8080/api/v1/companies/IDX/HRTA        # everything stored for one company
curl -H "$AUTH"  http://localhost:8080/api/v1/companies/IDX/HRTA/profile        # IDX profile, dividends, payout
curl -H "$AUTH"  http://localhost:8080/api/v1/companies/IDX/HRTA/scorecards     # Fundamental (Score): six agents, no AI
curl -H "$AUTH" "http://localhost:8080/api/v1/companies/quant-scores?exchange=IDX" # overall Fundamental Score of every company
curl -H "$AUTH"  http://localhost:8080/api/v1/technical/IDX/HRTA/score          # Technical (Score): four agents, no AI
curl -H "$AUTH" "http://localhost:8080/api/v1/companies/technical-scores?exchange=IDX" # overall Technical Score of every company
curl -X POST -H "$AUTH" "http://localhost:8080/api/v1/companies/quant-scores/refresh?exchange=IDX"     # compute and store the Fundamental Scores again
curl -X POST -H "$AUTH" "http://localhost:8080/api/v1/companies/technical-scores/refresh?exchange=IDX" # compute and store the Technical Scores again
```

| Endpoint                                    | Returns                                                                                                                                                                                                                                                                                           |
|---------------------------------------------|---------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| `GET /api/v1/exchanges`                     | supported exchanges: `code`, `name`, `country` (e.g. for an exchange filter)                                                                                                                                                                                                                      |
| `GET /api/v1/companies?exchange=IDX`        | companies of the exchange, ordered by ticker: master data plus number of periods, first / latest period and latest price date. `exchange` defaults to `IDX`                                                                                                                                       |
| `GET /api/v1/companies/{exchange}/{ticker}` | `company`, `coverage` (row counts and date ranges per table), `periods` (most recent first, each with income statement, balance sheet, cash flow, segment figures and fundamental metrics), `segments`, `shareSnapshots`, `latestPrice`, `latestMarketSnapshot`, `valuations`, `corporateActions`, `conversion` (a USD reporter: the USD/IDR closing and average rate of every period and the rate of every valuation date, for the page's USD \| IDR toggle) |

Exchange and ticker are case-insensitive (`idx/hrta` works). Amounts are full currency units with the
database sign conventions; a statement that is not stored for a period is `null`. The detail is
read in one REPEATABLE READ transaction, so it is consistent even while an upload is running.
Daily prices are summarised (range in `coverage`, last day in `latestPrice`), not listed.
A company reporting in USD whose listing trades in IDR (CUAN, DSSA, INDY) has its prices stored in USD; the
IDX quote comes with them (`latestPrice.quote`, `quotePrice` on the market snapshot and the valuations: the stored
price x the rate it was converted with, 2 decimals - CUAN: USD 0.03009362 x 17,944 = Rp 540), and the company
page shows that quote as the price, with the USD figure and the rate beside it.

| HTTP | Meaning                                                         |
|------|-----------------------------------------------------------------|
| 200  | OK                                                              |
| 400  | unsupported exchange (lists `supportedExchanges`) or bad ticker |
| 404  | no company with this ticker on this exchange                    |

Supported exchanges are the constants of `company/Exchange.java` (currently `IDX`). Supporting
NYSE, NASDAQ, SSE, ... later is one enum constant; the APIs then accept it. Full field reference:
[`docs/v1_docs/COMPANY_API_DOCS.md`](docs/v1_docs/COMPANY_API_DOCS.md).

## Daily price ingestion

```bash
curl -H "$AUTH" -X POST "http://localhost:8080/api/v1/prices/ingestions?exchange=IDX&ticker=HRTA"   # queue a job
curl -H "$AUTH"  http://localhost:8080/api/v1/prices/ingestions/{id}                               # job status / result
curl -H "$AUTH"  http://localhost:8080/api/v1/prices/ingestions                                    # provider, queue, recent jobs
```

| Endpoint                                                      | Does                                                                                                                                    |
|---------------------------------------------------------------|-----------------------------------------------------------------------------------------------------------------------------------------|
| `POST /api/v1/prices/ingestions?exchange=&ticker=[&full=true]` | queues an ingestion: **202** with the new job, **200** with the job already queued / running for the company; 400 / 404 as the company APIs |
| `GET /api/v1/prices/ingestions/{id}`                          | the job: `status` (`QUEUED`, `RUNNING`, `WAITING_RATE_LIMIT`, `SUCCEEDED`, `FAILED`), `message`, `result` (requests, rows inserted / updated, valuation rows) |
| `GET /api/v1/prices/ingestions`                               | `provider`, `pending` jobs and the recent jobs, most recent first                                                                        |
| `GET /api/v1/prices/status?exchange=IDX`                      | how far the stored prices reach: last completed trading day, companies up to date / behind / without prices, the IHSG index            |
| `POST /api/v1/prices/updates?exchange=IDX[&index=true]`       | **"Update all companies to today"**: queues every active company whose prices end before the last completed trading day - only its missing days (ANTM stored up to 9 Oct: 9 Oct to today) - and the IHSG and LQ45 indexes (one job; queued unless both are up to date); up-to-date companies are skipped |
| `POST /api/v1/prices/index-ingestions?exchange=IDX[&full=true]` | the IHSG index (Yahoo Finance `^JKSE`) into `index_daily` through the same queue: **202** new job, **200** job already active          |
| `GET /api/v1/markets`                                          | **Forex and Commodities**: the markets with their instruments (9 currency pairs: USD/IDR, USD/JPY, USD/CNY, USD/MYR, USD/PHP, USD/INR, USD/KRW, EUR/USD, AUD/JPY; 26 commodities: energy, metals, agriculture, materials, fertilizers) and how far their bars reach |
| `POST /api/v1/markets/{FOREX\|COMMODITY}/ingestions?code=USDIDR[&full=true]` | one Forex pair / commodity through the same queue (`PRICE` job, exchange = the market): **202** / **200** |
| `POST /api/v1/markets/{FOREX\|COMMODITY}/updates`              | "Update all currencies / commodities to today": every instrument whose bars end before its last completed day |

On the page (Ingestion › Price Ingestion) the left card fetches one company, or with the market **Forex** /
**Commodities** one currency / commodity (the second dropdown becomes Currency / Commodity). The right-hand cards update
every company of the exchange to today (IDX for now) - or every currency / commodity of the market - and ingest IHSG.

Forex and commodities come from Yahoo Finance (`IDR=X`, `JPY=X`, `CNY=X`, `MYR=X`, `PHP=X`, `INR=X`, `KRW=X`, `EURUSD=X`,
`AUDJPY=X`; Brent `BZ=F`, WTI `CL=F`, natural gas `NG=F`, gold `GC=F`,
silver `SI=F`, copper `HG=F`, aluminium `ALI=F`, iron ore `TIO=F`, steel hot-rolled coil `HRC=F`, palm oil `CPO=F`,
soybean oil `ZL=F`, soybean meal `ZM=F`, corn `ZC=F`, wheat `ZW=F`, sugar `SB=F`; corn, wheat, sugar and soybean oil in US
cents as quoted). Coal, LNG (Japan), nickel, tin, rubber (TSR 20), urea, DAP and potash have no free daily source, so
they are the **World Bank Pink Sheet monthly average**; cobalt is the **IMF Primary Commodity Prices** monthly average
(LME), and wood pulp - which has no free price - the US producer price index of wood pulp (FRED `WPU0911`, an index).
Bauxite has no free source and is not included. Palm oil in ringgit is `CPO=F` x `MYR=X` of
the same day: an approximation of Bursa Malaysia FCPO, which has no free source. Bad prints of the Yahoo history (USD/IDR
888.11 between 8,923 and 8,906 on 2010-11-01) are dropped: a close that jumps more than the instrument's threshold away
and straight back. A currency pair's close more than 1% outside that day's own high-low range (USD/IDR 2026-11-03:
17,472.20 under its low of 17,786.60) is not stored; the day gets the ECB reference rate instead (`source = 'ecb'`,
18,137), and stays empty only when the ECB has none. Details: [`PRICE_INGESTION_DOCS.md`](docs/v1_docs/PRICE_INGESTION_DOCS.md), section 1b.

Background workers (5 companies at the same time, `neracalab.jobs.workers`) fetch the
[Yahoo Finance chart API](https://query1.finance.yahoo.com/v8/finance/chart/HRTA.JK) (`HRTA.JK` for IDX) and never inside a web request;
the frontend only reads the database. Per job:

1. Range from `MAX(trading_date)` of the company (re-fetched as an overlap check) to today, or the full
   history when nothing is stored or `full=true`. No request when the last completed trading day is
   already stored. Today's bar counts only after 17:00 exchange time (`session-close-cutoff`).
2. One request; holiday placeholders, zero-volume rows that repeat the previous close and invalid rows
   are dropped. A latest session Yahoo still sends without a close (hours after the close, 2026-11-02:
   every IDX listing and IHSG) takes the quote's `regularMarketPrice` when its `regularMarketTime` is on
   that day and the price lies within the day's high / low (`YahooSessionClose`; IHSG / LQ45 too, not
   forex, commodities or macro). If the overlap day's close or adjusted close changed (dividend / split
   after it, or Yahoo's own close differs from the quote's), the full history is fetched once more and
   every stored day corrected.
3. One transaction: upsert `price_daily`, then recalculate the company's `market_snapshot`,
   `valuation_snapshot` (period ends, every earlier valuation date, the new latest day) and VALUATION
   rows of `financial_metric`, with the formulas of `V1.0.6`. The recalculation runs with PostgreSQL's JIT
   compilation off (`SET LOCAL jit = off`; it cost 3 of 3.6 s a company), and V1.0.6 writes only rows that
   changed: the whole script takes 8.9 s with 2.4 million prices (was 45 s), a company about 0.2 s
   (see `docs/v1_docs/AI_INGESTION_DOCS.md`, "the derived-data refresh, faster").

`price_daily` is in the company's reporting currency. A listing quoted in another currency (INDY:
IDR on IDX, reports in USD) is converted before it is stored: each day / the ECB USD/IDR reference
rate of the previous FX day (Frankfurter API, stored in `fx_rate_daily`; one extra request), 8
decimals; days without a rate in the 7 days before are not stored. Yahoo's own `USDIDR=X` is not used
(days off by a factor of 10). The UI shows prices and EPS below 1 with 6 decimals, and the IDX quote of a
converted listing beside them (Company APIs above; Technicals rounds converted bars to 2 decimals, so CUAN's
0.03009362 x 17,944 is 540, not 539.9999). Details:
[`docs/v1_docs/PRICE_INGESTION_DOCS.md`](docs/v1_docs/PRICE_INGESTION_DOCS.md), section 2.

Polite crawling: one request at a time with a random 1-2 s pause (shared by all workers), a browser
User-Agent and one HTTP client with a cookie store. On HTTP 429 the queue pauses 15, 30, then 60 minutes and retries the
same job; a 429 after that stops the run (queued jobs fail, re-submit later; each job resumes from
`MAX(trading_date)`). The queue lives in memory (a restart drops queued jobs; re-submit), but every
job and its progress is also recorded in `ingestion_job` and listed by `GET /api/v1/ingestions`.

| Setting (`application.yaml` / env)                    | Default                     |                                                     |
|-------------------------------------------------------|-----------------------------|-----------------------------------------------------|
| `neracalab.prices.provider` / `PRICE_PROVIDER`         | `yahoo`                     | `eodhd` switches to the paid EODHD API              |
| `neracalab.prices.eodhd.api-token` / `EODHD_API_TOKEN` | empty                       | required for `eodhd`                                |
| `neracalab.prices.min-delay`, `max-delay`             | `1s`, `2s`                  | pause between two requests                          |
| `neracalab.prices.backoff`                            | `[15m, 30m, 60m]`           | waits after consecutive HTTP 429                    |
| `neracalab.prices.schedule.enabled` / `PRICE_SCHEDULE_ENABLED` | `false`            | evening run: like "Update all companies" - the `IDX` companies behind, IHSG and LQ45 |
| `neracalab.ingestion.prices-after-upload` / `INGESTION_PRICES_AFTER_UPLOAD` | `true` | a stored filing queues the daily prices of its company (nothing when they are up to date) |
| `neracalab.ingestion.provider-ignore` / `INGESTION_PROVIDER_IGNORE` | `OpenInference`   | OpenRouter providers the ingestion's model calls never use |
| `neracalab.ingestion.fallback.model` / `INGESTION_FALLBACK_MODEL` | `anthropic/claude-haiku-5.5` | model of the full-text extraction (OpenRouter id; through OpenCode Go when listed in `OPENCODE_GO_MODELS`); empty = `OPENAI_MODEL` |
| `neracalab.ingestion.fallback.reasoning-effort` / `INGESTION_FALLBACK_REASONING_EFFORT` | `low` | reasoning effort of the full-text extraction's calls (Claude Sonnet 5.5 refuses reasoning switched off: HTTP 400); empty = `neracalab.ingestion.model-reasoning` |
| `neracalab.llm.opencode-go.api-key` / `OPENCODE_GO_API_KEY` | empty | OpenCode Go key; empty = every model call on OpenRouter |
| `neracalab.llm.opencode-go.models` / `OPENCODE_GO_MODELS` | `deepseek/deepseek-v4.1-flash-1017=deepseek-v4.1-flash,anthropic/claude-haiku-5.5=claude-haiku-5-5` | models called through OpenCode Go (OpenRouter id = Go id) |
| `neracalab.llm.opencode-go.base-url` / `OPENCODE_GO_BASE_URL` | `https://opencode.ai/inference/go/openai/v1` | OpenCode Go's OpenAI-compatible endpoint |
| `neracalab.jobs.workers` / `INGESTION_WORKERS`        | `5`                         | jobs each ingestion queue (prices, RAG, screening data) runs at the same time |
| `neracalab.jobs.upload-workers` / `INGESTION_UPLOAD_WORKERS` | `50`                 | financial statement uploads stored at the same time (0 = as `INGESTION_WORKERS`) |
| `neracalab.ingestion.fast-path` / `INGESTION_FAST_PATH` | `true`                    | a filing whose every column maps cleanly is stored without the agent |
| `neracalab.ingestion.rag-after-upload` / `INGESTION_RAG_AFTER_UPLOAD` | `true`      | every uploaded workbook's text goes into the RAG vector store (source type XBRL) at the end of its job |
| `spring.datasource.hikari.maximum-pool-size` / `DB_POOL_SIZE` | `40`               | the backend's database connections under load (PostgreSQL `max_connections` 200: `POSTGRES_MAX_CONNECTIONS`) |
| `neracalab.prices.schedule.cron`                      | `0 30 17 * * MON-FRI` (WIB) |                                                     |
| `neracalab.markets.world-bank.file-url` / `WORLD_BANK_PINK_SHEET_URL` | empty     | the Pink Sheet workbook (coal, LNG, nickel, tin, rubber, urea, DAP, potash); empty = the link on the World Bank Commodity Markets page |
| `neracalab.macro.schedule.enabled` / `MACRO_SCHEDULE_ENABLED` | `false`              | evening run (20:00 WIB): every macro series whose next release is due |
| `neracalab.crawl.min-delay`                           | `2s`                        | pause between two requests to the same host (World Bank, FRED, Bank Indonesia, CNBC, CFTC) |

`full=true` re-fetches the whole history instead of starting at the latest stored day; a first
ingestion and a re-adjusted history switch to it automatically. Details, job fields and known
limitations: [`docs/v1_docs/PRICE_INGESTION_DOCS.md`](docs/v1_docs/PRICE_INGESTION_DOCS.md).


**Speed (2026-11-05).** "Update all companies" runs 50 price jobs at the same time (`INGESTION_PRICE_WORKERS`) and
asks Yahoo Finance up to 8 requests at once, 150 ms apart (`PRICE_CONCURRENT_REQUESTS`, `PRICE_REQUEST_SPACING`):
875 IDX companies in 2 min 31 s, where one request at a time with a 1 - 2 s pause took 27 - 62 minutes. Yahoo's HTTP
429 is respected, not worked around: the client falls back to one request at a time (1 - 2 s apart) for 30 minutes.
Symbols Yahoo has no data for (delisted or suspended) are skipped for 7 days. Details:
[`docs/v1_docs/PRICE_INGESTION_DOCS.md`](docs/v1_docs/PRICE_INGESTION_DOCS.md) section 3.

## RAG vector store (PDF documents, news and macro documents)

The Ingestion pages below fill a pgvector store (and every `.xlsx` upload of IDX XBRL adds its workbook's text, see
[Uploading financial statements](#uploading-financial-statements-ai-ingestion)) that the AI features can search by meaning; every
document is linked to its company (`rag_document.company_id` -> `company`) or, a macro document, to
its country (`rag_document.country`):

- **PDF Documents (RAG)**, left card: upload a `.pdf` with a text layer (e.g. `data/IDX_XBRL/HRTA/pdf`) for a stored
  company (picked automatically from a file name ending with the ticker). Its text is read page by
  page (PDFBox), split into ~1,500-character chunks, embedded and stored.
- **PDF Documents (RAG)**, right card (**Macro document upload**): a macro PDF of a country - Bank
  Indonesia, the Ministry of Finance, the IMF, the World Bank, ... - with its document type,
  publication date, title and issuer. Indonesia now; the United States and China are listed as coming
  later. The research agent of **Macro › AI Analysis** searches the documents of the analysed country
  that were published by the analysis' as-of date. What to collect: `instruction/pdf_rag_macro.md`.
- **News (RAG)**: choose an IDX company and a date range (this month, last 7 / 30 days, previous
  month or custom, Jakarta time, up to 366 days). Articles from EmitenNews, Investor.id, IDX Channel
  and Pasardana published in the range are read and stored; articles already stored are skipped.
- **IDX XBRL**: every uploaded financial statement workbook is stored by its upload job (source type `XBRL`, document
  type `FINANCIAL_STATEMENT`): all sheets as lines of label | amounts | English label, chunked per sheet with the
  sheet's title and value columns in front of each chunk. The page lists them under the upload card with a search
  test. 3,128 workbooks of 625 companies (346,413 chunks) were stored on 2026-11-01, the uploads before the feature
  included.

```bash
curl -H "$AUTH" -F file=@data/IDX_XBRL/HRTA/pdf/FinancialStatement-2025-Tahunan-HRTA.pdf -F ticker=HRTA      http://localhost:8080/api/v1/rag/pdf                                         # queue a PDF
curl -H "$AUTH" -X POST "http://localhost:8080/api/v1/rag/news?ticker=HRTA&from=2026-10-01&to=2026-10-08"
curl -H "$AUTH" "http://localhost:8080/api/v1/rag/search?ticker=HRTA&q=gold%20sales%202025"   # closest chunks
curl -H "$AUTH" "http://localhost:8080/api/v1/rag/search?source=XBRL&ticker=HRTA&q=revenue%202026"  # of the workbooks
curl -H "$AUTH" -F file=@Monetary-Policy-Review-August-2026.pdf -F country=ID -F documentType=MONETARY_POLICY \
     -F publishedOn=2026-08-20 -F issuer="Bank Indonesia" http://localhost:8080/api/v1/rag/macro/pdf     # a macro PDF
curl -H "$AUTH" "http://localhost:8080/api/v1/rag/macro/search?country=ID&q=rupiah%20stabilisation"  # its chunks
```

Embeddings: `openai/text-embedding-3-small` (1536 dimensions) through OpenRouter with the same
`OPENAI_API_KEY`. The postgres container is built from `backend/postgres/Dockerfile`
(`postgres:17-alpine` + pgvector 0.8.7), so the existing data volume keeps working. Details:
[`docs/v1_docs/RAG_DOCS.md`](docs/v1_docs/RAG_DOCS.md).

A company PDF has a **document type**: **Financial Statement** (the default, and the type of every company PDF
stored before) or **Registration**, the monthly registration report of securities holders (Laporan Bulanan
Registrasi Pemegang Efek) from idx.co.id. A registration report is stored in the vector store like any PDF, and the
shares of its directors and commissioners at the end of the previous month and of the report's month are read from
its table into `registration_report` / `registration_insider`, shown on **Companies › Registration** (filters:
tickers, buy, sell, title director or commissioner, a month range calendar; with one ticker, the holdings month by
month). The shareholders of 5 % or more (the controller and the other large holders, `registration_holder`) and the
shares by type of holder (controller, its affiliates, directors and commissioners, treasury) are read from every
report too and shown for one ticker: NCKL's directors hold no share, its controller PT Harita Jayaraya 79.79 %. The AI stock analysis (Screening › Analysis) reads them too: the directors' and commissioners' holdings and
dealings are in every agent's dossier, and its research agent searches the reports' RAG chunks (controller, holders
of 5 % or more, free float). The
reports of April - September 2026 of HRTA, INDF, GGRM and TRUK are in `data/IDX_OWNERSHIP/<TICKER>/`.

```bash
curl -H "$AUTH" -F file=@data/IDX_OWNERSHIP/HRTA/registrasi_hrta_juni.pdf -F ticker=HRTA -F documentType=REGISTRATION \
     http://localhost:8080/api/v1/rag/pdf
curl -H "$AUTH" "http://localhost:8080/api/v1/registrations?tickers=HRTA&transaction=BUY&role=DIRECTOR"
```

Details: [`docs/v1_docs/REGISTRATION_DOCS.md`](docs/v1_docs/REGISTRATION_DOCS.md).

### Ownership (>=5%): KSEI's daily lists

**Ingestion › Excel Documents (RAG)** takes Excel documents of an exchange: choose **IDX - Indonesia Stock Exchange**,
then the document type **Ownership (>=5%)** (or **Ownership (>=1%)**, below), then one or more of KSEI's daily
lists of the shareholders of more than 5% (`peng-2026-10-27-00104-lima-persen.xlsx`, from idx.co.id). Each list is a
`RAG_XLSX` job: every investor (by SID), its combined shares and percentage on the day and the trading day before,
and each of its securities accounts (broker or custodian) go into `ownership_report` / `ownership_holder` /
`ownership_account`; for every stored company of the list, one document of its holders and their movements over every
stored day is written in the vector store. Cells that the workbook turned into numbers (441.4 = 441,400; 200 = 200 or
200,000) are decided by the investor's total; the same investor listed under several names (same accounts) is counted
once. An investor that fell below 5% is not in KSEI's list: it is the one of the day before missing from the day's
list, so upload consecutive days.

**Companies › Ownership (>=5%)** shows it day by day, in the manner of Companies › Registration: the highlights of a
day (the latest at first, any stored day from its dropdown or the previous / next buttons: largest buys and sells, the
investors that crossed 5% or fell below it), filters (tickers, investor name, buy, sell, crossed / fell below 5%,
local / foreign, days) and the order (latest day first, or by the change in shares or in percentage points, either
way; also by clicking the Change or % owned header); Apply and Reset keep the page where it is; with one ticker its holders day by day (a bar of their shares of the
listed shares; at most 7 days side by side, the latest by default, a day range of its own and arrows to older days;
their accounts on a click), with an investor's name every company it holds. **Screening › Analysis**
gives the holders and their movements to every agent (`majorShareholders`) and its research agent searches the
ownership document (`searchOwnership`, refs O1, ...). The lists of 1 - 27 October 2026 are in
`data/IDX_OWNERSHIP_FIVE_PERCENTAGE/`.

```bash
curl -H "$AUTH" -F file=@data/IDX_OWNERSHIP_FIVE_PERCENTAGE/peng-2026-10-27-00104-lima-persen.xlsx -F exchange=IDX \
     -F documentType=OWNERSHIP_5_PERCENT http://localhost:8080/api/v1/rag/xlsx
curl -H "$AUTH" "http://localhost:8080/api/v1/ownership?tickers=TRUK&transaction=CROSSED"
```

Details: [`docs/v1_docs/OWNERSHIP_DOCS.md`](docs/v1_docs/OWNERSHIP_DOCS.md).

### Ownership (>=1%): KSEI's monthly lists

The document type **Ownership (>=1%)** of Ingestion › Excel Documents (RAG) takes KSEI's monthly lists of the
shareholders of more than 1% (`peng-2026-09-00024-satu-persen.xlsx`; the older ones `peng-02-00011-satu-persen.xlsx`):
every investor of every company at the month end, its scripless and scrip shares, percentage, type (the codes CP, ID,
MF, ... to March 2026, the classifications "Corporate", "Mutual Funds", ... from April, both read as one label and a
group: individuals, corporates, funds, financial institutions, government, other) and local or foreign. They go into
`ownership_one_report` / `ownership_one_holder`. The same investor listed twice for a company (an SID and a scrip
account, or "PT X" and "X, PT") is one investor; a total that is not the sum of its parts (MAYA February, SMRA March
2026) is decided by the percentage. The lists have no SID and no change: each month is compared with the stored month
before (the same name without PT / Tbk / titles, then a name spelled almost the same: renamed, then the exact same
block of shares under another name: moved); a month uploaded late is fitted in between and the month after it is
compared again. For every stored company, one document of its holders and their monthly movements is written in the
vector store.

**Companies › Ownership (>=1%)** shows it month by month: the highlights of a month (the latest or any stored month:
largest buys and sells, new above 1%, no longer above 1%, renamed / blocks moved, the investors in the most
companies), filters (tickers, investor, transaction, local / foreign, investor type, months), the order by change
either way, Apply and Reset keeping the page in place; with one ticker its holders by investor and by type, each
investor followed through its matches, at most 7 months side by side with a range of its own; with an investor's name
every company it holds. **Screening › Analysis** gives the holders to every agent (`shareholdersAbove1Percent`) and its
research agent searches the 1% document (`searchShareholdersAbove1Percent`, refs M1, ...). The lists of February -
September 2026 are in `data/IDX_OWNERSHIP_ONE_PERCENTAGE/`.

```bash
curl -H "$AUTH" -F file=@data/IDX_OWNERSHIP_ONE_PERCENTAGE/peng-2026-09-00024-satu-persen.xlsx -F exchange=IDX \
     -F documentType=OWNERSHIP_1_PERCENT http://localhost:8080/api/v1/rag/xlsx
curl -H "$AUTH" "http://localhost:8080/api/v1/ownership/one-percent?tickers=AADI&transaction=CHANGED&sort=CHANGE_DESC"
```

Details: [`docs/v1_docs/OWNERSHIP_ONE_PERCENT_DOCS.md`](docs/v1_docs/OWNERSHIP_ONE_PERCENT_DOCS.md).

## AI stock screening

**Screening** in the sidebar (permission `SCREENING`): choose the exchange (IDX), the market cap
(large >= Rp 10T, mid Rp 1-10T, small < Rp 1T), the top N (1-50, default 25) and the investor agents
(multi-select). The run is a background job; its report is saved in the database, can be opened
again and downloaded as PDF.

```text
[Daily ETL] Yahoo Finance -> PostgreSQL (837 IDX listings, daily market data, weekly fundamentals;
            when the screener returns no listings, the known listings are quoted 50 per request)
[Stage 1, Java, no AI] tier, price, trading, liquidity, earnings, equity filters
                       -> quantitative scorecard per agent -> shortlist = top N x 3 (max 100)
[Stage 2, DeepSeek V4.1 Flash] research agent (tool calling + ReAct: EmitenNews, Pasardana,
                       IDX Channel, Investor.id, Tavily) -> six independent investor agents
                       -> Reflection (validator + critic) -> Reflexion (lessons across runs)
[Synthesis, Claude Opus 5.5] executive summary, conviction, thesis, +-5 point adjustments
[Report] database -> Screening page -> PDF; tokens and cost of every model call recorded
```

```bash
curl -H "$AUTH" -H "Content-Type: application/json" http://localhost:8080/api/v1/screenings \
     -d '{"exchange":"IDX","marketCapTier":"LARGE","topN":25,"agents":["BUFFETT","MUNGER","LYNCH","FISHER","GILL","RISK"]}'
curl -H "$AUTH" -H "Content-Type: application/json" http://localhost:8080/api/v1/screenings \
     -d '{"exchange":"IDX","tickers":["BBCA","BBRI","TLKM"],"topN":2,"agents":["BUFFETT","RISK"]}'   # selected stocks
curl -H "$AUTH" http://localhost:8080/api/v1/screenings/{id}         # report (progress while running)
curl -H "$AUTH" -OJ http://localhost:8080/api/v1/screenings/{id}/pdf # PDF
```

Each agent score is 60% quantitative scorecard + 40% AI judgement; the overall score is the
average of the investor agents, blended 20% with the Risk agent (safety). Cost is capped at
**$0.45 per run** (`SCREENING_BUDGET_USD`); a large-cap top 10 with all six agents (30 stocks
analysed) cost $0.12. The daily ETL runs Monday-Friday 18:00 WIB and before each screening; the
Ingestion page can start it by hand. **Screening > Fundamental (Selected)** screens stocks chosen from the companies
table (searchable multi-select, up to 100) with the same steps and report; a chosen stock that fails a tradability
check (liquidity, price below Rp 50, no recent trade, watchlist board) is kept and flagged instead of dropped, while
one without the data the scorecards need is left out and named in the notes. Details: [`docs/v1_docs/SCREENING_DOCS.md`](docs/v1_docs/SCREENING_DOCS.md).

**Companies that report in USD** (about 88 IDX listings: ADRO, BYAN, INDY, ITMG, MEDC, PGAS, RAJA, ...): Yahoo gives
price, market cap, EPS and P/E in IDR but book value per share, free cash flow, EBITDA, cash, debt and the fiscal
years in USD, and its own P/B and EV / EBITDA mix the two (INDY: 2,610 IDR / 0.231 USD = P/B 11,298.7). The
screening stores the currency of the fundamentals (`fundamental_snapshot.financial_currency`, `V1.0.20`) and
converts with the stored USD/IDR rate (`fx_rate_daily`): P/B, FCF yield, EV / EBITDA and Altman Z compare like with
like (INDY P/B 0.63), and the agents get the fiscal years in IDR billions. Without a stored rate those four metrics
are unknown rather than wrong. The same metrics feed Fundamental (All), Fundamental (Selected) and the Analysis scorecards.

## AI technical screening

**Screening > Technicals (All)** and **Technicals (Selected)** screen stocks through their charts only - price
movements, moving averages and indicators - with four technical agents (Keith Gill, John Murphy, Paul Tudor Jones,
Stanley Druckenmiller) and end with, for every stock of the top N, where to buy, where to sell and where to stop the
loss, as the preset summaries of Companies > Technicals give them. Stage 1 reads every chart with those presets' rules
(no AI; an agent's prior is its preset's score), DeepSeek (`deepseek/deepseek-v4.1-flash-1017`) gives each agent's
score, stance and trade plan with a reflection review, and Opus (`anthropic/claude-opus-5.5`) writes the synthesis
with one validated trade plan per stock. Technicals (All) filters by market cap (Large, Mid, Small cap) and reads the
daily bars of every IDX listing (`listing_price_daily`, **Ingestion > Screening Data IDX** > "Update price history";
a run also loads the listings of its tier that are behind); Technicals (Selected) reads the stored daily prices of
stocks chosen from the companies table. Cost cap **$0.50 per run** (`TECHNICAL_SCREENING_BUDGET_USD`); a large-cap
top 30 with all four agents (90 stocks read, 434 model calls) cost $0.39 in 6 minutes, five selected stocks $0.06.
Details:
[`docs/v1_docs/TECHNICAL_SCREENING_DOCS.md`](docs/v1_docs/TECHNICAL_SCREENING_DOCS.md).

## AI analysis of one stock

**Screening > Analysis** in the sidebar (the Screening entry is a dropdown with Fundamental (All), Selected
Stocks and Analysis; permission `SCREENING`): choose a stock of the companies table and the investor agents.
The form shows what the database holds for it (statements, market data, PDF documents, news). The
analysis is a background job; its report and cost are saved and can be downloaded as PDF.

```text
[Company data, no AI] stored statements, metrics, prices, valuations -> fact sheet;
                      Yahoo Finance metrics -> quantitative scorecard per agent
[Research, DeepSeek]  ReAct + tool calling over the company's own documents: semantic search in
                      its PDF chunks and news (pgvector), full statements of a period -> brief with refs
[Agents, DeepSeek]    six independent investor agents on one shared dossier -> Reflection
                      (validator + critic) -> Reflexion (lessons across runs)
[Synthesis, Opus 5.5] summary, conviction, thesis, bull / bear case, risks, +-5 point adjustment
[Report]              database -> Screening > Analysis -> PDF; every call's tokens and cost recorded
```

```bash
curl -H "$AUTH" -H "Content-Type: application/json" http://localhost:8080/api/v1/analyses -d '{"ticker":"HRTA"}'
curl -H "$AUTH" http://localhost:8080/api/v1/analyses/{id}           # report (progress while running)
curl -H "$AUTH" -OJ http://localhost:8080/api/v1/analyses/{id}/pdf   # PDF
```

Cost is capped at **$0.20 per analysis** (`ANALYSIS_BUDGET_USD`); without stored documents the
research agent is skipped (no call). The DeepSeek calls of the screening and the analysis go to the
cheapest OpenRouter provider except `neracalab.screening.llm.provider-ignore` (`SCREENING_PROVIDER_IGNORE`,
default `OpenInference`, whose fp4 endpoint looped past OpenRouter's 60 s limit and ignored the answer
format); a call that fails transiently (stream reset, timeout, 408 / 429 / 5xx) is retried twice, and
an agent answer without strengths and concerns is asked again. The fact sheet of a company that reports in USD
(INDY, SMDR, RAJA, PTSN) is translated into IDR at one rate - the rate its latest stored price was converted with,
so the price is the IDX quote again (INDY: Rp 2,790) - and the report and PDF name the rate; ratios, margins and
growth rates stay those of the USD statements. Details: [`docs/v1_docs/ANALYSIS_DOCS.md`](docs/v1_docs/ANALYSIS_DOCS.md).

## Technical analysis

**Companies › Technicals** charts every stored listing, the IHSG index and the **Forex pairs and commodities**
(dropdown IDX / Forex / Commodities): candles with moving averages, Bollinger Bands, channels, ATR
bands, support / resistance zones, retracements, 52-week and all-time levels, a base range, corporate events and ARA / ARB
days, lower panes (volume, RSI, MACD, Stochastic, OBV, ADX, ATR %, relative strength vs IHSG, 12-1 month momentum), key
levels, volume by price and IHSG regime panels - and the **IHSG index** itself (search IHSG). Below the chart, a
**summary for each preset** (Murphy, Keith Gill, Paul Tudor Jones, Druckenmiller): the stance, the price to buy at,
the price to sell at, the stop and the thesis from the indicators and price patterns, by fixed rules (no AI model; the
same data always gives the same summary; "For information only. Not investment advice."). The backend computes every
indicator deterministically (ta4j 0.22.6 and custom code), rounds every level to a valid IDX price (tick sizes, lot 100;
the index to 0.01) and detects auto-rejection days with the limits in force on each day. The latest
**IndicatorSnapshot** of every listing (versioned JSON, [`docs/indicator-snapshot.md`](docs/indicator-snapshot.md)) is
the input of the summaries and of the technical agents planned next.

The page and its APIs read only the database: daily prices from `price_daily` (filled by the price ingestion), IHSG from
`index_daily` (filled by the IHSG ingestion on Ingestion › Price Ingestion and by the technical refresh) and dividends /
splits from `corporate_event` (filled by the technical refresh). Both jobs call the Yahoo
Finance chart API directly from Java (no `yfinance` package, no API key). Currencies and commodities come from
`instrument_daily` (Price Ingestion with the market Forex / Commodities). The presets are technical only: no macro
data (that is the Macro page); a currency or commodity is read through its own trend. TradingView only supplies the open-source chart library (Lightweight Charts™) that draws in the
browser - no data comes from TradingView.

| Endpoint (permission COMPANIES) | Content |
|---|---|
| `GET /api/v1/technical/markets` | the dropdown: IDX, Forex, Commodities |
| `GET /api/v1/technical/tickers?exchange=IDX&query=` | ticker search (IHSG listed as `type` INDEX; `exchange=FOREX` / `COMMODITY`: the currencies / commodities) |
| `GET /api/v1/technical/{exchange}/{ticker}/ohlcv?interval=D\|W\|M&range=1Y&adjustment=split\|total` | bars and ARA / ARB days |
| `GET /api/v1/technical/{exchange}/{ticker}/indicators?set=sma50,sma200,rsi14,...` | indicator series (`[time, value]`) |
| `GET /api/v1/technical/{exchange}/{ticker}/levels` | zones, retracements, swings, volume profile, 52-week / all-time levels, key levels table |
| `GET /api/v1/technical/{exchange}/{ticker}/snapshot` | the agent-ready snapshot |
| `GET /api/v1/technical/{exchange}/{ticker}/events` | dividends and splits for chart markers |
| `GET /api/v1/technical/{exchange}/{ticker}/summary` | the preset summaries: stance, buy / sell / stop prices, reward to risk, thesis, evidence (`{ticker}` = IHSG for the index) |
| `GET /api/v1/technical/market?exchange=IDX` | IHSG regime and breadth (technical only: no macro data) |
| `POST /api/v1/technical/refresh` (INGESTION) | load IHSG and corporate events from Yahoo Finance, recompute every snapshot (also nightly, 19:00 WIB) |

```bash
curl -X POST -H "$AUTH" "http://localhost:8080/api/v1/technical/refresh?exchange=IDX"   # first run: IHSG since 1990, events of every listing
curl -H "$AUTH" "http://localhost:8080/api/v1/technical/IDX/HRTA/snapshot"
curl -H "$AUTH" "http://localhost:8080/api/v1/technical/IDX/ANTM/summary"   # Murphy, Gill, PTJ, Druckenmiller: buy / sell / stop, thesis
curl -H "$AUTH" "http://localhost:8080/api/v1/technical/IDX/IHSG/ohlcv?interval=D&range=1Y"   # the IHSG index
```

Details: [`docs/v1_docs/TECHNICAL_DOCS.md`](docs/v1_docs/TECHNICAL_DOCS.md).

## Macro data

**Ingestion › Macro** collects the macro data of the Druckenmiller and Paul Tudor Jones views (requirements:
[`macro.md`](macro.md)). There are 49 series: 25 macro and 24 weather:
- **Indonesia:** BI rate, CPI, SBN 10Y, reserves, M2 (Bank Indonesia pages and SEKI tables, CNBC).
- **United States:** Fed funds, 10Y / 2Y, CPI and core CPI, Fed balance sheet, TGA, reverse repo, high-yield spread,
  breakeven, M2, VIX (FRED), the dollar index (Yahoo Finance).
- **Positioning:** gold, crude and the dollar (CFTC).
- **Four series without a source a program may read** (IDX foreign flows, SBN foreign ownership, Indonesia CDS, China
  PMI) take a CSV upload.
- **Weather - Global** (`GL_*`): El Nino / La Nina (NOAA's RONI and ONI, weekly Nino 3.4, NOAA's El Nino / La Nina
  chances 3 and 6 months ahead), the Southern Oscillation Index (monthly and 30-day, Long Paddock), the Indian Ocean
  Dipole (JAMSTEC), and the rainfall and drought of the other producers: Malaysia's palm oil, Australia's coal basins,
  India's monsoon.
- **Weather - Indonesia** (`ID_*`): the rainfall and drought of Sumatra's and Kalimantan's palm oil regions,
  Kalimantan's coal regions and Java's rice regions.
- Rainfall is monthly from CHIRPS v3.0 (1981 onward, regional means of the 0.05-degree grid, read with HTTP range
  requests); drought is the 3-month Standardized Precipitation Index (SPI-3) computed from the stored rainfall against
  its 1991 - 2020 normal. CHIRPS throttles bulk downloads, so a long fetch stores what it read, waits and continues by
  itself. Details: [`docs/v1_docs/MACRO_DOCS.md`](docs/v1_docs/MACRO_DOCS.md), section 1a.

How the data is handled:
- Every value is checked before it is stored (range, dates); large moves are listed as warnings.
- Each observation keeps the day it became public, so a snapshot never uses a figure published after its date.
- The jobs run in their own queue (type `MACRO`) and are listed with the others.

| Endpoint (permission INGESTION) | Does |
|---|---|
| `GET /api/v1/macro/series` | every series with its latest value, release date and state (up to date, behind, not fetched, failing, CSV upload) |
| `GET /api/v1/macro/series/{code}` | one series with its observations `[date, value, released]` |
| `POST /api/v1/macro/ingestions?code=US_10Y[&full=true]` | one series: **202** / **200** |
| `POST /api/v1/macro/updates` | "Update all macro data": every series whose next release is due |
| `POST /api/v1/macro/series/{code}/upload` | a CSV of `obs_date,value` (422 with the reason when rejected) |

The signals and regimes are described in [`docs/v1_docs/MACRO_DOCS.md`](docs/v1_docs/MACRO_DOCS.md), section 5.

**The Macro page** (sidebar › Macro, between Companies and Screening; permission COMPANIES) reads a country's index
through this data: Indonesia (the United States and China later), the index IHSG or LQ45 as a plain line, the macro
panel (the liquidity and risk regimes and a chart per series, each with a summary of what it says for Indonesian
equities), the Paul Tudor Jones, Druckenmiller, George Soros and Ray Dalio summaries (macro side: stance, thesis, buy
when / sell when) and the
conclusion: an investability score from 0 to 100 (six weighted parts), the verdict (investable / selective / not
investable now) and the action (buy, accumulate, wait, sell / reduce) with the buy and sell conditions met or not.
Fixed rules in Java, no AI model (`MacroOutlook`). A **Weather** section (`ClimateBoard`) shows the global and the
Indonesian weather apart - the El Nino / La Nina state, the IOD, NOAA's forecast, each region's rainfall in % of normal
and its SPI-3, Indonesia's risk (drought, dry risk, normal, wet risk, wet) and what it means for plantations, coal,
food inflation and the rupiah - and each of the four investors' reading of it; it is context with no vote (the scores
are the same with or without it, tested) until a backtest supports one. LQ45 (`^JKLQ45`) is stored with IHSG by the same index job.
The page reads as of today (Jakarta): USD/IDR is the latest close of the Forex price ingestion (Yahoo Finance `IDR=X`)
as soon as it is stored, and every chart names its source. Companies › Technicals reads no macro data: its presets and
panels are technical only.

```bash
curl -H "$AUTH" "http://localhost:8080/api/v1/macro/outlook?country=ID&index=LQ45&range=1Y"
curl -H "$AUTH"  http://localhost:8080/api/v1/macro/data/series                    # Macro › Data: the series
curl -H "$AUTH" "http://localhost:8080/api/v1/macro/data/series/US_10Y?range=5Y"   # one series' chart and statistics
```

**Macro › Data** (sidebar › Macro › Data, permission COMPANIES) shows every series of Ingestion › Macro as one large
chart chosen from a dropdown (grouped by country) over the same ranges: a line (net foreign buying on IDX as green / red
bars), the range's average, a zoom brush, the changes 1M - 5Y (rates in points, levels in percent, flows as sums), the
range's high, low, average and change, what the series is and where it comes from, and its 12 latest observations. A range
ends at the series' latest observation; more than 2,000 observations are drawn weekly. The weather series are grouped
apart (Weather - Global, Weather - Indonesia), drawn with their thresholds (El Nino / La Nina +-0.5, IOD +-0.4, SOI
+-7, drought -1), and a rainfall chart adds each month's 1991 - 2020 normal as a dashed line. Details:
[`docs/v1_docs/MACRO_DOCS.md`](docs/v1_docs/MACRO_DOCS.md), section 6b.

The outlook is cached in Redis (about 10 - 30 ms instead of 0.5 s; header `X-Cache`), cleared whenever index, macro,
commodity or currency data are stored and on every backend start (`neracalab.macro.outlook-cache`).

Details: [`docs/v1_docs/MACRO_DOCS.md`](docs/v1_docs/MACRO_DOCS.md), section 6a. The page also shows the commodities
and currency pairs with what each means for Indonesia (exports, imports, the rupiah, the yuan, the dollar, risk appetite;
the terms of trade), the rupiah against its Asian peers (USD/IDR's 3-month change beside the median of USD/CNY, USD/MYR,
USD/PHP, USD/INR and USD/KRW: weaker than the region is a pressure of Indonesia's own) and, in its right column, the latest AI macro analysis and the country's indexes.

**AI macro analysis** (sidebar › Macro › AI Analysis; permission COMPANIES): a background job like the AI stock
screening. A research agent (DeepSeek, ReAct with tool calling) reads the stored history of the macro series,
commodities, currency pairs (the rupiah, its Asian peers, EUR/USD, AUD/JPY) and IHSG / LQ45 and searches the country's macro documents (PDFs uploaded on Ingestion › PDF
Documents (RAG), only those published by the as-of date; refs D1, D2, ...); four macro agents - Paul Tudor Jones, Druckenmiller, George Soros and Ray
Dalio - each score how investable the country is (0 - 100), checked by a validator and a critic (Reflection) and
taught by earlier runs (Reflexion); Claude Opus 5.5 writes the synthesis (summary, bull / bear case, risks, what to
monitor, sector tilts, at most +-5 points). The weather goes into all of it: the research brief has a climate part,
every agent must give a climate view (else the validator rejects the reply, `NO_CLIMATE`), and the synthesis and the
PDF report have a climate section. Investability = 80 % the agents' mean (each 60 % its rules preset, 40 % the
AI) + 20 % the Macro page's rules score, with the verdict and the action of the rules. About $0.05 and 30 - 50 s per
analysis (budget $0.20). Indonesia now; the United States and China later.

```bash
curl -H "$AUTH" -H "Content-Type: application/json" -d '{"country":"ID","index":"IHSG"}' \
     http://localhost:8080/api/v1/macro/analyses
```

Details: [`docs/v1_docs/MACRO_ANALYSIS_DOCS.md`](docs/v1_docs/MACRO_ANALYSIS_DOCS.md).

## Portfolio

**Portfolio › Position** (sidebar › Portfolio, between Companies and Macro; permission COMPANIES) is the sheet Position of
`instruction/Position Portfolio.xlsx` in the app. You enter each stock's average price, shares and date of the first buy,
and the portfolio's cash and total investment; every other column comes from Companies › Fundamentals on each request:
last price and change, market and average value, G/L, the weights, BVPS, forward EPS (the latest filing made a year),
debt to equity, EV/EBITDA, PER, PBV, the dividend of this year (else last year) and its yield, the last filing, sector,
forward EBITDA, shares outstanding, market cap, total debt (total liabilities, as in the sheet), cash, EV, forward
operating profit and EV/OP; USD reporters in rupiah. The metrics: total cash, total investment, total profit and
percentage profit, average total, market total, profit market and percentage profit market; below the table the
allocation by sector (a donut and every slice's stocks with their weights). The table slides sideways with a scrollbar
above and below it or by dragging.

**Portfolio › Performance** is the sheet `tracking_performance` of the same workbook: a row per year (2022 - 2026) with
the start capital (the market value + cash at the end of the year before), the money put in, the cash, market value
and average value at the year end and the dividends - POT G/L = market value + cash - start capital - new investment,
POT G/L % = POT G/L / start capital, Deviden % = dividend / (market value + cash) - compared with IHSG and LQ45 over
the same calendar year (`index_daily`). One chart, as on Macro › Data, draws the change of the portfolio, IHSG and LQ45
since the last close of the year before the range (2022 - 2026, or one year) to the end of 2026; a bar chart puts the
years side by side. **Every IDX trading day at or after 17:00 WIB** (the end of the session) a snapshot of each
portfolio is saved to `portfolio_performance_daily`: market value, average value, cash, the profit or loss (of the
stocks, and the year's POT G/L so far) and IHSG / LQ45 with their change of the day and of the year - the schedule
runs every 15 minutes from 17:00 to 23:45 WIB on weekdays and saves a day once (also when the backend was down at
17:00), reading the stocks' closing prices and the day's index bars first; an exchange holiday is skipped. **Save
today** on the page does it at once (from 17:00). `PERFORMANCE_SCHEDULE_ENABLED=false` turns the schedule off.

**Portfolio › Analysis** recommends which stocks to sell, decrease, hold, increase or buy with the capital and how much
cash to keep, at most N stocks (default 25). The stocks to choose from: every company of Companies › Fundamentals (bulk)
or the ones selected; the steps: **fundamental only**, or **fundamental then technical** (the default). In order and
never combined: step 1 keeps the best Fundamental (Score), step 2 keeps, of those, the
best Technical (Score); the fundamental agent (DeepSeek) judges each business (PASS / FAIL), the technical agent
(DeepSeek) the timing of the stocks it passed (Reflection, Reflexion); half-Kelly sizes each idea; Claude Opus 5.5 builds
the portfolio; Java enforces the limits - at most 33% of the capital in one stock or one sector, at most N stocks, whole
lots, the cash never negative. Cost cap $0.75 per run (`PORTFOLIO_ANALYSIS_BUDGET_USD`); starting a run needs SCREENING.

**Intraday prices:** every 5 minutes on IDX trading days, from 09:00 to 16:20 WIB, the stocks held in any portfolio are
read from Yahoo Finance (5-minute bars, through the paced client) into `intraday_quote` / `intraday_bar`. During the
session the page shows the live price (green dot), the day's chart from open to close, the day's gain or loss per stock
and in total, and the IDX phase (session 1, lunch break, session 2, pre-closing, post-trading); it reads the portfolio
again every minute, and **Refresh** reads the prices at once. The positions and the daily prices are never written by
it. `INTRADAY_SCHEDULE_CRON=0 */3 9-16 * * MON-FRI` makes it every 3 minutes, `INTRADAY_SCHEDULE_ENABLED=false` turns
it off.

```bash
curl -H "$AUTH"  http://localhost:8080/api/v1/portfolio                        # positions, metrics, allocation, live
curl -H "$AUTH" -X POST http://localhost:8080/api/v1/portfolio/intraday/refresh # read the intraday prices now
curl -H "$AUTH"  "http://localhost:8080/api/v1/portfolio/performance?range=ALL"  # chart, years, snapshots (range ALL | 2022 ... 2026)
curl -H "$AUTH" -X PUT -H "Content-Type: application/json"      -d '{"startCapital":148975379,"newInvestment":0,"cash":27474186,"marketValue":291955200,"dividend":6029988}'      http://localhost:8080/api/v1/portfolio/performance/years/2025              # a year's row (DELETE removes it)
curl -H "$AUTH" -X POST http://localhost:8080/api/v1/portfolio/performance/snapshots # save today's snapshot (from 17:00 WIB; 409 before)
curl -H "$AUTH" -H "Content-Type: application/json" -d '{"mode":"BULK","maxStocks":25,"addedCapital":0}' \
     http://localhost:8080/api/v1/portfolio/analyses                            # start an AI portfolio analysis (202)
curl -H "$AUTH"  http://localhost:8080/api/v1/portfolio/analyses/<id>           # its report
```

Details: [`docs/v1_docs/PORTFOLIO_DOCS.md`](docs/v1_docs/PORTFOLIO_DOCS.md).

## Quant

Sidebar › Quant (between Companies and Portfolio, permission COMPANIES): **HMM** - hidden Markov model regimes trained by the Java backend (EM with the same random starts as hmmlearn, so the fits equal the research notebooks'), used as a BUY / HOLD / SELL signal on IHSG, LQ45 or any stock and backtested against buy-and-hold and SMA 200 (quarterly walk-forward, filtered probabilities, 0.25% costs, 2016 to today, robustness grid); **GARCH** and **Backtest** come later. Research only: no score uses it. The first run of a model trains its fits (~50 s), later runs reuse them (`quant_hmm_fit`).

```bash
curl -H "$AUTH" http://localhost:8080/api/v1/quant/hmm/models                     # the HMM models
curl -H "$AUTH" -H "Content-Type: application/json" -d '{"model":"ENSO_HMM","asset":"IHSG"}' \n     http://localhost:8080/api/v1/quant/hmm/runs                                   # train (202)
curl -H "$AUTH" http://localhost:8080/api/v1/quant/hmm/runs/<runId>               # status, then the result
```

Details: [`docs/v1_docs/QUANT_DOCS.md`](docs/v1_docs/QUANT_DOCS.md).

## Frontend

Next.js web app in `frontend/` with the
[shadcn-fintech](https://github.com/abderrahimghazali/shadcn-fintech) theme (MIT). Requires
Node.js 20.9+ and a running backend.

```bash
cd frontend
npm install
cp .env.example .env.local    # only if the backend is not on http://localhost:8080
npm run dev                   # http://localhost:3000
```

| Page                             | Content                                                                                                                                                            |
|----------------------------------|--------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| `/companies?exchange=IDX`        | Companies dropdown (Fundamentals, Technicals, Registration, Ownership (>=5%), Ownership (>=1%)); Fundamentals: companies of an exchange: exchange filter, search, sector filter, sortable table (Sector / Industry, Fundamental (Score), Technical (Score), Periods, ...), summary tiles        |
| `/companies/IDX/HRTA?tab=technical` | a company's Technical (Score) tab: the four technical agents scored 0 - 100 and their overall, each agent's buy / sell / stop, thesis and evidence (Fundamental (Score) is `?tab=quant`) |
| `/quant/hmm`, `/quant/hmm/{id}`  | Quant › HMM: the HMM models, Train a model (model, IHSG / LQ45 / a stock, basis, robustness), the runs; a run: model summary, backtest (growth of 1, results by period, regime timeline), regimes, robustness, distribution, Q-Q and tail risk. `/quant/garch`, `/quant/backtest`: later |
| `/portfolio`                     | Portfolio › Position: metrics, Live card (IDX phase, today's change, Refresh), positions with the Fundamentals columns and the day's intraday chart, allocation by sector |
| `/portfolio/analysis`, `/portfolio/analysis/{id}` | Portfolio › Analysis: the form (most stocks to hold, all companies or selected ones, capital to add), the runs; a report: summary, recommendations (sell / decrease / hold / increase / buy, target weights, trades in lots), sectors and cash before / after, the limits checked, the steps, the stocks analysed and left out, cost |
| `/portfolio/performance`         | Portfolio › Performance: range (2022 - 2026 or one year), the portfolio vs IHSG and LQ45 on one chart to the end of 2026, the years side by side and in a table (editable), the daily snapshots saved at 17:00 WIB (Save today) |
| `/companies/technicals`          | Technicals: candlestick chart (TradingView Lightweight Charts; palm oil and the monthly series as a plain line of the close) with overlays, levels, events, ARA / ARB days and lower panes; exchange or market (IDX, Forex, Commodities), ticker / currency / commodity search, interval, range, price basis, indicator presets (Murphy, Keith Gill, PTJ, Druckenmiller) with a summary of each below the chart (stance, buy / sell / stop, thesis); the IHSG and LQ45 indexes (search IHSG or LQ45; LQ45 is compared with IHSG); key levels, snapshot, volume profile and IHSG regime panels (technical only, no macro); PNG / CSV export. Settings saved per user and in the URL |
| `/macro?country=ID&index=IHSG`   | Macro: country (Indonesia; US and China later) and index (IHSG, LQ45) dropdowns, range; the index as a plain line; the macro panel (liquidity and risk regimes, a chart per series with a summary); Paul Tudor Jones, Druckenmiller, George Soros and Ray Dalio summaries (macro side: stance, buy when / sell when); the conclusion (investability score 0 - 100, verdict, action, the buy / accumulate / sell conditions met or not, what would change the call) |
| `/credits`                       | third-party notices (TradingView Lightweight Charts™)                                                                                                             |
| `/companies/{exchange}/{ticker}` | company detail in tabs: overview (KPIs, charts, data coverage), income statement, balance sheet, cash flow, segments, metrics, valuation (incl. forward EPS: the period's profit to the parent made a year, Q1 x 4, H1 x 2, 9M x 4/3, FY x 1, and BVPS), market & shares, filings; a company reporting in USD gets a **USD \| IDR** toggle (statements and segments at the period's closing / average USD/IDR rate, valuation rows at the close of their date, share counts never converted) |
| `/screening`                     | Screening dropdown (like Ingestion), Fundamental (All): exchange, market cap, top N, investor agents (multi-select); saved screenings |
| `/screening/selected`            | Fundamental (Selected): stocks chosen from the companies table (search, multi-select), top N, investor agents; saved screenings of selected stocks |
| `/screening/selected/{id}`       | report of a screening of selected stocks (same content; the selected stocks and their flags shown) |
| `/screening/{id}`                | screening report: progress, executive summary, ranking with per-agent scores, stock details (news, reasoning, reflection), funnel, token usage, PDF download |
| `/screening/technicals`          | Technicals (All): AI technical screening of a market-cap tier (Large / Mid / Small cap), top N, the four technical agents (Keith Gill, Murphy, Paul Tudor Jones, Druckenmiller); saved technical screenings |
| `/screening/technicals/selected` | Technicals (Selected): stocks chosen from the companies table, read from their stored daily prices; saved technical screenings of selected stocks |
| `/screening/technicals/{id}`, `/screening/technicals/selected/{id}` | technical screening report: progress, market (IHSG vs SMA 200, breadth), executive summary, ranking with action, buy / sell / stop loss, reward / risk and per-agent scores, stock details (trade plan, key technicals, every agent's view, plan, reflection and rules summary), funnel, token usage |
| `/screening/analysis`            | Analysis: one stock of the companies table (with its stored data) and the investor agents; saved analyses (10 per page: 5 / 10 / 20 / 50) |
| `/screening/analysis/{id}`       | analysis report: progress, overall score and cost, executive summary (bull / bear case, risks), every agent's view, research brief with its excerpts and ReAct steps, key figures, data used, notes, token usage, PDF download |
| `/ingestion/xbrl`                | Ingestion dropdown (like the Admin Center), IDX XBRL: upload an `.xlsx` financial statement (`/ingestion` opens this page) |
| `/ingestion/prices`              | Price Ingestion: fetch daily prices of one company (exchange / ticker dropdowns), or of one currency / commodity (market Forex / Commodities); on the right, update every company of the exchange (or every currency / commodity) to today and ingest the IHSG index |
| `/ingestion/macro`               | Macro: "Update all macro data to today", the series per region with their source, latest value, state and actions (fetch, full history, CSV upload, history chart) |
| `/ingestion/screening-data`      | Screening Data IDX: update the screening data (Yahoo Finance ETL) |
| `/companies/registration`        | Registration: the directors' and commissioners' shares month by month from the monthly registration reports, in the manner of openinsider.com: tickers, transaction (all, buy, sell, buy or sell), title, months; holdings by month of one ticker |
| `/ingestion/rag-pdf`             | PDF Documents (RAG): upload a `.pdf` of a company (left; exchange, company and document type: Financial Statement or Registration) or a macro `.pdf` of a country (right) into the pgvector store; stored documents of the companies and macro documents of a country (10 per page: 5 / 10 / 20 / 50), each with a search test |
| `/companies/ownership`           | Ownership (>=5%): the shareholders of more than 5% of every IDX company day by day from KSEI's daily lists: highlights of a day, the latest or any stored day (largest buys / sells, crossed / fell below 5%), tickers, investor, transaction, local / foreign, days, order by change (shares or percentage points, ascending or descending); one ticker's holders day by day with their accounts; an investor's companies |
| `/companies/ownership-one-percent` | Ownership (>=1%): the shareholders of more than 1% of every IDX company month by month from KSEI's monthly lists: highlights of a month (largest buys / sells, new / no longer above 1%, renamed / blocks moved, investors in the most companies), tickers, investor, transaction, local / foreign, investor type, months, order by change; one ticker's holders by investor and by type, month by month (at most 7 months at a time); an investor's companies |
| `/ingestion/rag-excel`           | Excel Documents (RAG): exchange (IDX - Indonesia Stock Exchange), document type (Ownership (>=5%), Ownership (>=1%)), one or more `.xlsx` lists; stored lists of each type (buys, sells, crossed / fell below 5%; new / no longer above 1%, names changed), the companies' ownership documents with a search test |
| `/ingestion/rag-news`            | News (RAG): store the news of an IDX company for a date range (presets or custom); stored articles (10 per page: 5 / 10 / 20 / 50) and a search test |
|                                  | Every Ingestion page ends with the jobs table: it opens on the page's own job type (tabs for the others and "All"), 10 jobs per page (5 / 10 / 20 / 50) |
| `/login`                         | username / password login (every other page needs it)                                                                                                             |
| `/admin/users`, `/admin/roles`   | Admin Center (`ADMIN`): add, view, update and delete users and roles                                                                                               |
| `/profile`                       | own profile: picture, address, phone, date of birth (username and email are read-only)                                                                             |

Pages fetch the backend in Server Components (`NERACA_API_URL`, server-side only), so the
backend needs no CORS setup. The login stores the session token in an httpOnly cookie; the
Next.js server sends it to the backend as a bearer token, and the sidebar shows only the pages the
user's permissions allow. Every Ingestion page shows the live table of every job (details, file
download). The ingestion pages' uploads, price requests, job polling and file
downloads go through Next.js Route Handlers (`src/app/api/`), so the browser never calls the backend
directly either. Details: [`docs/v1_docs/FRONTEND_DOCS.md`](docs/v1_docs/FRONTEND_DOCS.md).

## Tests

The backend tests need the Postgres on localhost:5432 (the full stack, or
`cd backend && docker compose up -d postgres redis`).

```bash
(cd backend && ./mvnw test)                      # 1,098 tests
(cd frontend && npm run lint && npm run build)   # type check, lint, production build
```

The full backend suite takes 21 - 28 minutes (2026-12-04: 1,098 tests in 204 classes, 23 min 41 s, all passing after one stale SMDR rate fixed; the
slowest are `DerivedDataRefreshTest` 8 min 53 s - the refresh of every company, ~1,020 with periods since the ICMD import -
`OnePercentRepositoryTest` 89 s, `TechnicalScoreBoardTest` 62 s, `AnalysisControllerTest` 49 s). `PacedHttpClientPaceTest` measures request
starts in milliseconds and can fail once under a busy machine (2026-11-08: one gap of 64 ms against 85); run it again
alone before looking further. Run it while the backend is quiet (no upload or price job: the tests share the
live database) and one run at a time; a run past 30 minutes or with no test class finishing for 13 minutes is stuck -
look at the running test with `jstack <surefire pid>`. Before a new run make sure no Maven / surefire `java` process of an
earlier, interrupted run is still alive (2026-11-05: an orphaned fork held 2.5 GB and the `target` folder).

Many tests read the IDX workbooks and PDFs in `data/`, which is kept locally and not pushed
(`.gitignore`). In a clone without it those tests are skipped (JUnit assumption), not failed; put the
files back in `data/` to run them.

`FilingMapperHrtaTest` maps the six HRTA filings and compares every field with the validated seed
data; `FilingMapperLegacyTemplateTest` maps the pre-2023 INDF FY2022 filing and compares it with the
FY2022 comparatives of the FY2023 filing; `IngestionRepositorySegmentsTest` checks that a period's
own filing replaces its whole revenue breakdown (rolled back); `IngestionVerifierOverdraftTest` checks that
GGRM's cash net of bank overdrafts (FY2022, FY2024, FY2025) is accepted as filed, `IngestionVerifierDepositsTest`
that PWON's cash including deposits (FY2022 .. 2026-II) is;
`IngestionAgentRetryTest` that a model call is retried after a read timeout but not after a
permanent error; `IngestionAgentModelTest` that every ingestion request names the configured model
(Spring AI's own default would be `gpt-5-mini`). Both take the model from the configuration, not from
Java code: `ConfiguredChatModel` resolves `spring.ai.openai.chat.model` of `application.yaml` with
`OPENAI_MODEL` from the environment, else `backend/.env`, else the `application.yaml` default; `PriceIngestionServiceTest` also converts a listing quoted in another currency and
`EcbFxRateProviderTest` parses a real ECB (Frankfurter) response; `FilingMapperIndySharesTest`
derives INDY's share count from the FY2023 EPS and no count from the other INDY filings;
`FilingMapperInfrastructureTest` maps the five SMDR filings (Infrastructure Industry taxonomy);
`FilingMapperPropertyTest` the three CBDK filings (Property and Real Estate Industry taxonomy: real estate assets as
inventory, investment properties as capex, a restated FY2024);
`FilingMapperFinancialTest` maps the five BNGA, five BMRI, four BTPN and five BRIS filings (Financial and Sharia Industry
taxonomy, banks; BMRI's insurance claims shown for information; BRIS's syirkah share filed negative is a cost); `ReclassificationTest` that the agent can revise its own
classification while the column still fails;
`FilingMapperWifiTpiaTest` the WIFI cash flows (a financing total that leaves out the dividends, amounts entered
twice, a 3 rupiah slip) and TPIA's self-contradicting comparatives; `FilingMapperRiseSmbrTest` an FX effect the filed
cash roll-forward leaves out (RISE) and SMBR's comparative that counts investing flows twice; `IngestionVerifierSegmentsTest` a refused comparative
breakdown of a period already stored as a note; `FilingMapperAsgrTest` the ASGR and SIMP filings (full amounts under an "In Million" label, an amount reported twice,
EPS filed in millions, revenue not tagged); `StatementGapFillTest` that comparatives only fill empty fields; `ShareSplitTest` the split adjustment in both upload orders (EPS, balance sheet shares, share snapshots); `FilingMapperBbriTest` BRI's repeated comparative lines; `FilingMapperTinsTest` the TINS filings (residual lines outside the filing's totals, a workbook without current-year figures, a loss per share without its sign); `FullTextExtractorTest`, `IngestionServiceFallbackTest` and `FullTextExtractionDatabaseTest` the full-text extraction (row references only, checks and corrections, when it takes over, stored with the standard steps, its own model and reasoning effort (Sonnet 5.5 refuses reasoning switched off), a row of a notes sheet leaves the field empty, no gross profit for a profit or loss by nature - NSSS, profit from operations asked for again when left empty - MSIN) and the error log (with the failed model calls); `IngestionUsageRecorderTest` and `IngestionJobCostTest` the model cost of an upload (every call recorded with its stage, model, tokens and reported cost; a failed attempt and its retry; the sums per job and per stage and model); `FilingMapperWebSharesTest` also a published share count checked against the EPS of a profit or loss by nature; `FilingMapperMikaTest` a segment line the breakdown's own total leaves out (MIKA); `FilingMapperAuditedTickersTest` the MAPA, ULTJ and BBCA findings (split on two bases, treasury stock, lines filed as 0); `JobWorkerPoolTest`, `JobWorkersConfigurationTest`, `FinancialStatementQueueWorkersTest` and `CompanyWriteLockTest` the ingestion workers (five jobs at the same time, `neracalab.jobs.workers`, filings of one company together with their write steps one at a time); `FilingMapperCekaTest` the five CEKA filings; `FilingMapperEpsTest` the EPS checks and the MYOR, NCKL, PTSN filings;
`PresetSummariesTest` the preset summaries (valid IDX prices, stop < buy < sell, the trend rules, determinism; a currency pair read through its own trend; no macro data); `IndexIngestionServiceTest`, `PriceUpdateServiceTest` and `PriceUpdateControllerTest` the IHSG ingestion and the update of every company to today;
`InstrumentIngestionServiceTest`, `BarCleanerTest`, `WorldBankPinkSheetClientTest`, `ImfPcpsClientTest` and `MarketControllerTest` the Forex and commodity prices (the last completed day by the market's zone, the bad prints of the real USD/IDR and USD/JPY histories and those the thresholds of the seven pairs of 2026-10-23 were set on, the 9 currency pairs in order, coal monthly from the World Bank workbook - downloaded once for every monthly commodity of an update, palm oil in ringgit as CPO=F x MYR=X, the markets API, a Forex close outside its own range dropped and filled with the ECB rate - an ECB failure never fails the job); `PacedHttpClientPaceTest`, `PacedHttpClientAheadTest` and `PricePropertiesBindingTest` the Yahoo pace (8 at once, 150 ms apart, one at a time after a 429; the throughput settings bind); `CompanyCurrencyConversionTest` the USD \| IDR rates of a USD reporter (SMDR);
`MacroSourceParsersTest`, `MacroSeriesTest`, `MacroIngestionServiceTest`, `MacroSignalsTest` and `MacroControllerTest` the macro data (FRED, CNBC, CFTC, the Bank Indonesia form and export, a SEKI table; release dates; the checks before storing; revisions; point in time; the regimes; the CSV upload);
`MacroOutlookTest` and `MacroOutlookControllerTest` the Macro page (the rules: not investable / investable / accumulate below the 200-day average, the panels' tones, derived series, point in time, missing data; the API and its refusals); `MacroSeriesChartTest` and `MacroDataControllerTest` Macro › Data (window, kinds, flow sums, weekly drawing, the stored series); `IndexIngestionServiceTest` also LQ45 with IHSG;
`MacroAnalysisControllerTest`, `MacroAnalysisRulesTest` and `MarketBoardTest` the AI macro analysis (end to end with a scripted model: research with tools and a search in the macro documents published by the as-of date, four agents, synthesis, scores, PDF; an active analysis not queued twice; point in time, flows summed per month, stored highs and lows, the document search's refs and limits, the validator's rules, the blend and the action; the commodities board for Indonesia, the yuan, the dollar and risk appetite, the rupiah against its Asian peers; a pair's code as the model writes it);
`IdxRulesTest`, `IndicatorEngineTest`, `StructureTest`, `SnapshotCalculatorTest` and `TechnicalControllerTest` the technical analysis (IDX tick sizes and auto rejection, indicators against reference formulas, pivots / zones / retracements / volume profile / base, the snapshot schema on 300 real days of HRTA, SMSM and MYOR, every API; a currency pair's `tickSize` in the bars' header);
`JobDeadlineTest` and `UploadJobTimeoutTest` the 5-minute job limit; `ModelSpeedSettingsTest` reasoning off on the
wire and the per-call timeout; `DeterministicFinisherTest` a run finished without the model;
`IngestionVerifierOverdraftTest.theFy2021ShortTermLoansRowIsDebtAndExplainsTheOverdrafts` the FY2021 template's 'Short-term loans' as short-term debt (BAUT, SKLT, CLPI); `FilingMapperRightOfUseTest` right-of-use assets presented within PP&E (SGRO, KING, OBAT, UDNG, JPFA FY2025; HELI, IATA, FISH not disclosed); `FullTextExtractorTest.withoutANoteTheCostALaterFilingsNoteStoredIsKept` a FY2021 by-nature filing keeps the cost a later filing's note stored (SSMS); `IngestionVerifierRoundingTest.aBreakdownThatIsTheRevenueRoundedToAMillionIsANote` (TRST FY2021); `SoulSharesTest` V1.0.51 (SOUL after its IPO);
`FilingMapperCassTemplateTest` a workbook on the 2025 template (sheet names ending in `m`, CASS 9M 2026); `KseiRegistrySharesTest` the 16 share counts of V1.0.64;
`FilingMapperColumnEpsUnitTest` a comparative EPS filed in the rounding unit read in it (BJTM 9M 2025, AGRO H1 2025), an EPS giving more shares than any listed company has not stored (BJBR 9M 2025), a pre-IPO EPS kept (MORA FY2019) and no non-current assets where total assets = current assets (AIMS FY2019); `FullTextExtractorTest.aProfitAfterTaxIsNotStoredAsTheProfitBeforeTax` (ASGR FY2020); `MkntSharesTest`, `HillSplitTest`, `EltySharesTest`, `CmnpSharesTest` the data scripts V1.0.55 - V1.0.58;
`IngestionServiceUnitTest` a workbook's unit proven by the stored prior year end (IMJS FY2024), a workbook declaring thousands over full amounts read in full when the stored figure of its period end proves it (PURE FY2019) and par-derived share counts contradicting the stored count of the same date dropped (IPCC 9M 2026); `KoinHillSharesTest` V1.0.45 (KOIN, HILL, FLMC from share capital and KSEI); `FilingMapperSecuritiesTest` brokers read in the IDX Securities taxonomy (PADI, TRIM share counts); `FilingInfoTickerTest` a numeric 'Entity code' takes the ticker of the IDX file name (TIRA FY2025); `BalanceSheetPartsTest` a comparative's part never breaks a balanced balance sheet (PNBN FY2022); `VivaBalanceTest` V1.0.47; `ShareCapitalCountsTest` V1.0.48 - V1.0.50 (share capital / par = KSEI, par Rp 1 counts corrected, PBSA's split); `FilingMapperEpsCellTest`, `FilingMapperTabarruTest`, `IngestionVerifierOverdraftTest`; `IngestionAgentFastPathTest` a cleanly mapped filing stored without the agent (HRTA H1 2026: no model call; new segments named by one call), filings with a failed check or by nature not for it; `DerivedDataRefreshTest.theRefreshOfOneCompanyLeavesWhatTheScriptComputes` the per-company refresh equal to V1.0.6 for every derived row of every company; `PacedHttpClientAheadTest` an upload's Yahoo request before the waiting price requests; `MarketInstrumentSequenceTest` V1.0.26 draws no sequence value on a restart (the SMALLSERIAL had run out);
`IngestionToolsSegmentsTest` a later filing's breakdown of a restated revenue never stored beside the period's own revenue (BMHS FY2023, BHIT FY2024; INPP's breakdown in millions kept); `BmblBoatSharesTest` and `ShareCountCorrectionsTest` the share counts of V1.0.43 / V1.0.44 (BMBL, BOAT, MSIN, SMGA, RMKE's split, WIFI, INET, PACK);
`FilingMapperCashRoundingTest` a cash roll-forward one rupiah off (ALMI, ARTI, ASHA) and a cash flow section whose only line is 0 (AMMS); `FilingMapperAmortizationTest` no amortization from the intangibles roll when the goodwill halved (PTRO, CUAN); `IngestionVerifierInsurerDepositsTest` an insurer's time deposits counted as cash (AMAG); `IngestionVerifierRoundingTest.endingCashOneUnitApartIsANote` one rounding unit between ending cash and balance-sheet cash (BATA, BBLD);
`FilingMapperWebSharesTest` and `WebShareCountsTest` the Yahoo Finance share counts (only counts that fit the filing's EPS; a count carried to a date the website does not publish when share capital is unchanged, there is no treasury stock and the EPS confirms it - BBCA FY2021); `FilingMapperAdroTest`, `IngestionVerifierRoundingTest` and `FilingMapperAdmrArtoBrmsTest` the filings behind the error log of 2026-10-18 (ADRO: revenue from the breakdown when only gross profit is tagged; UNTR: ending cash with decimals within the filing's unit; ADMR: lines with decimals outside a rounded total; ARTO: syirkah funds from their lines; BRMS: EPS filed per 1,000 shares); `FilingMapperCoinDewaEnrgHealTest`, `FullTextExtractorTest` and `IngestionVerifierRoundingTest` the filings behind the error log of 2026-10-19 (COIN: a final tax deducted twice; DEWA: 'Other income' inside 'Other gains (losses)'; ENRG: one amount on two lines a unit apart; HEAL: a tax expense filed as a benefit; ESSA: a cash roll-forward that contradicts itself, still refused; BUVA: share counts from the par value of a filing by nature when no published count fits; GMFI, KRAS: no rupiah par value for a share capital in dollars; EXCL, BUVA: revenue is the 'Sales and revenue' row, from the breakdown where the row is empty; EXCL FY2022: a breakdown with decimals within the filing's unit); `FilingMapperItmgMdkaMedcHrumTest`, `FullTextExtractorTest` and `IngestionVerifierRoundingTest` the filings behind the error log of 2026-10-21 (ITMG FY2023: full amounts the EPS does not tell apart; ITMG, MDKA H1 2025: 'Other gains (losses)' inside a residual line of its direction; ITMG H1 2025, MDKA H1 2026: one column's EPS a power of ten off, told by the published counts; MEDC, HRUM: a discontinued EPS row that is no such EPS, while UNVR, EMTK, MPMX and KRAS keep theirs; MEDC FY2022: a balance sheet 0.30 USD apart; ISAT, PGEO: operating income and expenses by nature); `FilingMapperKetrLppfTest`, `FullTextExtractorTest` and `IngestionVerifierOverdraftTest` the filings behind the error log of 2026-10-22 (KETR FY2024: 'Finance income' filed again within 'Other income'; LPPF FY2023: rows left off the face of the balance sheet are not stored as 0, and overdrafts within the stored short-term debt; MNCN H1 2026: an expense by nature named as cost of revenue is an operating expense); `FilingMapperPtroBnbrTest` the filings behind the error log of 2026-10-25 (PTRO FY2024 and H1 2025, BNBR H1 2025: one line outside a restated comparative's profit before tax); `TechnicalScreeningRulesTest`, `TechnicalScreeningControllerTest` and `ListingPriceServiceTest` the AI technical screening (trade plans rounded to IDX ticks and checked, the validator's rules, the synthesis' plans and fallback, Stage 1 of a tier on the IDX fixtures, the chart dossier; the API and a whole run of three companies with a scripted chat model (every call metered); the price history: first load, incremental update, re-adjustment, rate limit); `FilingMapperWebSplitsTest` the filings behind the notes of 2026-10-16 (BKSL: a par value only one column's EPS fits; CUAN, DSSA: published counts on the count of before a later split; BUKA, DSSA: a period-end count after a buyback); `IngestionServiceCurrencyTest` that a filing in another currency than the company's stored data is refused (CUAN's IDR FY2023); `CompanyControllerTest` and `TechnicalControllerTest` also the IDX quote of a USD reporter (Rp 540.00, not 539.9999); `PricesAfterUploadTest` and `FinancialStatementQueueWorkersTest` the prices queued for the company of a stored filing; `FilingMapperTuguMoliCnmaTest` the filings behind the error rows of 2026-10-14 (TUGU, an insurer: Insurance Industry taxonomy, share counts, EPS unit; MOLI: EPS in other units per filing, no false split; CNMA: depreciation by order of liquidity); `FilingMapperTotlMidiTest` the filings behind the error rows of 2026-10-13 (TOTL: one segment filed on several lines of one kind; MIDI: a deconsolidation line the filed ending cash excludes); `FilingMapperErrorLogTest` the filings behind the error rows of 2026-10-11 (proforma equity, an amount on two lines, the EPS unit of a filing by nature, every filing of eight new companies without a failed check) and `DerivedDataRefreshTest` the refresh of the derived data (seconds, the same rows, requests that waited are served by one run);
`SmdrShareSeedTest` and `BngaShareSeedTest` check the SMDR and BNGA share-count scripts (fill once, never replace a stored count); `ShareSplitTest` the share splits (also that a split-adjusted USD EPS keeps its decimals: RAJA 0.0054 / 5 = 0.00108); `SameAsStoredTest` that filing values are compared at the stored column scale
(INDY's 16-decimal USD EPS); `BackendApplicationTests` starts the application context. `CompanyControllerTest` calls the
exchange and company APIs against the HRTA seed data, `CompanyUniquenessTest` checks that a
second, lower-case, padded or exchange-less company row is rejected and that the ingestion upsert
keeps one row, and `CompanyCodesTest` covers ticker / exchange normalisation. Uploading all six
HRTA filings through the endpoint into an empty database reproduces the seed data exactly (see
`docs/v1_docs/AI_INGESTION_DOCS.md`, section 5). `PriceIngestionServiceTest` ingests stubbed prices
into HRTA (rolled back) and checks the new rows and valuation, the re-adjustment re-fetch, the
intraday cutoff and that the company-scoped valuation SQL matches `V1.0.6`; `PriceIngestionQueueTest`
covers the 429 back-off, `YahooPriceProviderTest` parses a real Yahoo response, `YahooSessionCloseTest` the
session close taken from the quote (real TLKM.JK / `^JKSE` responses of 2026-11-03 without a close).
`AuthControllerTest`, `AccessControlTest` and `EndpointAccessRulesTest` cover login, sessions and
the permission of every API; `AdminUserControllerTest`, `AdminRoleControllerTest` and
`ProfileControllerTest` the user, role and profile rules (see `docs/v1_docs/AUTH_DOCS.md`).
`FinancialStatementUploadTest` (AI agent mocked) checks the asynchronous upload: immediate 202, the
background job and its recorded stages, one stored file per checksum reused on re-upload, wrong
files rejected without storing, the job list filters and pages (`limit` / `offset`, `total`) and the file download (identical bytes, the
name of each upload). `PriceIngestionControllerTest` also checks that price jobs are recorded in
`ingestion_job`. The tests delete the job rows they create.
Screening: `NewsParsersTest` (excerpts of the four news sites' headline lists), `YahooFundamentalsClientTest`
(saved Yahoo responses, the quote batch of the fallback universe, the currency of the fundamentals), `QuantScreeningTest` (metrics, scorecards, funnel, shortlist; selected stocks:
flagged and excluded stocks; a company reporting in USD: converted metrics, fiscal years in IDR, unknown without a rate),
`ScreeningAgentsTest` (scripted model: options, cost metering and budget, ReAct with a tool call,
reflection critic, synthesis rules), `FundamentalRepositoryTest` and `ScreeningControllerTest`
(pipeline mocked: validation, job, report, PDF; selectable companies, selection validation, runs by scope); see `docs/v1_docs/SCREENING_DOCS.md`, section 9.
RAG: `TextChunkerTest`, `EmbeddingClientTest`, `PdfTextTest` (the HRTA FY2025 PDF), `NewsCollectorTest`
(date range and paging on saved pages, only the news sites read), `RagNewsIngestionTest`, `NewsRetryTest` (passing failures of the news sites retried), `RagRepositoryTest` (pgvector store and cosine search, macro documents of a country by publication date, rolled back)
and `RagControllerTest` (a company PDF and a macro PDF of Indonesia through the worker into the store with stub
embeddings, validation, the United States and China not available yet, permission); `IngestionJobTypeConstraintTest` that every script re-creating the job-type check lists every job type; `XbrlDocumentTextTest`, `XbrlRagServiceTest` and `FinancialStatementQueueWorkersTest` the uploaded workbooks in the vector store (HRTA FY2025's sheets, headings, rows and chunks; stored as an XBRL financial statement, listed and searched apart from the ownership documents, not embedded twice, nothing stored for an unknown company or a failing provider; the upload job's outcome never changed by it); see `docs/v1_docs/RAG_DOCS.md`, section 7.

Company profiles and Quant Score: `IdxProfileParserTest` (the IDX list, detail and collector files, boards, dates, both number
notations), `DividendHistoryTest` (yield on the cum-date close, split basis, IDX + Yahoo as one row, USD reporters in
rupiah, cash / declared / trailing payout), `CombinedProfileTest` (filings first, Yahoo for the gaps) and
`CompanyProfileControllerTest` (upload, Profile tab, status, scorecards of HRTA, BBCA and AADI, rolled back) and
`QuantScoreBoardTest` (the company list's column: every company's overall equal to its Fundamental (Score) tab, kept in memory; the list shows the board stored by the last "Refresh scores" and computes nothing); see
`docs/v1_docs/COMPANY_PROFILE_DOCS.md`, section 5.
Technical (Score): `TechnicalScoreTest` (0 - 100 per agent, the overall, the stance bands, the summary, the real HRTA
summaries) and `TechnicalScoreBoardTest` (every IDX company's overall and stance equal to its tab, from memory the second
time, both APIs); see `docs/v1_docs/TECHNICAL_DOCS.md`, section 10.
Portfolio: `PortfolioTest` (every column against the Fundamentals, the sheet's formulas and metrics, a USD reporter in
rupiah, one portfolio per user, the API's refusals), `PortfolioDividendTest` (this year's dividends else last year's,
split basis, IDX vs Yahoo, the allocation), `IdxSessionAndYahooParseTest` (the IDX phases, Yahoo's intraday chart) and
`IntradayTest` (the session as the last price with the day's change, no second fetch within a minute, the schedule only
during the session, positions and daily prices unchanged; Yahoo stubbed), `PerformanceTest` (the sheet
tracking_performance's POT G/L, POT G/L % and Deviden %, the start capital from the year before, IHSG / LQ45 of the
calendar year, the chart's chained years to the end of 2026, the 17:00 snapshot: not before 17:00, not on a weekend or an
exchange holiday, once a day, its figures against Position and index_daily, the API's refusals; Yahoo stubbed); see
`docs/v1_docs/PORTFOLIO_DOCS.md`. `PortfolioAnalysisRulesTest` and `PortfolioAnalysisControllerTest`: Portfolio ›
Analysis (the steps in order, half-Kelly, the 33% limits, lots, the fallback, the validators; a whole run with a scripted
model).
Quant › HMM: `HmmTrainerTest` (numpy's `RandomState` and `dirichlet`, scikit-learn's k-means centres and hmmlearn's
single-seed fits against exported reference values; the normal / skew / kurtosis / Jarque-Bera helpers against scipy),
`EnsoNotebookParityTest` (the 44 quarterly fits trained in Java equal research notebook 9's to 2e-12; every monthly
regime, daily exposure and results figure of notebooks 9 and 10) and `HmmAnalysisTest` (a whole run against notebook
9's results, return by regime, distribution and tail-risk CSVs; the result is valid JSON); no database, ~15 s; see
`docs/v1_docs/QUANT_DOCS.md`, section 3.
Analysis: `AnalysisAgentsTest` (scripted model: research only with documents, ReAct with a vector-store
search, invented refs dropped, tool limits, synthesis bounds and fallback, fact sheet, also translated into IDR for a USD reporter) and
`AnalysisControllerTest` (HRTA end to end on its stored statements and PDF chunks with a model answering
by role: report, usage per stage, paging, PDF, validation); see `docs/v1_docs/ANALYSIS_DOCS.md`, section 8.
`ScreeningAgentsTest` also covers the shared gateway: OpenInference ignored in the provider routing, a stream
reset retried (every attempt recorded), the retry limit, no retry of a refused request, and an answer without
strengths and concerns asked again.

The tests start the application, whose startup marks ingestion jobs left active as `FAILED`. Do not
run them against the database of a backend that is processing jobs; point them at a separate
database instead, e.g. `DB_URL=jdbc:postgresql://localhost:5432/neracalab_test ./mvnw test` (create
it first with `CREATE DATABASE neracalab_test`; the scripts load the schema and seed data). The start / stop scripts are checked with
ShellCheck and bash 3.2; see `docs/v1_docs/DOCKER_DOCS.md`, section 6.

## Database

The schema is managed by plain SQL scripts in `backend/src/main/resources/db/`, executed by
Spring SQL init (`spring.sql.init.*`) on every application start, in the order listed in
`application.yaml`. Every script is idempotent (`IF NOT EXISTS`, upserts), so re-running is safe.
Hibernate does not touch the schema (`ddl-auto: none`).

All tables and views live in the PostgreSQL `public` schema (no separate schemas), so every
table can reference any other with a plain foreign key. Objects are referenced unqualified
(`company`, `income_statement`, ...).

| Script                                | Content                                                                    |
|---------------------------------------|----------------------------------------------------------------------------|
| `V1.0.1__schema.sql`                  | core tables: company, periods, statements, corporate actions               |
| `V1.0.2__schema_market_valuation.sql` | segments, prices, share counts, market / valuation snapshots, metrics      |
| `V1.0.3__views.sql`                   | analysis views (recreated on every start)                                  |
| `V1.0.7__schema_ingestion.sql`        | uploaded workbooks (`ingestion_file`) and ingestion progress (`ingestion_job`) |
| `V1.0.8__schema_auth.sql`             | users (profile, avatar), roles, role permissions, user roles, login sessions |
| `V1.0.9__schema_ingestion_created_by.sql` | `ingestion_job.created_by`: the user who started each ingestion; `app_migration` |
| `V1.0.10__schema_screening.sql`       | AI screening: universe, daily snapshot, news cache, runs, candidates, agent scores, lessons, LLM usage |
| `V1.0.11__schema_fx.sql`              | `fx_rate_daily`: ECB reference rates for listings quoted in another currency (INDY, SMDR) |
| `V1.0.14__schema_rag.sql`             | RAG vector store (pgvector): `rag_document`, `rag_chunk` (`vector(1536)`, HNSW); job types `RAG_PDF`, `RAG_NEWS` |
| `V1.0.15__schema_analysis.sql`        | AI analysis of one stock: `analysis_run`, `analysis_agent_score`, `llm_usage.analysis_id`; job type `ANALYSIS` |
| `V1.0.16__schema_syirkah.sql`         | banks: `balance_sheet.temporary_syirkah_funds` (sharia depositors; neither liabilities nor equity) |
| `V1.0.17__schema_screening_selection.sql` | screening of selected stocks: `screening_run.tickers`, `market_cap_tier` NULL for such runs |
| `V1.0.18__schema_ingestion_error.sql` | `ingestion_error`: every upload that was refused, taken over by the full-text extraction, INCOMPLETE or FAILED; `fixed_by_claude_code` |
| `V1.0.19__schema_ingestion_cost.sql`  | `llm_usage.job_id`: every model call of a financial statement upload with its model, tokens and cost (per job on the IDX XBRL Ingestion page) |
| `V1.0.20__schema_screening_currency.sql` | `fundamental_snapshot.financial_currency`: the currency Yahoo reports a listing's fundamentals in (USD for INDY, ADRO, ...); the screening metrics convert with `fx_rate_daily` |
| `V1.0.23__schema_technical.sql`       | technical analysis: `index_daily`, `corporate_event`, `corporate_event_fetch`, `macro_series`, `indicator_snapshot`, `chart_setting` (new tables only) |
| `V1.0.25__schema_markets_macro.sql`   | Forex / commodity prices (`market_instrument`, `instrument_daily`), the macro catalog (`macro_series_def`), release dates and revisions of `macro_series`; job type `MACRO` |
| `V1.0.27__schema_macro_analysis.sql`  | AI macro analysis of a country: `macro_analysis_run`, `macro_analysis_agent_score`, `macro_analysis_lesson`, `llm_usage.macro_analysis_id`; job type `MACRO_ANALYSIS` |
| `V1.0.28__schema_rag_macro.sql`       | macro documents of a country in the RAG vector store: `country`, `issuer`, `document_type` on `rag_document` / `rag_chunk` |
| `V1.0.29__schema_registration.sql`    | the type of a company PDF (`FINANCIAL_STATEMENT`, the default, or `REGISTRATION`); `registration_report` and `registration_insider`: the directors' and commissioners' shares month by month (Companies › Registration) |
| `V1.0.32__schema_registration_holders.sql` | `registration_holder`: the shareholders of 5 % or more of each registration report; the shares by type of holder (controller, its affiliates, directors and commissioners, treasury) on `registration_report` |
| `V1.0.34__schema_ownership_one_percent.sql` | KSEI's monthly lists of the shareholders of more than 1%: `ownership_one_report`, `ownership_one_holder` (with its match in the month before and `continued`), the view `v_ownership_one_movement` (with the investors no longer above 1%); `rag_document.source_key` `OWNERSHIP_1_PERCENT` (Companies › Ownership (>=1%)) |
| `V1.0.33__schema_ownership.sql`       | KSEI's daily lists of the shareholders of more than 5%: `ownership_report`, `ownership_holder`, `ownership_account`, the view `v_ownership_movement` (with the investors that left a list); `rag_document.source_type` `XLSX`; job type `RAG_XLSX` (Companies › Ownership (>=5%)) |
| `V1.0.4__data_HRTA_financials.sql`    | HRTA statements Q1 2024 .. H1 2026 from the six IDX filings in `data/IDX_XBRL/HRTA` |
| `V1.0.5__data_HRTA_market.sql`        | HRTA share counts and daily prices 2024-01-02 .. 2026-09-30                |
| `V1.0.12__data_SMDR_shares.sql`       | SMDR share counts (16,375,600,000 split-adjusted, from 2020-12-31) and its 2023 1:5 stock split |
| `V1.0.13__data_BNGA_shares.sql`       | BNGA audited year-end share counts 2021 .. 2025 (note 33 of the annual reports; two share classes and treasury shares) |
| `V1.0.21__data_RAJA_shares.sql`       | RAJA share counts (21,135,412,500 split-adjusted, from 2021-12-31), its 1:5 stock split of 2026-07-16 and the EPS of the periods before it (/ 5) |
| `V1.0.22__data_TUGU_shares.sql`       | TUGU's 1:2 stock split of 2023-05-24 (par Rp 100 -> Rp 50), which no filing restates: counts 3,555,575,600 split-adjusted from 2021-12-31, the per-share figures before it (/ 2) |
| `V1.0.24__data_BACH_shares.sql`       | BACH's IPO of 2026-07-08 (615,000,000 new shares at Rp 442), after its only filing: 4,084,430,000 shares from the listing (the filing gives 3,469,430,000 before it) |
| `V1.0.31__data_BNBR_shares.sql`       | BNBR share counts, which its filings cannot give (five par-value series) and Yahoo Finance gives wrong (201.4 billion): 160,057,457,509 from 2023-12-31, 173,416,832,509 from the PMTHMETD of 2024-12-11, 263,336,671,587 from the PMHMETD V of 2026-07-31 (company announcement and prospectus, KSEI) |
| `V1.0.36__schema_valuation_ebitda_basis.sql` | `valuation_snapshot.ebitda_basis`: EV / EBITDA of an interim period whose trailing EBITDA is not derivable (its comparative has no depreciation until the company's own H1 filing is uploaded) takes the full year inside the window, marked "(FY 2025)" |
| `V1.0.37__data_RANS_shares.sql`       | RANS share counts (listed 2026-07-10): 10,084,250,000 before the IPO, 12,609,250,000 after it (2,525,000,000 offered); market cap, EV and P/B, no P/E until its first full year |
| `V1.0.38__data_ABDA_expenses.sql`     | ABDA FY2021 / FY2022: the general and administrative expenses its FY2022 filing tags as 'Interest and finance costs' (284,745,743 / 328,420,609 thousand; its FY2023 filing files them as G&A) are operating expenses, operating income = profit before tax; only while the rows hold the tag's figures |
| `V1.0.39__data_ACRO_AGAR_AISA_shares.sql` | Share counts their filings do not state and Yahoo Finance does not fit, from KSEI's 1% lists (a holder's shares / its percentage) and the listing records: ACRO 3,469,138,591 from its IPO of 2024-01-11, AGAR 1,000,000,000, AISA 9,311,800,000; they had prices but no market cap and no valuation |
| `V1.0.41__data_ALKA_AMAN_AREA_ATAP_BATR_shares.sql` | The same for ALKA 507,665,055, AMAN 3,873,500,000, AREA 2,539,601,000 from its IPO of 2024-04-01 (2,029,601,000 before), ATAP 1,250,000,000 and BATR 3,025,000,000 from its IPO of 2024-06-10 |
| `V1.0.42__data_BBHI_shares.sql` | BBHI files its interim EPS annualized, so its H1 2026 filing's par value inference halved the 2025-06-30 count (10,865,128,221); sets the 21,730,256,442 of par Rp 100, also after every upload |
| `V1.0.43__data_BMBL_BOAT_shares.sql` | BMBL 1,030,080,995 (share capital at par Rp 40, a par value the inference does not try) and BOAT 3,501,680,000 from its IPO of 2024-11-12: both had prices but no market cap |
| `V1.0.44__data_MSIN_RMKE_SMGA_WIFI_INET_PACK_shares.sql` | Wrong counts found by the valuation check: MSIN (an EPS filed ten times too large gave a tenth of the count), SMGA (par Rp 10 for Rp 20: twice the count), RMKE's split 1:5 of 2026-07-17, and the counts after the share issues of WIFI, INET and PACK; also after every upload |
| `V1.0.45__data_KOIN_HILL_shares.sql` | Counts from the share capital and KSEI where the par inference took the wrong par: KOIN 980,843,732 (par Rp 100; its false reverse split 100:1 of 2023-01-01 deleted), HILL 14,741,500,000 at 2024-12-31 / 2025-12-31 (par Rp 20), FLMC 781,250,000 (par Rp 80; its EPS cell holds the profit). In `SHARE_SCRIPTS`: runs after every upload |
| `V1.0.47__data_VIVA_balance.sql` | VIVA FY2022: total liabilities and NCI its workbook files a thousand times too small, corrected to what its own totals and the FY2023 comparative state |
| `V1.0.48__data_KSEI_share_capital_shares.sql` | Share counts for 23 companies that had none: share capital / a par inside KSEI's issued count (and, by the user's decision, the issued count of treasury holders whose EPS shows treasury under 2%) |
| `V1.0.49__data_MKTR_NAYZ_VICO_WAPO_shares.sql` | Counts stored at par Rp 1 (x10 / x100 of KSEI) corrected. In `SHARE_SCRIPTS`: runs after every upload |
| `V1.0.50__data_PBSA_MORA_WGSH_PRDL_shares.sql` | PBSA's stock split 1:2 of 2026-10-13 and the 2026 share issues of MORA, WGSH, PRDL |
| `V1.0.51__data_SOUL_shares.sql` | SOUL's count after its IPO of 2023-01-06 (812.5 m -> 1,082.5 m shares) |
| `V1.0.55__data_MKNT_shares.sql` | MKNT's count after its PMTHMETD of 2026-09-30 (5.5 bn -> 1,029.99 bn shares) |
| `V1.0.56__data_HILL_split.sql` | HILL's split 1:5 of 2025-03-14: the 2021 - 2023 counts and EPS split-adjusted |
| `V1.0.57__data_ELTY_shares.sql` | ELTY 43,521,913,019 shares (two par series), replacing 49,121,910,000. In `SHARE_SCRIPTS` |
| `V1.0.64__data_KSEI_registry_shares.sql` | share counts of 16 companies from KSEI's registry (2026-11-30) and a second record: UNSP, GIAA, SOSS, GMFI, AHAP, BUVA, ENRG, SINI, TGUK, WICO, MGNA, LEAD, OKAS, TBMS, ZBRA, LPPF; replaces the wrong counts of GIAA (341,497,496,254), SOSS (4,909,414,231) and TGUK (2,857,161,452), fills empty ones elsewhere. In `SHARE_SCRIPTS` |
| `V1.0.58__data_CMNP_shares.sql` | CMNP 6,696,354,390 shares from 2025-12-31 (share capital / Rp 500 = KSEI) |
| `V1.0.62__schema_macro_weather.sql` | the weather sources (`noaa_cpc`, `jamstec`, `longpaddock`, `chirps`, `spi`) in the macro source check; the agents' `climate` column in `macro_analysis_agent_score` |
| `V1.0.63__data_macro_weather.sql` | 24 weather series in `macro_series_def`: global (`GL_*`: El Nino / La Nina, SOI, IOD, NOAA's chances, the other producers' rainfall and SPI-3) and Indonesia (`ID_*`: rainfall and SPI-3 of 4 regions) |
| `V1.0.35__data_ENRG_shares.sql`       | ENRG share counts, which its USD filings do not give and Yahoo Finance gives wrong (30.3 billion; the EPS implies 25.5 - 26.5 billion): 26,346,230,250 at 2025-12-31, 26,564,543,750 from the private placement of 218,313,500 shares on 2026-06-12; the rights issue of October 2026 (13,282,271,875 shares) is in V1.0.64 |
| `V1.0.6__data_metrics_valuation.sql`  | derived for all companies: market snapshots, valuation snapshots, metrics  |
| `V1.0.26__data_markets_macro.sql`     | the catalogs: 35 instruments (9 currency pairs - USD/IDR, USD/JPY, USD/CNY, USD/MYR, USD/PHP, USD/INR, USD/KRW, EUR/USD, AUD/JPY - and 26 commodities) and 25 macro series with their sources |

Full column-level reference: [`docs/v1_docs/DB_SCHEMA_DOCS.md`](docs/v1_docs/DB_SCHEMA_DOCS.md).

### Tables

| Table                 | Purpose                                                                    |
|-----------------------|----------------------------------------------------------------------------|
| `company`             | company master data                                                        |
| `corporate_action`    | splits, rights issues, dividends, buybacks, ...                            |
| `reporting_period`    | one row per company per period (`FY`, `Q1`-`Q4`, `H1`, `9M`, `TTM`)        |
| `income_statement`    | income statement                                                           |
| `balance_sheet`       | statement of financial position                                            |
| `cash_flow_statement` | cash flow statement                                                        |
| `segment`             | segments / revenue lines of a company                                      |
| `segment_financial`   | segment figures per reporting period (revenue breakdown from the notes)    |
| `price_daily`         | daily OHLCV prices                                                         |
| `share_snapshot`      | share counts at a date (outstanding, weighted, treasury, float)            |
| `market_snapshot`     | daily market cap and enterprise value (derived)                            |
| `valuation_snapshot`  | price vs trailing-twelve-month fundamentals: P/E, P/B, EV/EBITDA (TTM, else the full year: `ebitda_basis`), EV/OP .. |
| `financial_metric`    | every calculated metric in long format (margins, returns, leverage, EV/OP) |
| `ingestion_file`      | uploaded `.xlsx` workbooks and RAG `.pdf` files (`BYTEA`), one row per SHA-256 checksum |
| `ingestion_job`       | progress of every background job: uploads, prices, screening ETL, screenings, RAG PDF / news, analyses (status, stage, result JSONB, started by which user) |
| `rag_document`, `rag_chunk` | RAG vector store: PDFs and news articles of a company, text chunks with their embeddings |
| `users`               | accounts: unique username / email, BCrypt password, profile, avatar        |
| `roles`, `role_permissions`, `user_roles` | roles, their permissions (`ADMIN`, `INGESTION`, `COMPANIES`, `SCREENING`), assignments |
| `user_sessions`       | login sessions (SHA-256 of the token, expiry)                              |
| `stock_listing`, `fundamental_snapshot` | screening universe and its daily market data / fundamentals (Yahoo ETL) |
| `portfolio`, `portfolio_position` | a user's cash and total investment; their stocks (average price, shares, date in) |
| `intraday_quote`, `intraday_bar` | the latest intraday quote and the 5-minute bars of the stocks held in portfolios (Yahoo, during the IDX session) |
| `portfolio_analysis_run`, `portfolio_analysis_candidate`, `portfolio_analysis_lesson` | Portfolio › Analysis: a run (capital, funnel, synthesis, allocation, checks); its stocks (both steps, both agents, Kelly, the recommendation); the agents' Reflexion lessons |
| `portfolio_performance_year`, `portfolio_performance_daily` | Portfolio › Performance: a user's years (the sheet tracking_performance); a snapshot per IDX trading day saved at 17:00 WIB (market value, average value, profit or loss, IHSG / LQ45 change) |
| `quant_hmm_run`, `quant_hmm_fit` | Quant › HMM: a training run of an HMM model on an asset (status, the whole result as JSONB); the trained fits reused by later runs (keyed by a SHA-256 of the settings and the training data) |
| `company_profile_upload`, `company_dividend` | IDX company profile uploads (SHA-256, result) and IDX's cash dividends (fiscal year, per share, cum / ex / payment dates); the profile itself in `company` (`ipo_date`, `listing_board`, `idx_sector` ...) |
| `index_daily`, `corporate_event`, `corporate_event_fetch`, `macro_series` | technical analysis inputs: IHSG daily bars, dividends / splits (Yahoo), macro observations (with release dates) |
| `market_instrument`, `instrument_daily` | Forex pairs and commodities and their bars (daily; the World Bank, IMF and FRED series monthly) |
| `macro_series_def`    | the macro series: source, unit, frequency, publication lag, sanity range     |
| `indicator_snapshot`, `chart_setting` | the latest technical snapshot per company (versioned JSON); a user's last chart settings |
| `news_article`, `news_article_ticker`, `news_source_fetch`, `news_brief` | news cache of the screening research agent |
| `screening_run`, `screening_candidate`, `screening_agent_score` | screening reports: parameters, shortlist, scores and reasoning |
| `analysis_run`, `analysis_agent_score` | analysis reports of one stock: what the agents saw, research brief, synthesis, scores and reasoning |
| `screening_lesson`, `llm_usage` | Reflexion memory (screening and analysis); tokens and cost of every model call (screening, analysis and financial statement upload) |

Conventions: amounts in full units of the company currency; income-statement expenses are
positive; cash-flow outflows are negative; `NULL` = not reported, `0` = reported as zero.
IDX "Kuartal I / II / III" filings are year-to-date, stored as `Q1` / `H1` / `9M`.

### Analysis views (Roaring Kitty / Keith Gill style deep value)

| View                 | Content                                                                                              |
|----------------------|------------------------------------------------------------------------------------------------------|
| `v_key_metrics`      | net cash, tangible book, NCAV (net-net), liquidity, FCF, margins, ROE/ROA/ROIC, working-capital days |
| `v_valuation`        | P/E, P/B, P/TBV, EV/EBIT, EV/OP, EV/EBITDA, FCF yield at the price on period end                     |
| `v_latest_valuation` | same multiples using the latest price and latest full report                                         |
| `v_ttm_financials`   | trailing-twelve-month revenue, operating income, EBITDA, profit and FCF per period                   |

Ratios are fractions (`0.25` = 25%). `*_annualized` columns scale partial-year flows by
12 / period months; `valuation_snapshot` uses trailing twelve months instead. The company page's
valuation table shows both: EPS TTM from `valuation_snapshot` and forward EPS
(`net_income_to_parent_annualized` / `shares` of the valuation's period), beside BVPS
(`book_value_per_share`). A company with one filing since its IPO (BACH, RANS: H1 2026) has no
trailing twelve months until its FY2026 filing, so P/E, P/S, EV / EBITDA, EV/Sales, EV/OP and the
yields stay empty; market cap, EV, P/B, forward EPS and BVPS are there. Examples:

```sql
-- valuation history incl. EV / operating profit
SELECT valuation_date, share_price, market_cap, enterprise_value, pe_ratio, ev_op
FROM valuation_snapshot ORDER BY valuation_date;

-- one metric over time
SELECT metric_date, metric_value FROM financial_metric
WHERE metric_name = 'ev_op' ORDER BY metric_date;
```

### Adding a new financial statement

At runtime: upload the filing (`POST /api/v1/financial-statements/upload`). When it is stored, the
prices of its company are queued by themselves (the whole history for a new company, else the missing
days), and the price job ends with the company's market caps and valuations; to request them by hand:
`POST /api/v1/prices/ingestions?exchange=IDX&ticker=<TICKER>`. Revenue segments are stored only
when the filing fills the breakdown sheets 1617000 / 1618000 (INDF, for example, leaves them blank).
As seed data that exists on every start:

1. Put the filing in `data/IDX_XBRL/<TICKER>/xlsx/` (and prices in `data/IDX_XBRL/<TICKER>/price/`).
2. Create the data script(s), e.g. `V1.0.10__data_<TICKER>_financials.sql`, following the
   upsert pattern of `V1.0.4__data_HRTA_financials.sql` / `V1.0.5__data_HRTA_market.sql`.
3. Add them to `spring.sql.init.data-locations` in `application.yaml` **before**
   `V1.0.6__data_metrics_valuation.sql`, which derives snapshots and metrics from all loaded
   data, and restart the backend.

### Running the scripts manually

Without starting the backend, the scripts can be applied directly to the Docker database:

```bash
cd backend/src/main/resources/db
cat V1.0.1__schema.sql V1.0.2__schema_market_valuation.sql V1.0.3__views.sql V1.0.7__schema_ingestion.sql V1.0.8__schema_auth.sql V1.0.9__schema_ingestion_created_by.sql \
    V1.0.4__data_HRTA_financials.sql V1.0.5__data_HRTA_market.sql V1.0.6__data_metrics_valuation.sql \
  | docker exec -i neracalab-postgres psql -U <user> -d neracalab -v ON_ERROR_STOP=1
```
