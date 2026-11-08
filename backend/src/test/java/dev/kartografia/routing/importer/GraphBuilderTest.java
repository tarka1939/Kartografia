package dev.kartografia.routing.importer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import java.net.URISyntaxException;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class GraphBuilderTest {

    static final BoundingBox BBOX = new BoundingBox(54.340, 18.640, 54.370, 18.680);
    static ImportedGraph graph;

    @BeforeAll
    static void load() throws Exception {
        graph = GraphBuilder.build(new OsmXmlReader().read(miniFile(), BBOX));
    }

    static Path miniFile() throws URISyntaxException {
        return Path.of(GraphBuilderTest.class.getResource("/mini.osm").toURI());
    }

    static Segment seg(long wayId, long from, long to) {
        List<Segment> hits = graph.segments().stream()
                .filter(s -> s.wayId() == wayId && s.fromOsmId() == from && s.toOsmId() == to)
                .toList();
        assertThat(hits).as("segment way %d %d->%d", wayId, from, to).hasSize(1);
        return hits.get(0);
    }

    @Test
    void countsMatchHandComputedExpectation() {
        assertThat(graph.junctions()).hasSize(18);
        assertThat(graph.segments()).hasSize(16);
    }

    @Test
    void junctionsAreSharedNodesAndWayEndsOnly() {
        Set<Long> ids = graph.junctions().stream().map(Junction::osmId).collect(Collectors.toSet());
        assertThat(ids).containsExactlyInAnyOrder(
                1L, 2L, 4L, 5L, 6L, 7L, 8L, 9L, 10L, 13L, 16L, 17L, 18L, 20L, 23L, 24L, 25L, 26L);
        // 3 is an intermediate node, 11/12 are intermediate on the roundabout, 19 only belongs to an excluded way.
        assertThat(ids).doesNotContain(3L, 11L, 12L, 19L, 14L, 15L, 22L);
    }

    @Test
    void everySegmentEndpointIsAJunction() {
        Set<Long> ids = graph.junctions().stream().map(Junction::osmId).collect(Collectors.toSet());
        for (Segment s : graph.segments()) {
            assertThat(ids).contains(s.fromOsmId(), s.toOsmId());
        }
    }

    @Test
    void intermediateNodeStaysInGeometryAndLengthIsHaversine() {
        Segment s = seg(100, 2, 4);
        // n2, n3, n4 -> 3 points -> 6 numbers
        assertThat(s.geometry()).hasSize(6);
        assertThat(s.geometry()[0]).isEqualTo(54.350);
        assertThat(s.geometry()[1]).isEqualTo(18.651);
        assertThat(s.geometry()[4]).isEqualTo(54.350);
        assertThat(s.geometry()[5]).isEqualTo(18.653);
        // 0.002 deg of longitude at 54.35N is about 129.8 m
        assertThat(s.lengthM()).isCloseTo(129.8, within(1.0));
        assertThat(seg(100, 1, 2).lengthM()).isCloseTo(64.9, within(0.6));
        // 0.002 deg of latitude is about 222.4 m (way 101 splits into two 0.001 deg pieces)
        assertThat(seg(101, 5, 2).lengthM()).isCloseTo(111.2, within(0.6));
    }

    @Test
    void streetsAreOpenToBothModes() {
        Segment s = seg(100, 1, 2);
        assertThat(s.foot()).isTrue();
        assertThat(s.bike()).isTrue();
        assertThat(s.bikeOneWay()).isFalse();
        assertThat(s.highway()).isEqualTo("residential");
    }

    @Test
    void onewayYesIsOneWayForBikesOnly() {
        Segment s = seg(102, 4, 7);
        assertThat(s.bikeOneWay()).isTrue();
        assertThat(s.foot()).isTrue();
        assertThat(s.bike()).isTrue();
    }

    @Test
    void onewayBicycleNoAndOppositeCyclewayAreTwoWayForBikes() {
        assertThat(seg(103, 7, 8).bikeOneWay()).isFalse();
        assertThat(seg(112, 20, 25).bikeOneWay()).isFalse();
    }

    @Test
    void roundaboutIsSplitAtJunctionsAndOneWay() {
        Segment a = seg(104, 9, 10);
        Segment b = seg(104, 10, 9);
        assertThat(a.bikeOneWay()).isTrue();
        assertThat(b.bikeOneWay()).isTrue();
        assertThat(a.geometry()).hasSize(4);   // n9, n10
        assertThat(b.geometry()).hasSize(8);   // n10, n11, n12, n9
    }

    @Test
    void motorwayAndPrivateServiceAreExcluded() {
        assertThat(graph.segments()).noneMatch(s -> s.wayId() == 106 || s.wayId() == 110);
    }

    @Test
    void footwayAndStepsAreNotBikeable() {
        assertThat(seg(107, 8, 16).bike()).isFalse();
        assertThat(seg(107, 8, 16).foot()).isTrue();
        assertThat(seg(108, 16, 17).bike()).isFalse();
        assertThat(seg(108, 16, 17).foot()).isTrue();
    }

    @Test
    void onewayMinusOneIsNormalisedByReversingTheEdge() {
        // Way 109 is drawn n17 -> n18 with oneway=-1, so traffic goes n18 -> n17.
        Segment s = seg(109, 18, 17);
        assertThat(s.bikeOneWay()).isTrue();
        assertThat(s.geometry()[0]).isEqualTo(54.347);   // starts at n18
        assertThat(s.geometry()[2]).isEqualTo(54.348);   // ends at n17
        assertThat(graph.segments()).noneMatch(x -> x.wayId() == 109 && x.fromOsmId() == 17);
    }

    @Test
    void cyclewayIsOpenToBoth() {
        Segment s = seg(111, 6, 20);
        assertThat(s.bike()).isTrue();
        assertThat(s.foot()).isTrue();
    }

    @Test
    void wayLeavingTheBboxIsClippedIntoRuns() {
        // Way 114: n25 n26 [n22 outside] n23 n24 -> two segments, n22 is not in the graph.
        assertThat(graph.segments().stream().filter(s -> s.wayId() == 114)).hasSize(2);
        seg(114, 25, 26);
        seg(114, 23, 24);
    }

    @Test
    void segmentIdsAreUnique() {
        long distinct = graph.segments().stream().map(Segment::segId).distinct().count();
        assertThat(distinct).isEqualTo(graph.segments().size());
    }
}
