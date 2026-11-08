package dev.kartografia.routing.bench;

/** One benchmark query: node indices of the profile graph and the index of the distance bucket it belongs to. */
public record Pair(int source, int target, int bucket) {
}
