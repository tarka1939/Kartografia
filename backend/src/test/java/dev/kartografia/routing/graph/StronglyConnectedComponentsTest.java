package dev.kartografia.routing.graph;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Random;
import org.junit.jupiter.api.Test;

class StronglyConnectedComponentsTest {

    private static RoutingGraph graph(int n, int[][] arcs) {
        RoutingGraph.Builder b = new RoutingGraph.Builder();
        for (int i = 0; i < n; i++) b.addNode(i, 54.35 + i * 1e-4, 18.65);
        int seg = 0;
        for (int[] a : arcs) b.addArc(a[0], a[1], 1.0, 1.0, seg++, false);
        return b.build();
    }

    @Test
    void cycleWithTailAndSeparatePair() {
        // 0 -> 1 -> 2 -> 0 is a cycle, 2 -> 3 leaves it, 3 <-> 4 is a pair, 5 is alone.
        RoutingGraph g = graph(6, new int[][] {{0, 1}, {1, 2}, {2, 0}, {2, 3}, {3, 4}, {4, 3}});
        int[] ids = StronglyConnectedComponents.componentIds(g);

        assertThat(ids[0]).isEqualTo(ids[1]).isEqualTo(ids[2]);
        assertThat(ids[3]).isEqualTo(ids[4]);
        assertThat(ids[0]).isNotEqualTo(ids[3]);
        assertThat(ids[5]).isNotEqualTo(ids[0]).isNotEqualTo(ids[3]);

        int[] sizes = StronglyConnectedComponents.sizes(ids);
        assertThat(sizes[StronglyConnectedComponents.largestId(ids)]).isEqualTo(3);
    }

    @Test
    void oneWayChainIsAllSingletons() {
        RoutingGraph g = graph(4, new int[][] {{0, 1}, {1, 2}, {2, 3}});
        int[] ids = StronglyConnectedComponents.componentIds(g);
        assertThat(ids).doesNotHaveDuplicates();
    }

    @Test
    void sameComponentIffMutuallyReachable() {
        for (long seed = 1; seed <= 300; seed++) {
            Random rnd = new Random(seed);
            int n = 2 + rnd.nextInt(30);
            int m = rnd.nextInt(3 * n);
            int[][] arcs = new int[m][];
            boolean[][] reach = new boolean[n][n];
            for (int i = 0; i < n; i++) reach[i][i] = true;
            for (int k = 0; k < m; k++) {
                int a = rnd.nextInt(n);
                int c = rnd.nextInt(n);
                arcs[k] = new int[] {a, c};
                reach[a][c] = true;
            }
            for (int k = 0; k < n; k++) // Floyd-Warshall transitive closure
                for (int i = 0; i < n; i++)
                    for (int j = 0; j < n; j++)
                        if (reach[i][k] && reach[k][j]) reach[i][j] = true;

            int[] ids = StronglyConnectedComponents.componentIds(graph(n, arcs));
            for (int i = 0; i < n; i++)
                for (int j = 0; j < n; j++)
                    assertThat(ids[i] == ids[j]).as("seed %d nodes %d,%d", seed, i, j)
                            .isEqualTo(reach[i][j] && reach[j][i]);
        }
    }

    @Test
    void veryLongCycleDoesNotOverflowTheStack() {
        int n = 300_000;
        int[][] arcs = new int[n][];
        for (int i = 0; i < n; i++) arcs[i] = new int[] {i, (i + 1) % n};
        int[] ids = StronglyConnectedComponents.componentIds(graph(n, arcs));
        assertThat(StronglyConnectedComponents.sizes(ids)[StronglyConnectedComponents.largestId(ids)]).isEqualTo(n);
    }
}
