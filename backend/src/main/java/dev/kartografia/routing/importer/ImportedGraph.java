package dev.kartografia.routing.importer;

import java.util.List;

public record ImportedGraph(List<Junction> junctions, List<Segment> segments) {
}
