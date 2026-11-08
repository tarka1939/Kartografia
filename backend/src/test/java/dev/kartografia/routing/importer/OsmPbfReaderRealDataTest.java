package dev.kartografia.routing.importer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

/**
 * Checks the PBF reader on the real Pomorskie extract. Skipped when the (uncommitted) data file is absent,
 * so it runs locally after the extract has been downloaded into data/.
 */
class OsmPbfReaderRealDataTest {

    private static final Path PBF = Path.of("..", "data", "pomorskie-2026-11-08.osm.pbf");
    /** A small box around Gdansk Wrzeszcz. */
    private static final BoundingBox BOX = new BoundingBox(54.37, 18.59, 54.39, 18.62);

    @Test
    void readsAConsistentGraphAndIsDeterministic() throws Exception {
        assumeTrue(Files.exists(PBF), "PBF extract not downloaded");

        ImportedGraph first = GraphBuilder.build(new OsmPbfReader().read(PBF, BOX));
        ImportedGraph second = GraphBuilder.build(new OsmPbfReader().read(PBF, BOX));

        assertThat(first.junctions()).hasSizeGreaterThan(1000);
        assertThat(first.segments()).hasSizeGreaterThan(1000);
        // Parallel parsing must not change the result.
        assertThat(second.junctions()).hasSameSizeAs(first.junctions());
        assertThat(second.segments().stream().map(Segment::segId).toList())
                .isEqualTo(first.segments().stream().map(Segment::segId).toList());

        Set<Long> ids = first.junctions().stream().map(Junction::osmId).collect(Collectors.toSet());
        for (Segment s : first.segments()) {
            assertThat(ids).contains(s.fromOsmId(), s.toOsmId());
            assertThat(s.lengthM()).isGreaterThan(0.0);
            assertThat(s.foot() || s.bike()).isTrue();
            for (int i = 0; i < s.geometry().length; i += 2) {
                assertThat(BOX.contains(s.geometry()[i], s.geometry()[i + 1])).isTrue();
            }
        }
    }
}
