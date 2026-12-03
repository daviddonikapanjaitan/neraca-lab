# Neraca Lab - Company APIs (v1)

Read-only APIs over the data in the database (see [DB_SCHEMA_DOCS.md](DB_SCHEMA_DOCS.md)): which
companies exist on an exchange, and everything stored for one company. Data gets in through the
upload endpoint ([AI_INGESTION_DOCS.md](AI_INGESTION_DOCS.md)), the price ingestion
([PRICE_INGESTION_DOCS.md](PRICE_INGESTION_DOCS.md)) or the SQL seed scripts.

Code: `backend/src/main/java/com/neracalab/backend/company/`

| Class                    | Role                                                                   |
|--------------------------|------------------------------------------------------------------------|
| `ExchangeController`     | `GET /api/v1/exchanges`                                                |
| `CompanyController`      | company endpoints and error responses (ProblemDetail)                  |
| `CompanyService`         | assembles the responses in one read-only REPEATABLE READ transaction   |
| `CompanyQueryRepository` | SQL (JdbcClient), every query scoped to one company or exchange        |
| `Exchange`               | supported exchanges (enum name = `company.exchange`), trading time zone |
| `Tickers`                | ticker normalisation (trim, upper case, format), shared with ingestion |

The web frontend that uses these APIs is described in [FRONTEND_DOCS.md](FRONTEND_DOCS.md).

Every API needs a login: `AUTH="Authorization: Bearer <token>"` from `POST /api/v1/auth/login`
([AUTH_DOCS.md](AUTH_DOCS.md), section 3). Access: `GET /api/v1/exchanges` any logged-in user;
the company list needs the `COMPANIES` or `INGESTION` permission, the company detail `COMPANIES`.

## 1. Supported exchanges

```http
GET /api/v1/exchanges
```

```json
[ { "code": "IDX", "name": "Indonesia Stock Exchange", "country": "Indonesia" } ]
```

The constants of `Exchange`, in declaration order. `code` is the value for the `exchange`
parameter / path segment of the company APIs (e.g. for an exchange filter).

## 2. List companies of an exchange

```http
GET /api/v1/companies?exchange=IDX
```

```bash
curl -H "$AUTH" "http://localhost:8080/api/v1/companies?exchange=IDX"
```

| Parameter  | Required | Default | Notes                                   |
|------------|----------|---------|-----------------------------------------|
| `exchange` | no       | `IDX`   | case-insensitive; must be in `Exchange` |

Response (companies ordered by ticker):

```json
{
  "exchange": "IDX",
  "exchangeName": "Indonesia Stock Exchange",
  "count": 1,
  "companies": [
    {
      "companyId": 1, "ticker": "HRTA", "exchange": "IDX",
      "companyName": "Hartadinata Abadi", "legalName": "PT Hartadinata Abadi Tbk",
      "sector": "Consumer Cyclicals", "industry": "Apparel & Luxury Goods",
      "country": "Indonesia", "currency": "IDR", "fiscalYearEnd": "2025-12-31", "active": true,
      "periodCount": 10, "firstPeriodEnd": "2024-03-31",
      "latestPeriod": "2026 H1", "latestPeriodEnd": "2026-06-30",
      "latestPriceDate": "2026-09-30"
    }
  ]
}
```

| Field                             | Source                                                                                                       |
|-----------------------------------|--------------------------------------------------------------------------------------------------------------|
| master data                       | `company`                                                                                                    |
| `periodCount`, `firstPeriodEnd`   | `reporting_period` (count, earliest `period_end`)                                                            |
| `latestPeriod`, `latestPeriodEnd` | most recent `reporting_period` (`<fiscal_year> <period_type>`; the longest period wins on an equal end date) |
| `latestPriceDate`                 | `max(price_daily.trading_date)`; `null` when no prices are loaded                                            |

An exchange without companies returns `count: 0` and an empty list.

## 3. Company detail

```http
GET /api/v1/companies/{exchange}/{ticker}
```

