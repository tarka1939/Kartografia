package dev.kartografia.routing.algo;

/**
 * Outcome of a search.
 *
 * @param found   false when the target is unreachable
 * @param cost    total cost in seconds (infinity when not found)
 * @param nodes   node indices from source to target
 * @param arcs    arc ids between consecutive nodes ({@code arcs.length == nodes.length - 1})
 * @param settled number of nodes taken off the queue and finalised (both directions summed); the "visited nodes" statistic
 * @param nanos   wall-clock time of the search in nanoseconds
 */
public record PathResult(boolean found, double cost, int[] nodes, int[] arcs, int settled, long nanos) {

    static PathResult notFound(int settled, long nanos) {
        return new PathResult(false, Double.POSITIVE_INFINITY, new int[0], new int[0], settled, nanos);
    }

    static PathResult trivial(int node, long nanos) {
        return new PathResult(true, 0.0, new int[] {node}, new int[0], 1, nanos);
    }
}
