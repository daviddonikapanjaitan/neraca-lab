package com.neracalab.backend.quant.hmm.engine;

/**
 * scikit-learn 1.9's {@code KMeans(n_clusters=k, random_state=seed, n_init=10)} (algorithm lloyd), which hmmlearn
 * uses for the HMM's starting means, step for step: the data centred on its mean, greedy k-means++ seeding
 * ({@code 2 + int(ln k)} candidates per centre) from numpy's {@code RandomState(seed)}, Lloyd iterations in chunks
 * of 256 samples until the labels stop changing or the centres move less than {@code 1e-4 x} the mean variance (at
 * most 300), the best of 10 starts by inertia, then the mean added back.
 */
final class KMeans {

    private static final int MAX_ITER = 300;
    private static final int CHUNK = 256;
    private static final double TOL = 1e-4;

    private record Single(int[] labels, double inertia, double[][] centers) {
    }

    private KMeans() {
    }

    /** The cluster centres. */
    static double[][] centers(double[][] data, int k, int nInit, long seed) {
        int n = data.length;
        int f = data[0].length;
        if (n < k) {
            throw new IllegalArgumentException("k-means needs at least " + k + " observations, got " + n);
        }
        // tolerance: mean of the features' variances (ddof 0) x tol
        double[] mean = new double[f];
        for (double[] row : data) {
            for (int j = 0; j < f; j++) {
                mean[j] += row[j];
            }
        }
        for (int j = 0; j < f; j++) {
            mean[j] /= n;
        }
        double varSum = 0;
        for (int j = 0; j < f; j++) {
            double v = 0;
            for (double[] row : data) {
                double d = row[j] - mean[j];
                v += d * d;
            }
            varSum += v / n;
        }
        double tol = varSum / f * TOL;

        double[][] x = new double[n][f];
        for (int t = 0; t < n; t++) {
            for (int j = 0; j < f; j++) {
                x[t][j] = data[t][j] - mean[j];
            }
        }
        double[] xSq = new double[n];
        for (int t = 0; t < n; t++) {
            xSq[t] = dot(x[t], x[t]);
        }

        NumpyRandom rng = new NumpyRandom(seed);
        Single best = null;
        for (int run = 0; run < nInit; run++) {
            Single s = lloyd(x, plusPlus(x, xSq, k, rng), tol);
            if (best == null || (s.inertia() < best.inertia() && !sameClustering(s.labels(), best.labels(), k))) {
                best = s;
            }
        }
        double[][] out = new double[k][f];
        for (int i = 0; i < k; i++) {
            for (int j = 0; j < f; j++) {
                out[i][j] = best.centers()[i][j] + mean[j];
            }
        }
        return out;
    }

    private static double dot(double[] a, double[] b) {
        double s = 0;
        for (int j = 0; j < a.length; j++) {
            s += a[j] * b[j];
        }
        return s;
    }

    /** Squared distance as scikit-learn's {@code _euclidean_distances}: max(-2 c.x + |c|^2 + |x|^2, 0). */
    private static double sqDist(double[] c, double cSq, double[] x, double xSq) {
        double d = -2 * dot(c, x);
        d += cSq;
        d += xSq;
        return Math.max(d, 0);
    }

    /** scikit-learn's {@code _kmeans_plusplus}. */
    private static double[][] plusPlus(double[][] x, double[] xSq, int k, NumpyRandom rng) {
        int n = x.length;
        int trials = 2 + (int) Math.log(k);
        double[][] centers = new double[k][];
        int first = rng.choiceUniform(n);
        centers[0] = x[first].clone();
        double[] closest = new double[n];
        double c0 = dot(centers[0], centers[0]);
        double pot = 0;
        for (int t = 0; t < n; t++) {
            closest[t] = sqDist(centers[0], c0, x[t], xSq[t]);
            pot += closest[t];
        }
        for (int c = 1; c < k; c++) {
            double[] rand = new double[trials];
            for (int i = 0; i < trials; i++) {
                rand[i] = rng.randomSample() * pot;
            }
            double[] cum = new double[n];
            double acc = 0;
            for (int t = 0; t < n; t++) {
                acc += closest[t];
                cum[t] = acc;
            }
            int bestCandidate = -1;
            double bestPot = 0;
            double[] bestDist = null;
            for (int i = 0; i < trials; i++) {
                int cand = searchLeft(cum, rand[i]);
                if (cand > n - 1) {
                    cand = n - 1;
                }
                double cSq = dot(x[cand], x[cand]);
                double[] dist = new double[n];
                double p = 0;
                for (int t = 0; t < n; t++) {
                    dist[t] = Math.min(closest[t], sqDist(x[cand], cSq, x[t], xSq[t]));
                    p += dist[t];
                }
                if (bestDist == null || p < bestPot) {
                    bestPot = p;
                    bestCandidate = cand;
                    bestDist = dist;
                }
            }
            centers[c] = x[bestCandidate].clone();
            closest = bestDist;
            pot = bestPot;
        }
        return centers;
    }

    /** numpy {@code searchsorted(a, v)} (side left): the first index with {@code a[i] >= v}. */
    private static int searchLeft(double[] a, double v) {
        int lo = 0;
        int hi = a.length;
        while (lo < hi) {
            int mid = (lo + hi) >>> 1;
            if (a[mid] < v) {
                lo = mid + 1;
            } else {
                hi = mid;
            }
        }
        return lo;
    }