```bash
curl -H "$AUTH" http://localhost:8080/api/v1/companies/IDX/HRTA
```

Exchange and ticker are case-insensitive (`/idx/hrta` works); the ticker is trimmed and
upper-cased like at ingestion (`Tickers.normalize`).

| Field                                                              | Content                                                                              | Source                                                                       |
|--------------------------------------------------------------------|--------------------------------------------------------------------------------------|------------------------------------------------------------------------------|
| `company`                                                          | all master data incl. `exchangeName`, `createdAt`, `updatedAt`                       | `company`                                                                    |
| `coverage`                                                         | row counts per table, first / latest period end, first / latest price date           | all company tables                                                           |
| `periods[]`                                                        | most recent first (longest first on equal end dates)                                 | `reporting_period`                                                           |
| `periods[].incomeStatement` / `balanceSheet` / `cashFlowStatement` | every statement column, camelCase; `null` when no row exists for the period          | `income_statement`, `balance_sheet`, `cash_flow_statement`                   |
| `periods[].segments[]`                                             | segment figures of the period, largest revenue first                                 | `segment_financial` + `segment`                                              |
| `periods[].metrics`                                                | fundamental metrics by name: `{category, value, unit}`                               | `financial_metric` with `metric_date = period_end`, category not `VALUATION` |
| `segments[]`                                                       | the company's segments / revenue lines                                               | `segment`                                                                    |
| `shareSnapshots[]`                                                 | share counts, most recent first                                                      | `share_snapshot`                                                             |
| `latestPrice`                                                      | last trading day (OHLCV); `null` without prices                                      | `price_daily`                                                                |
| `latestMarketSnapshot`                                             | last market cap / enterprise value; `null` without prices                            | `market_snapshot`                                                            |
| `valuations[]`                                                     | valuation snapshots, most recent first, with the `period` whose TTM figures they use; `forwardEps` (the period's profit to the parent made a year: Q1 x 4, H1 x 2, 9M x 4/3, FY x 1, / shares) and `bookValuePerShare` (equity attributable to the parent / shares), both of that period, with its share count, as EPS TTM | `valuation_snapshot`, `v_key_metrics` (`net_income_to_parent_annualized`, `book_value_per_share`) |
| `corporateActions[]`                                               | most recent first                                                                    | `corporate_action`                                                           |
| `conversion`                                                       | for a company reporting in another currency than its exchange's (USD on IDX: INDY, SMDR, ... about 100): `from` (USD), `to` (IDR), `instrument` (USDIDR), `source`, `firstRateDate`, `lastRateDate` and `rates[]` per period: `closingRate` / `closingRateDate` (the pair's last close on or before the period end, at most 10 days before) and `averageRate` / `averageDays` (the mean of its closes from period start to end), and `valuationRates[]` per valuation date: `date`, `rate`, `rateDate` (the close on or before it); `null` for a company reporting in its exchange's currency | `instrument_daily` (Forex pair `USDIDR`, Yahoo Finance `IDR=X`) |

Shortened example:

```json
{
  "company": { "companyId": 1, "ticker": "HRTA", "exchange": "IDX", "exchangeName": "Indonesia Stock Exchange", "...": "..." },
  "coverage": { "periods": 10, "incomeStatements": 10, "balanceSheets": 7, "cashFlowStatements": 10,
                "segments": 7, "segmentFinancials": 59, "priceDays": 649,
                "firstPriceDate": "2024-01-02", "latestPriceDate": "2026-09-30", "...": "..." },
  "periods": [
    {
      "periodId": 1, "period": "2026 H1", "fiscalYear": 2026, "fiscalQuarter": 2, "periodType": "H1",
      "periodStart": "2026-01-01", "periodEnd": "2026-06-30", "audited": false,
      "sourceFiling": "FinancialStatement-2026-II-HRTA.xlsx",
      "incomeStatement": { "revenue": 33806129682661.0000, "...": "..." },
      "balanceSheet": { "totalAssets": 11350876052356.0000, "...": "..." },
      "cashFlowStatement": { "endingCash": 983698277704.0000, "...": "..." },
      "segments": [ { "segmentId": 3, "segmentType": "PRODUCT",
                      "segmentName": "Penjualan perhiasan dan logam mulia - Grosir",
                      "segmentNameEn": "Jewelry and precious metal sales - Wholesale",
                      "revenue": 30199040866058.0000, "...": "..." } ],
      "metrics": { "gross_margin": { "category": "PROFITABILITY", "value": 0.0369300000, "unit": "ratio" } }
    }
  ],
  "segments": [], "shareSnapshots": [], "latestPrice": {}, "latestMarketSnapshot": {},
  "valuations": [], "corporateActions": [], "conversion": null
}
```

