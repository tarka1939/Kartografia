package dev.kartografia.routing.bench;

/**
 * What one engine returned for one pair.
 *
 * @param found   false when the engine found no route
 * @param cost    route cost in seconds (NaN for engines that do not route, such as the snapping probe)
 * @param nanos   time the engine is charged for this query
 * @param settled nodes settled, or -1 when the engine does not report it
 */
public record Outcome(boolean found, double cost, long nanos, int settled) {
}
