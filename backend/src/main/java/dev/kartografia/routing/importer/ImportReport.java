package dev.kartografia.routing.importer;

/** Counts read back from the database after an import. */
public record ImportReport(long junctions, long segments) {
}
