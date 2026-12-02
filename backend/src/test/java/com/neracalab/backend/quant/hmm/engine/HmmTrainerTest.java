package com.neracalab.backend.quant.hmm.engine;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

/**
 * The trainer's building blocks against the libraries of the research notebooks (numpy 2.5.4, scikit-learn 1.9.1,
 * hmmlearn 0.3.3): {@code src/test/resources/quant/enso/reference_*.csv}, written by
 * {@code instruction/quant/hmm_java_parity/export_reference.py} from the same inputs.
 */
class HmmTrainerTest {

    private static final String DIR = "/quant/enso/";

    @Test
    void numpyRandomStateGivesNumpysNumbers() throws IOException {
        int rows = 0;
        for (String[] r : csv("reference_random.csv")) {
            long seed = Long.parseLong(r[0]);
            int k = Integer.parseInt(r[1]);
            String what = r[2];
            // rows of k values are padded with empty cells to the longest row
            double[] expected = java.util.Arrays.stream(r, 3, r.length).filter(s -> !s.isEmpty())
                    .mapToDouble(Double::parseDouble).toArray();
            double[] actual;
            if (what.equals("sample")) {
                NumpyRandom rng = new NumpyRandom(seed);
                actual = new double[5];
                for (int i = 0; i < 5; i++) {
                    actual[i] = rng.randomSample();
                }
            } else {
                // start, then trans0 .. trans(k-1), from one generator
                NumpyRandom rng = new NumpyRandom(seed);
                double[] alpha = new double[k];
                java.util.Arrays.fill(alpha, 1.0 / k);
                int skip = what.equals("start") ? 0 : 1 + Integer.parseInt(what.substring(5));
                for (int i = 0; i < skip; i++) {
                    rng.dirichlet(alpha);
                }
                actual = rng.dirichlet(alpha);
            }
            for (int i = 0; i < expected.length; i++) {
                assertThat(actual[i]).as("%s seed %d k %d [%d]", what, seed, k, i)
                        .isCloseTo(expected[i], within(1e-15));
            }
            rows++;
        }
        assertThat(rows).isEqualTo(90);
    }

    @Test
    void kMeansGivesScikitLearnsCentres() throws IOException {
        List<String[]> ref = csv("reference_kmeans.csv");
        double maxDiff = 0;
        for (int r = 0; r < ref.size(); r += 3) {
            String refit = ref.get(r)[0];
            int seed = Integer.parseInt(ref.get(r)[1]);
            double[][] z = standardised(refit);
            double[][] c = KMeans.centers(z, 3, 10, seed);
            for (int i = 0; i < 3; i++) {
                for (int j = 0; j < 3; j++) {
                    maxDiff = Math.max(maxDiff, Math.abs(c[i][j] - Double.parseDouble(ref.get(r + i)[3 + j])));
                }
            }
        }
        assertThat(maxDiff).isLessThan(1e-10);
    }

    @Test
    void everySeedEndsWhereHmmlearnEnds() throws IOException {
        List<String[]> ref = csv("reference_fits.csv");
        double maxLl = 0;
        double maxMean = 0;
        double maxTrans = 0;
        for (int r = 0; r < ref.size(); r += 3) {
            String refit = ref.get(r)[0];
            int seed = Integer.parseInt(ref.get(r)[1]);
            HmmTrainer.Fit fit = HmmTrainer.fitOnce(standardised(refit), 3, 30.0, seed);
            assertThat(fit).isNotNull();
            assertThat(fit.iterations()).as("iterations %s seed %d", refit, seed)
                    .isEqualTo(Integer.parseInt(ref.get(r)[4]));
            maxLl = Math.max(maxLl, Math.abs(fit.logLikelihood() - Double.parseDouble(ref.get(r)[3])));
            for (int i = 0; i < 3; i++) {
                String[] row = ref.get(r + i);
                for (int j = 0; j < 3; j++) {
                    maxMean = Math.max(maxMean, Math.abs(fit.model().means()[i][j] - Double.parseDouble(row[5 + j])));
                    maxTrans = Math.max(maxTrans, Math.abs(fit.model().trans()[i][j] - Double.parseDouble(row[11 + j])));
                }
            }
        }
        assertThat(maxLl).isLessThan(1e-6);
        assertThat(maxMean).isLessThan(1e-6);
        assertThat(maxTrans).isLessThan(1e-6);
    }

    @Test
    void normalHelpersMatchScipy() {
        // scipy.stats.norm.ppf(0.05), norm.cdf(-1.96), norm.pdf(0.3)
        assertThat(Num.normPpf(0.05)).isCloseTo(-1.6448536269514729, within(1e-13));
        assertThat(Num.normPpf(0.975)).isCloseTo(1.959963984540054, within(1e-13));
        assertThat(Num.normCdf(-1.96)).isCloseTo(0.024997895148220435, within(1e-14));
        assertThat(Num.normPdf(0.3)).isCloseTo(0.38138781546052414, within(1e-15));
        // scipy.stats.probplot(np.arange(5))[0][0]: Filliben medians for n = 5
        assertThat(Num.fillibenQuantiles(5)).containsExactly(new double[] {-1.1289975352961017, -0.4856527065756922,
                0.0, 0.48565270657569204, 1.1289975352961017}, within(1e-12));
        // scipy.stats.skew / kurtosis / jarque_bera (biased moments), numpy.quantile (linear)
        double[] x = {1, 2, 4, 8, 16};
        assertThat(Num.skew(x)).isCloseTo(0.8890481348169542, within(1e-13));
        assertThat(Num.excessKurtosis(x)).isCloseTo(-0.6740591397849474, within(1e-13));
        assertThat(Num.jarqueBeraP(x)).isCloseTo(0.686146032359439, within(1e-13));
        assertThat(Num.quantile(x, 0.05)).isCloseTo(1.2, within(1e-12));
    }

    // ------------------------------------------------------------------ data

    static double[][] standardised(String refit) throws IOException {
        List<FeatureMonth> months = new ArrayList<>();
        for (String[] r : csv("hmm_months.csv")) {
            months.add(new FeatureMonth(LocalDate.parse(r[0]), LocalDate.parse(r[1]),
                    new double[] {Double.parseDouble(r[2]), Double.parseDouble(r[3]), Double.parseDouble(r[4])}));
        }
        return WalkForward.scaling(WalkForward.training(months, LocalDate.parse(refit))).z();
    }

    static List<String[]> csv(String name) throws IOException {
        List<String[]> rows = new ArrayList<>();
        boolean header = name.equals("hmm_months.csv");
        try (BufferedReader r = new BufferedReader(new InputStreamReader(
                HmmTrainerTest.class.getResourceAsStream(DIR + name), StandardCharsets.UTF_8))) {
            if (header) {
                r.readLine();
            }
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
