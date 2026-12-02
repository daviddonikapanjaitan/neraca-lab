package com.neracalab.backend.quant.hmm.engine;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/** The test fixtures of {@code src/test/resources/quant/enso} for tests outside this package. */
public final class HmmTrainerTestAccess {

    private HmmTrainerTestAccess() {
    }

    /** hmm_months.csv without its header. */
    public static List<String[]> csv(String name) throws IOException {
        return HmmTrainerTest.csv(name);
    }

    /** Any fixture, its header line skipped. */
    public static List<String[]> csvWithHeader(String name) throws IOException {
        List<String[]> rows = new ArrayList<>();
        try (BufferedReader r = new BufferedReader(new InputStreamReader(
                HmmTrainerTestAccess.class.getResourceAsStream("/quant/enso/" + name), StandardCharsets.UTF_8))) {
            r.readLine();
            String line;
            while ((line = r.readLine()) != null) {
                if (!line.isBlank()) {
                    rows.add(line.split(",", -1));
                }
            }
        }
        return rows;
    }
}
