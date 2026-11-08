package dev.kartografia.routing.bench;

/** The settings of a run that are not part of the per-profile result. */
public record RunInfo(long seed, int pairsPerBucket, Environment environment) {
}
