package dev.kartografia.routing.bench;

import java.util.List;

/** Results of one engine: one cell per bucket, in bucket order. Non-comparable engines are probes, not routing engines. */
public record EngineResult(String name, boolean comparable, List<Cell> cells) {
}
