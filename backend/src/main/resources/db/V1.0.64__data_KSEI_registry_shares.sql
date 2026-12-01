-- =====================================================================
-- Neraca Lab - share counts from KSEI's securities registry and a second record (PostgreSQL 15+)
--
-- Companies whose latest count was stale, missing or wrong (valuation check, dev_context 48, 94, 212, 245, 358). KSEI's
-- registry page of each share (web.ksei.co.id/services/registered-securities/shares/lc/<TICKER>, as of 2026-11-30)
-- states the number of securities; each count is stored only where a record other than KSEI gives it too, and only at
-- dates that record or KSEI's 1% lists cover (the lists start on 2026-02-27):
--
--   UNSP 17,005,275,078: 2,500,162,344 + 14,505,112,734 Seri B (PMTHMETD of 2026-08-04, bcasekuritas 2026-08-06); the 9M
--        2026 common stock rose 1,450,511 million = 14,505.11 million x Rp 100
--   GIAA 407,091,703,837: 91,480,783,837 + 315,610,920,000 Seri D (PMTHMETD, listed 2025-12-08, kompas 2025-11-30). The
--        stored 341,497,496,254 at 2025-12-31 and 2026-06-30 was Yahoo Finance's
--   SOSS 974,525,743 from the merger of 2026-04-01 (its holders sum to it, pintarsaham 2026-04-02); KSEI's list of
--        2026-04-30 974.51 - 974.62 million. The H1 2026 filing's capital of Rp 490,941,423,100 (the capital of the
--        merged companies, 79,941,423,100 + 411,000,000,000) / Rp 100 had given 4,909,414,231
--   GMFI 124,835,258,434: 28,233,511,500 Seri A + 96,601,746,934 Seri B (periskop 2026-10-13)
--   AHAP 8,400,000,000: 4,900,000,000 + 3,500,000,000 (PMHMETD V, 7:5, October 2026)
--   BUVA 30,771,318,302: 24,617,054,642 + 6,154,263,660 (PMHMETD II, exercised to 2026-10-30, allotment 2026-11-04)
--   ENRG 39,846,815,625: 26,564,543,750 + 13,282,271,875 (PMHMETD IV, 2:1, October 2026)
--   SINI 1,202,500,000: 481,000,000 + 721,500,000 (PMHMETD, 2:3, July 2026)
--   TGUK 3,571,451,815: common stock Rp 57,143,229,040 / par Rp 16 (before: Rp 20 inferred, 2,857,161,452)
--   WICO 2,393,710,348: 1,391,304,367 + (795,892,781,660 - 695,652,183,560) / Rp 100; EPS 2,393.6 - 2,395.9 million
--   MGNA 1,003,080,977 x Rp 100 + the rest of the common stock / Rp 50: H1 2026 3,411,092,026, 9M 2026 3,411,177,335
--        (the registry of 2026-11-30: 3,411,221,064); EPS 3,411.9 - 3,413.4 million
--   LEAD 5,799,616,328: 4,049,616,328 + 1,750,000,000; EPS 5,798 - 5,808 million
--   OKAS 2,373,449,165: 1,765,927,777 + 607,521,388; common stock +USD 3,861,937 in 2023 (Rp 100 each at Rp 15,731)
--   TBMS 734,680,000: 2 x 367,340,000 with the common stock unchanged (USD 12,438,142 from FY2021 to 9M 2026)
--   ZBRA 2,510,706,263: EPS 2,510.6 (FY2022) and 2,510.8 million (FY2023), the common stock unchanged since FY2021
--   LPPF 2,227,279,280: the common stock fell 3,100 million x Rp 100 = 31.0 million in H1 2026 (2,258.1 - 2,258.6
--        million in KSEI's lists before); treasury stock 0 at H1 and 9M 2026
--
-- Not stored (one source, or sources that disagree): BRNA, SAFE, WSBP, RUNS, FAST, and the pages that did not answer.
--
-- Listed in IngestionRepository.SHARE_SCRIPTS: an upload of the GIAA, SOSS and TGUK filings would store the wrong count
-- again. The wrong counts are replaced only where they are exactly the value above; elsewhere only empty counts are
-- filled. Idempotent; does nothing until the company exists.
-- =====================================================================

UPDATE share_snapshot s
SET shares_outstanding = CASE WHEN s.shares_outstanding = f.wrong THEN f.shares ELSE s.shares_outstanding END,
    basic_shares       = CASE WHEN s.basic_shares = f.wrong THEN f.shares ELSE s.basic_shares END
FROM company c
JOIN (VALUES ('GIAA', 341497496254, 407091703837), ('SOSS', 4909414231, 974525743),
             ('TGUK', 2857161452, 3571451815)) AS f(ticker, wrong, shares) ON f.ticker = c.ticker
WHERE c.company_id = s.company_id AND c.exchange = 'IDX'
  AND (s.shares_outstanding = f.wrong OR s.basic_shares = f.wrong);

UPDATE balance_sheet b
SET shares_outstanding = f.shares
FROM company c
JOIN (VALUES ('GIAA', 341497496254, 407091703837), ('SOSS', 4909414231, 974525743),
             ('TGUK', 2857161452, 3571451815)) AS f(ticker, wrong, shares) ON f.ticker = c.ticker
WHERE c.company_id = b.company_id AND c.exchange = 'IDX' AND b.shares_outstanding = f.wrong;

UPDATE income_statement i
SET basic_shares = f.shares
FROM company c
JOIN (VALUES ('GIAA', 341497496254, 407091703837), ('SOSS', 4909414231, 974525743),
             ('TGUK', 2857161452, 3571451815)) AS f(ticker, wrong, shares) ON f.ticker = c.ticker
WHERE c.company_id = i.company_id AND c.exchange = 'IDX' AND i.basic_shares = f.wrong;

INSERT INTO share_snapshot (company_id, snapshot_date, shares_outstanding, treasury_shares)
SELECT c.company_id, f.snapshot_date, f.shares, 0
FROM company c
JOIN (VALUES ('UNSP', DATE '2026-08-04', 17005275078), ('UNSP', DATE '2026-09-30', 17005275078),
             ('GIAA', DATE '2025-12-08', 407091703837), ('GIAA', DATE '2026-09-30', 407091703837),
             ('SOSS', DATE '2026-04-01', 974525743), ('SOSS', DATE '2026-09-30', 974525743),
             ('GMFI', DATE '2026-02-27', 124835258434), ('GMFI', DATE '2026-06-30', 124835258434),
             ('GMFI', DATE '2026-09-30', 124835258434),
             ('AHAP', DATE '2026-10-30', 8400000000),
             ('BUVA', DATE '2026-11-30', 30771318302),
             ('ENRG', DATE '2026-10-30', 39846815625),
             ('SINI', DATE '2026-07-31', 1202500000),
             ('TGUK', DATE '2026-09-30', 3571451815),
             ('WICO', DATE '2023-12-31', 2393710348), ('WICO', DATE '2024-12-31', 2393710348),
             ('WICO', DATE '2025-12-31', 2393710348), ('WICO', DATE '2026-06-30', 2393710348),
             ('MGNA', DATE '2026-06-30', 3411092026), ('MGNA', DATE '2026-09-30', 3411177335),
             ('LEAD', DATE '2025-12-31', 5799616328), ('LEAD', DATE '2026-06-30', 5799616328),
             ('LEAD', DATE '2026-09-30', 5799616328),
             ('OKAS', DATE '2025-12-31', 2373449165), ('OKAS', DATE '2026-06-30', 2373449165),
             ('OKAS', DATE '2026-09-30', 2373449165),
             ('TBMS', DATE '2026-02-27', 734680000), ('TBMS', DATE '2026-06-30', 734680000),
             ('TBMS', DATE '2026-09-30', 734680000),
             ('ZBRA', DATE '2022-12-31', 2510706263), ('ZBRA', DATE '2023-12-31', 2510706263),
             ('LPPF', DATE '2026-06-30', 2227279280), ('LPPF', DATE '2026-09-30', 2227279280))
     AS f(ticker, snapshot_date, shares) ON f.ticker = c.ticker
WHERE c.exchange = 'IDX'
ON CONFLICT ON CONSTRAINT uq_share_snapshot DO UPDATE SET
    shares_outstanding = COALESCE(share_snapshot.shares_outstanding, EXCLUDED.shares_outstanding),
    treasury_shares    = COALESCE(share_snapshot.treasury_shares, EXCLUDED.treasury_shares)
WHERE share_snapshot.shares_outstanding IS NULL OR share_snapshot.treasury_shares IS NULL;

INSERT INTO corporate_action (company_id, action_date, action_type, shares_issued, cash_raised, description)
SELECT c.company_id, f.action_date, f.action_type, f.issued, NULL, 'Recorded from public sources: ' || f.what
FROM company c
JOIN (VALUES ('UNSP', DATE '2026-08-04', 'PRIVATE_PLACEMENT', 14505112734, 'PMTHMETD, conversion of debt at Rp 300 (2500162344 -> 17005275078 shares).'),
             ('GIAA', DATE '2025-12-08', 'PRIVATE_PLACEMENT', 315610920000, 'PMTHMETD at Rp 75 (91480783837 -> 407091703837 shares).'),
             ('AHAP', DATE '2026-10-30', 'RIGHTS_ISSUE', 3500000000, 'PMHMETD V at Rp 50, October 2026 (4900000000 -> 8400000000 shares).'),
             ('BUVA', DATE '2026-11-30', 'RIGHTS_ISSUE', 6154263660, 'PMHMETD II at Rp 250, October - November 2026 (24617054642 -> 30771318302 shares).'),
             ('ENRG', DATE '2026-10-30', 'RIGHTS_ISSUE', 13282271875, 'PMHMETD IV at Rp 310, October 2026 (26564543750 -> 39846815625 shares).'),
             ('SINI', DATE '2026-07-31', 'RIGHTS_ISSUE', 721500000, 'PMHMETD, July 2026 (481000000 -> 1202500000 shares).'))
     AS f(ticker, action_date, action_type, issued, what) ON f.ticker = c.ticker
WHERE c.exchange = 'IDX'
  AND NOT EXISTS (SELECT 1 FROM corporate_action ca
                  WHERE ca.company_id = c.company_id AND ca.action_type = f.action_type
                    AND ca.action_date = f.action_date);
