package dev.kartografia.routing.bench;

import java.util.ArrayList;
import java.util.List;

/**
 * Runs the measurement protocol of ADR-0006: {@code warmupPasses} unrecorded passes, then {@code measuredPasses} recorded ones. In a
 * pass each engine answers every pair in turn; the engine that goes first rotates from pass to pass. Every comparable engine must
 * agree on every pair, in every pass, or the run is aborted.
 */
public final class BenchmarkRunner {

    private static final double COST_TOLERANCE = 1e-6;

    private final int warmupPasses;
    private final int measuredPasses;

    public BenchmarkRunner(int warmupPasses, int measuredPasses) {
        if (warmupPasses < 0 || measuredPasses < 1) throw new IllegalArgumentException("need warmup >= 0 and at least one measured pass");
        this.warmupPasses = warmupPasses;
        this.measuredPasses = measuredPasses;
    }

    private record Reference(String engine, Outcome outcome) {
    }

    public BenchmarkResult run(String profile, List<Engine> engines, List<Pair> pairs, List<Bucket> buckets) {
        int engineCount = engines.size();
        double[][][] millis = new double[engineCount][pairs.size()][measuredPasses];
        double[][][] settled = new double[engineCount][pairs.size()][measuredPasses];
        Reference[] reference = new Reference[pairs.size()];

        for (int pass = 0; pass < warmupPasses + measuredPasses; pass++) {
            for (int k = 0; k < engineCount; k++) {
                int e = (pass + k) % engineCount;
                Engine engine = engines.get(e);
                for (int i = 0; i < pairs.size(); i++) {
                    Pair pair = pairs.get(i);
                    Outcome o = engine.route(pair);
                    if (engine.comparable()) reference[i] = check(engine, pair, o, reference[i], buckets);
                    if (pass >= warmupPasses) {
                        millis[e][i][pass - warmupPasses] = o.nanos() / 1_000_000.0;
                        settled[e][i][pass - warmupPasses] = o.settled();
                    }
                }
            }
        }

        List<EngineResult> results = new ArrayList<>();
        for (int e = 0; e < engineCount; e++) {
            List<Cell> cells = new ArrayList<>();
            for (int b = 0; b < buckets.size(); b++) cells.add(cell(b, pairs, millis[e], settled[e]));
            results.add(new EngineResult(engines.get(e).name(), engines.get(e).comparable(), cells));
        }
        return new BenchmarkResult(profile, warmupPasses, measuredPasses, buckets, results);
    }

    private static Cell cell(int bucket, List<Pair> pairs, double[][] millis, double[][] settled) {
        List<Double> times = new ArrayList<>();
        List<Double> counts = new ArrayList<>();
        for (int i = 0; i < pairs.size(); i++) {
            if (pairs.get(i).bucket() != bucket) continue;
            times.add(Statistics.median(millis[i]));
            counts.add(Statistics.median(settled[i]));
        }
        if (times.isEmpty()) return new Cell(0, 0, 0, 0, -1);
        double[] t = times.stream().mapToDouble(Double::doubleValue).toArray();
        double[] c = counts.stream().mapToDouble(Double::doubleValue).toArray();
        return new Cell(t.length, Statistics.median(t), Statistics.percentile(t, 95), Statistics.mean(t), Statistics.median(c));
    }

    private static Reference check(Engine engine, Pair pair, Outcome o, Reference ref, List<Bucket> buckets) {
        if (ref == null) return new Reference(engine.name(), o);
        Outcome r = ref.outcome();
        boolean same = o.found() == r.found()
                && (!o.found() || Math.abs(o.cost() - r.cost()) <= COST_TOLERANCE * Math.max(1.0, Math.abs(r.cost())));
        if (!same) {
            throw new DisagreementException("Engines disagree on pair " + pair.source() + "->" + pair.target() + " (bucket "
                    + buckets.get(pair.bucket()).name() + "): " + describe(ref.engine(), r) + " but " + describe(engine.name(), o));
        }
        return ref;
    }

    private static String describe(String engine, Outcome o) {
        return o.found() ? engine + " found cost " + o.cost() : engine + " found no route";
    }
}
