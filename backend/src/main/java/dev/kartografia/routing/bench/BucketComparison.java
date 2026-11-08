package dev.kartografia.routing.bench;

/**
 * Another engine's route against ours in one bucket. Ratios are theirs divided by ours, over the pairs they found a route for; they are
 * NaN when there is none. {@code pairs} counts all pairs of the bucket, {@code notFound} those without a route from them.
 */
public record BucketComparison(String bucket, int pairs, int notFound, double medianDistanceRatio, double p5DistanceRatio,
                               double p95DistanceRatio, double medianTimeRatio) {
}