    /** One E-step: labels by {@code |c|^2 - 2 x.c} (the first centre on a tie). */
    private static void assign(double[][] x, double[][] centers, int[] labels) {
        int k = centers.length;
        double[] cSq = new double[k];
        for (int j = 0; j < k; j++) {
            cSq[j] = dot(centers[j], centers[j]);
        }
        for (int t = 0; t < x.length; t++) {
            double min = cSq[0] + -2.0 * dot(x[t], centers[0]);
            int label = 0;
            for (int j = 1; j < k; j++) {
                double d = cSq[j] + -2.0 * dot(x[t], centers[j]);
                if (d < min) {
                    min = d;
                    label = j;
                }
            }
            labels[t] = label;
        }
    }

    /** scikit-learn's {@code _kmeans_single_lloyd}. */
    private static Single lloyd(double[][] x, double[][] centers, double tol) {
        int n = x.length;
        int k = centers.length;
        int f = x[0].length;
        int[] labels = new int[n];
        int[] labelsOld = new int[n];
        java.util.Arrays.fill(labels, -1);
        java.util.Arrays.fill(labelsOld, -1);
        boolean strict = false;
        for (int iter = 0; iter < MAX_ITER; iter++) {
            assign(x, centers, labels);
            // M-step, summed per chunk of 256 samples, the chunks added in order
            double[][] next = new double[k][f];
            double[] weight = new double[k];
            for (int start = 0; start < n; start += CHUNK) {
                int end = Math.min(n, start + CHUNK);
                double[][] chunk = new double[k][f];
                double[] chunkWeight = new double[k];
                for (int t = start; t < end; t++) {
                    chunkWeight[labels[t]] += 1;
                    for (int j = 0; j < f; j++) {
                        chunk[labels[t]][j] += x[t][j];
                    }
                }
                for (int c = 0; c < k; c++) {
                    weight[c] += chunkWeight[c];
                    for (int j = 0; j < f; j++) {
                        next[c][j] += chunk[c][j];
                    }
                }
            }
            relocateEmpty(x, centers, next, weight, labels);
            int argmax = 0;
            for (int c = 1; c < k; c++) {
                if (weight[c] > weight[argmax]) {
                    argmax = c;
                }
            }
            for (int c = 0; c < k; c++) {
                if (weight[c] > 0) {
                    double alpha = 1.0 / weight[c];
                    for (int j = 0; j < f; j++) {
                        next[c][j] *= alpha;
                    }
                } else {
                    next[c] = next[argmax].clone();
                }
            }
            double shiftTot = 0;
            for (int c = 0; c < k; c++) {
                double s = 0;
                for (int j = 0; j < f; j++) {
                    double d = next[c][j] - centers[c][j];
                    s += d * d;
                }
                double shift = Math.sqrt(s);
                shiftTot += shift * shift;
            }
            centers = next;
            if (java.util.Arrays.equals(labels, labelsOld)) {
                strict = true;
                break;
            }
            if (shiftTot <= tol) {
                break;
            }
            System.arraycopy(labels, 0, labelsOld, 0, n);
        }
        if (!strict) {
            assign(x, centers, labels);
        }
        double inertia = 0;
        for (int t = 0; t < n; t++) {
            double s = 0;
            for (int j = 0; j < f; j++) {
                double d = x[t][j] - centers[labels[t]][j];
                s += d * d;
            }
            inertia += s;
        }
        return new Single(labels.clone(), inertia, centers);
    }

    /** scikit-learn's {@code _relocate_empty_clusters_dense}: an empty cluster takes the sample farthest from its centre. */
    private static void relocateEmpty(double[][] x, double[][] old, double[][] next, double[] weight, int[] labels) {
        int k = weight.length;
        java.util.List<Integer> empty = new java.util.ArrayList<>();
        for (int c = 0; c < k; c++) {
            if (weight[c] == 0) {
                empty.add(c);
            }
        }
        if (empty.isEmpty()) {
            return;
        }
        int n = x.length;
        double[] dist = new double[n];
        double max = 0;
        for (int t = 0; t < n; t++) {
            double s = 0;
            for (int j = 0; j < x[t].length; j++) {
                double d = x[t][j] - old[labels[t]][j];
                s += d * d;
            }
            dist[t] = s;
            max = Math.max(max, s);
        }
        if (max == 0) {
            return;
        }
        Integer[] order = new Integer[n];
        for (int t = 0; t < n; t++) {
            order[t] = t;
        }
        java.util.Arrays.sort(order, (a, b) -> Double.compare(dist[b], dist[a]));
        for (int i = 0; i < empty.size(); i++) {
            int newId = empty.get(i);
            int far = order[i];
            int oldId = labels[far];
            for (int j = 0; j < x[far].length; j++) {
                next[oldId][j] -= x[far][j];
                next[newId][j] = x[far][j];
            }
            weight[newId] = 1;
            weight[oldId] -= 1;
        }
    }

    /** Two labelings equal up to a renaming of the clusters. */
    private static boolean sameClustering(int[] a, int[] b, int k) {
        int[] map = new int[k];
        java.util.Arrays.fill(map, -1);
        for (int i = 0; i < a.length; i++) {
            if (map[a[i]] == -1) {
                map[a[i]] = b[i];
            } else if (map[a[i]] != b[i]) {
                return false;
            }
        }
        return true;
    }
}
