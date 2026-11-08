package dev.kartografia.routing.graph;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.kartografia.routing.MiniGraph;
import dev.kartografia.routing.cost.Profile;
import org.junit.jupiter.api.Test;

/**
 * Component structure of mini.osm, worked out by hand from the comment in that file.
 * Foot (one-ways ignored, steps allowed): main component {1,2,4,5,6,7,8,16,17,18,20,25,26} = 13 nodes; the roundabout {9,10,13}
 * and the clipped pair {23,24} are islands.
 * Bike: the main component is {1,2,4,5,6,20,25,26} = 8 nodes. Node 7 can be reached from 4 but only via the one-way 4->7, so {7,8}
 * is a separate component, as are the roundabout {9,10,13}, {23,24}, and the single nodes 16, 17, 18.
 */
class GraphStoreTest {

    @Test
    void notReadyUntilLoadedAndAfterUnload() {
        GraphStore store = new GraphStore();
        assertThat(store.isReady()).isFalse();
        assertThatThrownBy(() -> store.profile(Profile.BIKE)).isInstanceOf(IllegalStateException.class);

        store.load(MiniGraph.build());
        assertThat(store.isReady()).isTrue();
        store.unload();
        assertThat(store.isReady()).isFalse();
    }

    @Test
    void largestComponentSizesMatchTheHandCount() {
        GraphStore store = new GraphStore();
        store.load(MiniGraph.build());

        assertThat(store.profile(Profile.FOOT).largestComponentSize()).isEqualTo(13);
        assertThat(store.profile(Profile.BIKE).largestComponentSize()).isEqualTo(8);
        assertThat(store.profile(Profile.BIKE).graph().nodeCount()).isEqualTo(18);
    }

    @Test
    void footSnapSkipsTheRoundaboutIsland() {
        GraphStore store = new GraphStore();
        store.load(MiniGraph.build());
        var foot = store.profile(Profile.FOOT);

        // Just north of roundabout node 10 (54.352, 18.653): the nearest main-network node is 25, about 122 m away.
        NodeSnapper.Snap snap = foot.snapper().nearest(54.3521, 18.6531);
        assertThat(foot.graph().osmId(snap.node())).isEqualTo(25);
        assertThat(snap.distanceM()).isBetween(110.0, 150.0);
    }

    @Test
    void bikeSnapOfTheDeadEndNodeGoesToTheMainComponent() {
        GraphStore store = new GraphStore();
        store.load(MiniGraph.build());
        var bike = store.profile(Profile.BIKE);

        // Node 7 (54.350, 18.654) is only reachable one way for bikes, so the snap goes to node 4, about 65 m west.
        NodeSnapper.Snap snap = bike.snapper().nearest(54.350, 18.654);
        assertThat(bike.graph().osmId(snap.node())).isEqualTo(4);
    }

    @Test
    void boundsCoverAllJunctions() {
        GraphStore store = new GraphStore();
        store.load(MiniGraph.build());
        var bounds = store.bounds();
        // Lowest junction is 18 (54.347; node 19 lies on an excluded way). Highest are 9, 10, 13 (54.352; nodes 11 and 12 are
        // intermediate points of a segment, not junctions).
        assertThat(bounds.minLat()).isEqualTo(54.347);
        assertThat(bounds.maxLat()).isEqualTo(54.352);
        assertThat(bounds.minLon()).isEqualTo(18.650);
        assertThat(bounds.maxLon()).isEqualTo(18.657);
    }
}