Conventions (same as the database):

- Amounts in full units of `company.currency`; income-statement expenses positive, cash outflows
  negative; `null` = not reported, `0` = reported as zero. Numbers keep the database scale
  (e.g. `NUMERIC(24,4)` -> `123.0000`).
- `H1` / `9M` are year-to-date periods (IDX "Kuartal II / III"), `fiscalQuarter` is the quarter
  the period ends in, `null` for `FY`.
- Ratios are fractions (`0.25` = 25%).
- Dates are ISO `yyyy-MM-dd`, timestamps ISO-8601 UTC.
- Daily series are summarised, not listed: the price range is in `coverage`, the last day in
  `latestPrice` / `latestMarketSnapshot`.
- Prices of a company that reports in another currency than its listing trades in (CUAN, DSSA, INDY: USD
  reporters quoted in IDR) are stored converted into `company.currency` (the IDX quote / the ECB rate of the last FX
  day before the trading day, 8 decimals). The quote as traded comes with them: `latestPrice.quote` (`currency`,
  `openPrice` .. `closePrice`, `fxRate`, `fxDate`) and `quoteCurrency` / `quotePrice` on `latestMarketSnapshot` and
  each valuation - the stored price x that rate, to 2 decimals (CUAN 2026-10-16: USD 0.03009362 x 17,944 = Rp 540;
  unrounded 539.9999). `null` for a company that reports in the listing currency. The company page shows the quote
  as the price, with the reporting-currency figure and the rate beside it; Technicals rounds converted bars the
  same way.

- `conversion` (USD | IDR toggle of the company page): the Forex pair of Ingestion › Price Ingestion, not the ECB rates
  of the price conversion above. As IAS 21 translates statements, the page converts balance-sheet amounts at the
  closing rate and income-statement, cash-flow and segment amounts (and EPS) at the period's average rate; share
  counts never; a valuation row (price, market cap, EV, TTM figures, per-share values) at the close of its date - one
  rate per row, so its ratios and yields stay the same in either currency. SMDR FY2025: closing 16,709 (2025-12-31), average 16,458.58 of 257 closes - revenue USD 801,694,731 =
  Rp 13.19 trillion, total assets USD 1,426,303,962 = Rp 23.83 trillion. The amounts in the response stay as reported.

All queries of one response run in one read-only REPEATABLE READ transaction, so the response is
a consistent snapshot even while an upload writes the same company.

### 3.1 Profile, dividends, Fundamental (Score) and Technical (Score)

