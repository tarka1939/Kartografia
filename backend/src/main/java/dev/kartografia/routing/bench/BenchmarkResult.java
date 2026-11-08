package dev.kartografia.routing.bench;

import java.util.List;

public record BenchmarkResult(String profile, int warmupPasses, int measuredPasses, List<Bucket> buckets, List<EngineResult> engines) {
}
