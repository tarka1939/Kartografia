package dev.kartografia.routing.bench;

import java.util.List;

public record Comparison(String profile, String engine, List<BucketComparison> buckets) {
}
