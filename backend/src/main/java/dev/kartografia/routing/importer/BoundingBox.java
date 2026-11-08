package dev.kartografia.routing.importer;

/** Axis-aligned lat/lon box in degrees (borders inclusive). */
public record BoundingBox(double minLat, double minLon, double maxLat, double maxLon) {

    public BoundingBox {
        if (minLat > maxLat || minLon > maxLon) {
            throw new IllegalArgumentException("Invalid bounding box: min must not exceed max");
        }
    }

    public boolean contains(double lat, double lon) {
        return lat >= minLat && lat <= maxLat && lon >= minLon && lon <= maxLon;
    }

    /** Parses "minLat,minLon,maxLat,maxLon". */
    public static BoundingBox parse(String text) {
        String[] p = text.split(",");
        if (p.length != 4) {
            throw new IllegalArgumentException("Expected minLat,minLon,maxLat,maxLon but got: " + text);
        }
        return new BoundingBox(Double.parseDouble(p[0].trim()), Double.parseDouble(p[1].trim()),
                Double.parseDouble(p[2].trim()), Double.parseDouble(p[3].trim()));
    }
}
