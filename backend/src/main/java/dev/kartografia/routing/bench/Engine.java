package dev.kartografia.routing.bench;

/** Something that answers a pair and can be timed: one of our algorithms, GDS, or a probe such as the snapper. */
public interface Engine {

    String name();

    Outcome route(Pair pair);

    /** True when the returned cost must equal the cost of the other comparable engines (checked on every call). */
    default boolean comparable() {
        return true;
    }
}
