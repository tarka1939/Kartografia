package dev.kartografia.routing.bench;

import dev.kartografia.routing.graph.Geo;
import dev.kartografia.routing.graph.RoutingGraph;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

/**
 * Draws the benchmark pairs: uniformly random ordered pairs of candidate nodes, kept when their straight-line distance falls into a
 * bucket that still has room. The result depends only on the arguments (same seed, same pairs), and it is an error when a bucket
 * cannot be filled, so a benchmark never silently runs on fewer pairs than it claims.
 */
public final class PairSampler {

    private static final long MAX_DRAWS = 5_000_000L;

    private PairSampler() {
    }

    public static List<Pair> sample(RoutingGraph graph, int[] candidates, long seed, List<Bucket> buckets, int perBucket) {
        if (candidates.length < 2) throw new IllegalStateException("Need at least two candidate nodes, got " + candidates.length);
        Random random = new Random(seed);
        int[] filled = new int[buckets.size()];
        int remaining = perBucket * buckets.size();
        Set<Long> seen = new HashSet<>();
        List<Pair> pairs = new ArrayList<>(remaining);

        for (long draw = 0; draw < MAX_DRAWS && remaining > 0; draw++) {
            int a = candidates[random.nextInt(candidates.length)];
            int b = candidates[random.nextInt(candidates.length)];
            if (a == b) continue;
            double meters = Geo.haversineMeters(graph.lat(a), graph.lon(a), graph.lat(b), graph.lon(b));
            int bucket = bucketOf(buckets, meters);
            if (bucket < 0 || filled[bucket] >= perBucket) continue;
            if (!seen.add(((long) a << 32) | (b & 0xFFFFFFFFL))) continue;
            filled[bucket]++;
            remaining--;
            pairs.add(new Pair(a, b, bucket));
        }
        for (int i = 0; i < buckets.size(); i++) {
            if (filled[i] < perBucket) {
                throw new IllegalStateException("Could not fill bucket '" + buckets.get(i).name() + "': found " + filled[i] + " of "
                        + perBucket + " pairs in " + MAX_DRAWS + " draws");
            }
        }
        return pairs;
    }

    private static int bucketOf(List<Bucket> buckets, double meters) {
        for (int i = 0; i < buckets.size(); i++) if (buckets.get(i).contains(meters)) return i;
        return -1;
    }
}
