package dev.kartografia.routing.bench;

/** A straight-line distance range [minM, maxM) in metres into which sampled pairs are stratified. */
public record Bucket(String name, double minM, double maxM) {

    public boolean contains(double meters) {
        return meters >= minM && meters < maxM;
    }
}
