package dev.kartografia.routing.importer;

/** A graph node: an OSM node where roads meet or end. */
public record Junction(long osmId, double lat, double lon) {
}
