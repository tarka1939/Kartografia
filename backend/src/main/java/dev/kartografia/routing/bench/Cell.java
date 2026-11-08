package dev.kartografia.routing.bench;

/**
 * One engine in one bucket. Each pair first contributes the median of its measured repeats; these figures are over the pairs.
 *
 * @param medianSettled median over pairs of the settled-node count, or -1 when the engine does not report it
 */
public record Cell(int pairs, double medianMs, double p95Ms, double meanMs, double medianSettled) {
}
