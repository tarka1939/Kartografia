package dev.kartografia.routing.graph;

import dev.kartografia.routing.cost.Profile;
import dev.kartografia.routing.importer.ImportedGraph;
import dev.kartografia.routing.importer.Junction;
import dev.kartografia.routing.importer.Segment;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Directed weighted graph in compressed sparse row (CSR) form, for one profile.
 *
 * <p>Nodes are 0..n-1. Arcs are numbered 0..m-1 and sorted by tail, so the outgoing arcs of node u are exactly the arc ids
 * {@code outBegin(u) .. outEnd(u)-1}. A second index lists, for each node, the arcs that enter it (needed by the backward
 * search of the bidirectional algorithm). Everything is plain arrays: no objects per arc, easy to reason about.
 */
public final class RoutingGraph {

    private final long[] osmId;
    private final double[] lat;
    private final double[] lon;
    private final Map<Long, Integer> indexByOsmId;

    private final int[] firstOut;      // size n+1
    private final int[] tail;          // per arc
    private final int[] head;          // per arc
    private final double[] cost;       // per arc, seconds
    private final double[] lengthM;    // per arc
    private final int[] segmentIndex;  // per arc: which imported segment it came from (to draw geometry)
    private final boolean[] reversed;  // per arc: travelled from the segment's end to its start

    private final int[] firstIn;       // size n+1
    private final int[] inArcs;        // arc ids grouped by head

    private RoutingGraph(Builder b) {
        int n = b.osmIds.size();
        int m = b.arcs.size();
        this.osmId = new long[n];
        this.lat = new double[n];
        this.lon = new double[n];
        this.indexByOsmId = new HashMap<>(n * 2);
        for (int i = 0; i < n; i++) {
            osmId[i] = b.osmIds.get(i);
            lat[i] = b.lats.get(i);
            lon[i] = b.lons.get(i);
            indexByOsmId.put(osmId[i], i);
        }

        // Counting sort of arcs by tail. Invariant after the loop: firstOut[u] is the first arc id of node u.
        firstOut = new int[n + 1];
        for (Builder.Arc a : b.arcs) firstOut[a.from + 1]++;
        for (int u = 0; u < n; u++) firstOut[u + 1] += firstOut[u];
        int[] fill = java.util.Arrays.copyOf(firstOut, n);
        tail = new int[m];
        head = new int[m];
        cost = new double[m];
        lengthM = new double[m];
        segmentIndex = new int[m];
        reversed = new boolean[m];
        for (Builder.Arc a : b.arcs) {
            int id = fill[a.from]++;
            tail[id] = a.from;
            head[id] = a.to;
            cost[id] = a.cost;
            lengthM[id] = a.lengthM;
            segmentIndex[id] = a.segmentIndex;
            reversed[id] = a.reversed;
        }

        // Same trick for the incoming index, grouped by head.
        firstIn = new int[n + 1];
        for (int arc = 0; arc < m; arc++) firstIn[head[arc] + 1]++;
        for (int u = 0; u < n; u++) firstIn[u + 1] += firstIn[u];
        int[] fillIn = java.util.Arrays.copyOf(firstIn, n);
        inArcs = new int[m];
        for (int arc = 0; arc < m; arc++) inArcs[fillIn[head[arc]]++] = arc;
    }

    /**
     * Expands the imported segments into directed arcs for a profile: a forward arc when the profile may use the segment,
     * and a backward arc when it may also travel against the stored direction (see {@link Profile#allowsBackward}).
     */
    public static RoutingGraph from(ImportedGraph imported, Profile profile) {
        Builder b = new Builder();
        for (Junction j : imported.junctions()) b.addNode(j.osmId(), j.lat(), j.lon());
        List<Segment> segments = imported.segments();
        for (int i = 0; i < segments.size(); i++) {
            Segment s = segments.get(i);
            int from = b.indexOf(s.fromOsmId());
            int to = b.indexOf(s.toOsmId());
            if (from < 0 || to < 0) continue;
            double seconds = profile.travelSeconds(s);
            if (profile.allowsForward(s)) b.addArc(from, to, seconds, s.lengthM(), i, false);
            if (profile.allowsBackward(s)) b.addArc(to, from, seconds, s.lengthM(), i, true);
        }
        return b.build();
    }

    public int nodeCount() {
        return osmId.length;
    }

    public int arcCount() {
        return head.length;
    }

    public long osmId(int node) {
        return osmId[node];
    }

    /** Index of the node with this OSM id, or -1. */
    public int indexOf(long osmNodeId) {
        return indexByOsmId.getOrDefault(osmNodeId, -1);
    }

    public double lat(int node) {
        return lat[node];
    }

    public double lon(int node) {
        return lon[node];
    }

    public int outBegin(int node) {
        return firstOut[node];
    }

    public int outEnd(int node) {
        return firstOut[node + 1];
    }

    public int inBegin(int node) {
        return firstIn[node];
    }

    public int inEnd(int node) {
        return firstIn[node + 1];
    }

    /** The arc id stored at position k of the incoming index (inBegin(n) <= k < inEnd(n)). */
    public int inArc(int k) {
        return inArcs[k];
    }

    public int tail(int arc) {
        return tail[arc];
    }

    public int head(int arc) {
        return head[arc];
    }

    public double cost(int arc) {
        return cost[arc];
    }

    public double lengthM(int arc) {
        return lengthM[arc];
    }

    public int segmentIndex(int arc) {
        return segmentIndex[arc];
    }

    public boolean reversed(int arc) {
        return reversed[arc];
    }

    /** Collects nodes and arcs, then freezes them into CSR arrays. */
    public static final class Builder {

        private record Arc(int from, int to, double cost, double lengthM, int segmentIndex, boolean reversed) {
        }

        private final List<Long> osmIds = new ArrayList<>();
        private final List<Double> lats = new ArrayList<>();
        private final List<Double> lons = new ArrayList<>();
        private final Map<Long, Integer> index = new HashMap<>();
        private final List<Arc> arcs = new ArrayList<>();

        /** Returns the new node's index. */
        public int addNode(long osmId, double lat, double lon) {
            int i = osmIds.size();
            osmIds.add(osmId);
            lats.add(lat);
            lons.add(lon);
            index.put(osmId, i);
            return i;
        }

        public int indexOf(long osmId) {
            return index.getOrDefault(osmId, -1);
        }

        public void addArc(int from, int to, double cost, double lengthM, int segmentIndex, boolean reversed) {
            if (cost < 0) throw new IllegalArgumentException("Negative arc cost breaks Dijkstra and A*");
            arcs.add(new Arc(from, to, cost, lengthM, segmentIndex, reversed));
        }

        /** Straight-line distance between two nodes already added. */
        public double distanceMeters(int a, int b) {
            return Geo.haversineMeters(lats.get(a), lons.get(a), lats.get(b), lons.get(b));
        }

        public RoutingGraph build() {
            return new RoutingGraph(this);
        }
    }
}
