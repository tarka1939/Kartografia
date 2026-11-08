package dev.kartografia.routing.graph;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import dev.kartografia.routing.cost.Profile;
import dev.kartografia.routing.importer.BoundingBox;
import dev.kartografia.routing.importer.GraphBuilder;
import dev.kartografia.routing.importer.ImportedGraph;
import dev.kartografia.routing.importer.OsmXmlReader;
import java.nio.file.Path;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class RoutingGraphTest {

    static final BoundingBox BBOX = new BoundingBox(54.340, 18.640, 54.370, 18.680);
    static ImportedGraph imported;

    @BeforeAll
    static void load() throws Exception {
        Path mini = Path.of(RoutingGraphTest.class.getResource("/mini.osm").toURI());
        imported = GraphBuilder.build(new OsmXmlReader().read(mini, BBOX));
    }

    static boolean hasArc(RoutingGraph g, long fromOsm, long toOsm) {
        int from = g.indexOf(fromOsm);
        for (int a = g.outBegin(from); a < g.outEnd(from); a++) {
            if (g.osmId(g.head(a)) == toOsm) return true;
        }
        return false;
    }

    @Test
    void footGraphHasTwoArcsPerSegment() {
        RoutingGraph g = RoutingGraph.from(imported, Profile.FOOT);
        assertThat(g.nodeCount()).isEqualTo(18);
        assertThat(g.arcCount()).isEqualTo(32);   // 16 segments, pedestrians ignore one-ways
        assertThat(hasArc(g, 7, 4)).isTrue();     // against the one-way of way 102
    }

    @Test
    void bikeGraphDropsFootwaysAndStepsAndRespectsOneWays() {
        RoutingGraph g = RoutingGraph.from(imported, Profile.BIKE);
        // 14 bikeable segments (not footway 107 and steps 108); 4 of them are one-way (102, 104 x2, 109).
        assertThat(g.arcCount()).isEqualTo(10 * 2 + 4);
        assertThat(hasArc(g, 4, 7)).isTrue();
        assertThat(hasArc(g, 7, 4)).isFalse();
        assertThat(hasArc(g, 7, 8)).isTrue();     // oneway:bicycle=no
        assertThat(hasArc(g, 8, 7)).isTrue();
        assertThat(hasArc(g, 8, 16)).isFalse();   // footway
        assertThat(hasArc(g, 16, 17)).isFalse();  // steps
        assertThat(hasArc(g, 18, 17)).isTrue();   // oneway=-1 was flipped by the importer
        assertThat(hasArc(g, 17, 18)).isFalse();
        assertThat(hasArc(g, 9, 10)).isTrue();    // roundabout, only in driving direction
        assertThat(hasArc(g, 10, 9)).isTrue();    // the other roundabout segment goes 10 -> 9
    }

    @Test
    void arcCostIsLengthOverSpeed() {
        RoutingGraph g = RoutingGraph.from(imported, Profile.FOOT);
        int a = g.indexOf(1);
        int arc = g.outBegin(a);
        assertThat(g.head(arc)).isEqualTo(g.indexOf(2));
        assertThat(g.cost(arc)).isCloseTo(g.lengthM(arc) / Profile.FOOT.speedMps("residential", null), within(1e-9));
        assertThat(g.cost(arc)).isCloseTo(64.9 / (5.0 / 3.6), within(0.5));
    }

    @Test
    void forwardAndReverseAdjacencyAgree() {
        for (Profile p : Profile.values()) {
            RoutingGraph g = RoutingGraph.from(imported, p);
            int inTotal = 0;
            for (int n = 0; n < g.nodeCount(); n++) {
                for (int k = g.inBegin(n); k < g.inEnd(n); k++) {
                    int arc = g.inArc(k);
                    assertThat(g.head(arc)).isEqualTo(n);
                    inTotal++;
                }
                for (int a = g.outBegin(n); a < g.outEnd(n); a++) {
                    assertThat(g.tail(a)).isEqualTo(n);
                }
            }
            assertThat(inTotal).isEqualTo(g.arcCount());
        }
    }

    @Test
    void indexOfUnknownNodeIsMinusOne() {
        assertThat(RoutingGraph.from(imported, Profile.FOOT).indexOf(999_999L)).isEqualTo(-1);
    }
}
