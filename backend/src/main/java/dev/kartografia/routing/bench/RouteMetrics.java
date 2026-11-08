package dev.kartografia.routing.bench;

/** Length in metres and travel time in seconds of the route an engine found (NaN when there is none). */
public record RouteMetrics(boolean found, double distanceM, double timeS) {
}
