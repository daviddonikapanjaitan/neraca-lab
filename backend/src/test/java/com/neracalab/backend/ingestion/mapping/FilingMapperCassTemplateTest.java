package com.neracalab.backend.ingestion.mapping;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;

import com.neracalab.backend.ingestion.xlsx.IdxSheets;
import com.neracalab.backend.ingestion.xlsx.IdxTaxonomy;
import com.neracalab.backend.ingestion.xlsx.IdxWorkbook;
import com.neracalab.backend.ingestion.xlsx.IdxWorkbookReader;

/**
 * CASS 9M 2026 is filed on IDX's taxonomy template of 2025-01-01, whose sheet names end in 'm' (1000000m, 3210000m,
 * 3410000mPY): it reads and maps like the same company's earlier workbooks.
 */
class FilingMapperCassTemplateTest {

    private static final Path FILE = Path.of("..", "data", "IDX_XBRL", "CASS", "xlsx", "FinancialStatement-2026-III-CASS.xlsx");

    @Test
    void theSheetsOfThe2025TemplateAreReadUnderTheirUsualNames() throws Exception {
        IdxWorkbook workbook = workbook();
        assertThat(workbook.taxonomy()).isEqualTo(IdxTaxonomy.INFRASTRUCTURE);
        assertThat(workbook.sheets()).containsKeys(IdxWorkbookReader.GENERAL_INFO, IdxSheets.BALANCE_SHEET,
                IdxSheets.INCOME_BY_FUNCTION, IdxSheets.EQUITY_PRIOR_YEAR, IdxSheets.CASH_FLOW_DIRECT, IdxSheets.PPE);
        assertThat(workbook.allSheets()).containsKeys("1000000", "3210000", "3311000", "3410000PY", "3510000", "3621000a");
        assertThat(workbook.allSheets().keySet()).noneMatch(name -> name.matches("\\d{7}m.*"));
    }

    @Test
    void theStatementsAreMapped() throws Exception {
        FilingMapper mapper = new FilingMapper(workbook());
        MappedStatement income = mapper.incomeStatement(StatementColumn.CURRENT_PERIOD, java.util.Map.of(), null).orElseThrow();
        assertThat(income.values().get("revenue")).isEqualByComparingTo("2512307000000");
        assertThat(income.values().get("gross_profit")).isEqualByComparingTo("755592000000");
        assertThat(income.values().get("pretax_income")).isEqualByComparingTo("864078000000");
        assertThat(income.values().get("net_income")).isEqualByComparingTo("680149000000");
        assertThat(income.values().get("net_income_to_parent")).isEqualByComparingTo("361660000000");
        MappedStatement balance = mapper.balanceSheet(StatementColumn.CURRENT_PERIOD, mapper.shareCapital()).orElseThrow();
        assertThat(balance.values().get("total_assets")).isEqualByComparingTo("3448249000000");
        assertThat(balance.values().get("total_equity")).isEqualByComparingTo("2591766000000");
    }

    private static IdxWorkbook workbook() throws Exception {
        assumeTrue(Files.exists(FILE), "CASS source data not available: " + FILE);
        try (InputStream in = Files.newInputStream(FILE)) {
            return new IdxWorkbookReader().read(in, FILE.getFileName().toString());
        }
    }
}
