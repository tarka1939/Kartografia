package dev.kartografia.routing.bench;

import java.util.ArrayList;
import java.util.List;

/** Compares the routes of another engine with ours, pair by pair, and summarises the ratios per bucket. */
public final class RouteComparison {

    private RouteComparison() {
    }

    /** @param ours  route of ours for every pair (always found: the pairs come from one strongly connected component) */
    public static Comparison compute(String profile, String engine, List<Bucket> buckets, List<Pair> pairs, RouteMetrics[] ours,
                                     RouteMetrics[] theirs) {
        List<BucketComparison> result = new ArrayList<>();
        for (int b = 0; b < buckets.size(); b++) {
            List<Double> distance = new ArrayList<>();
            List<Double> time = new ArrayList<>();
            int count = 0;
            int notFound = 0;
            for (int i = 0; i < pairs.size(); i++) {
                if (pairs.get(i).bucket() != b) continue;
                if (!ours[i].found()) throw new IllegalArgumentException("Our route is missing for pair " + pairs.get(i));
                count++;
                if (!theirs[i].found()) {
                    notFound++;
                    continue;
                }
                distance.add(theirs[i].distanceM() / ours[i].distanceM());
                time.add(theirs[i].timeS() / ours[i].timeS());
            }
            if (distance.isEmpty()) {
                result.add(new BucketComparison(buckets.get(b).name(), count, notFound, Double.NaN, Double.NaN, Double.NaN, Double.NaN));
                continue;
            }
            double[] d = distance.stream().mapToDouble(Double::doubleValue).toArray();
            double[] t = time.stream().mapToDouble(Double::doubleValue).toArray();
            result.add(new BucketComparison(buckets.get(b).name(), count, notFound, Statistics.median(d), Statistics.percentile(d, 5),
                    Statistics.percentile(d, 95), Statistics.median(t)));
        }
        return new Comparison(profile, engine, result);
    }
}