`GET /api/v1/companies/{exchange}/{ticker}/profile` (the Profile tab: IDX company profile, dividends, payout ratios) and
`GET /api/v1/companies/{exchange}/{ticker}/scorecards` (the Fundamental (Score) tab, formerly Quant Score: six
rule-based agent scorecards) and
`GET /api/v1/companies/quant-scores?exchange=IDX` (the overall score of every company, the company list's column: the
board stored by the last `POST /api/v1/companies/quant-scores/refresh?exchange=IDX`, the list's "Refresh scores"), all
COMPANIES; the IDX profile upload `POST /api/v1/companies/profiles/upload` and its status
`GET /api/v1/companies/profiles/status`, both INGESTION. Details: [COMPANY_PROFILE_DOCS.md](COMPANY_PROFILE_DOCS.md).

`GET /api/v1/technical/{exchange}/{ticker}/score` (the Technical (Score) tab) and
`GET /api/v1/companies/technical-scores?exchange=IDX` (the overall Technical Score of every company, the company list's
column: stored by `POST /api/v1/companies/technical-scores/refresh?exchange=IDX`), all COMPANIES: [TECHNICAL_DOCS.md](TECHNICAL_DOCS.md) section 10. The user's portfolio (`/api/v1/portfolio`):
[PORTFOLIO_DOCS.md](PORTFOLIO_DOCS.md).

## 4. Errors

Errors are RFC 9457 ProblemDetail bodies (`application/problem+json`):

| HTTP | `title`              | When                                                                 |
|------|----------------------|----------------------------------------------------------------------|
| 400  | Unsupported exchange | exchange not in `Exchange`; body lists `supportedExchanges`          |
| 400  | Invalid ticker       | not 1-20 letters, digits, `.` or `-` starting with a letter or digit |
| 404  | Company not found    | no company with this ticker on this exchange                         |

```json
{ "title": "Unsupported exchange", "status": 400,
  "detail": "Unsupported exchange 'NYSE'; supported: IDX",
  "instance": "/api/v1/companies", "supportedExchanges": ["IDX"] }
```

## 5. Company identity

A company is identified by `(ticker, exchange)`, unique in the database
(`uq_company_ticker_exchange`); `exchange` is `NOT NULL`, and the checks `ck_company_ticker` /
`ck_company_exchange` keep both codes upper case without blanks, so `hrta` or `" HRTA"` can never
become a second row. The upload normalises the filing's ticker with the same `Tickers.normalize`
and registers the company with one atomic `INSERT ... ON CONFLICT ... DO UPDATE ... RETURNING`.
Details: [DB_SCHEMA_DOCS.md](DB_SCHEMA_DOCS.md) section 3.1, [AI_INGESTION_DOCS.md](AI_INGESTION_DOCS.md) section 3.

## 6. Adding an exchange

1. Add a constant to `Exchange` (code = value stored in `company.exchange`) with the time zone of its
   trading sessions, e.g. `NYSE("New York Stock Exchange", "United States", ZoneId.of("America/New_York"))`.
   The price providers then fail to compile until their `symbol` switch maps the new exchange
   (e.g. Yahoo: no suffix for NYSE, `.HK` for HKEX), see [PRICE_INGESTION_DOCS.md](PRICE_INGESTION_DOCS.md) section 4.
2. `GET /api/v1/exchanges` lists it and the company APIs accept it immediately (so the frontend's
   exchange filter offers it); the list is empty until companies of that exchange are loaded.
3. The upload endpoint reads IDX XBRL workbooks only (`IngestionRepository.EXCHANGE = IDX`);
   another exchange needs its own reader / mapper, or SQL data scripts.

## 7. Tests

| Test                    | Covers                                                                                                                 |
|-------------------------|------------------------------------------------------------------------------------------------------------------------|
| `CompanyControllerTest` | all three endpoints over MockMvc against the HRTA seed data: ordering, figures, `null` statements, coverage, 400 / 404 |
| `CompanyUniquenessTest` | duplicate, lower-case, padded and exchange-less rows rejected; ingestion upsert keeps one row                          |
| `CompanyCodesTest`      | ticker and exchange normalisation                                                                                      |
| `CompanyProfileControllerTest` | profile upload, Profile tab, Quant Score ([COMPANY_PROFILE_DOCS.md](COMPANY_PROFILE_DOCS.md) section 5)          |
| `CompanyCurrencyConversionTest` | SMDR's `conversion`: every period's closing and average USD/IDR rate equal the stored closes (FY2025 16,709 / 16,458.58 of 257), every valuation date's rate the close on or before it; none for BBCA (IDR) |

Like `BackendApplicationTests`, they need the Postgres on localhost:5432 (the full stack from the
start scripts, or `docker compose up -d postgres redis` in `backend/`).
