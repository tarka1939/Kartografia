package dev.kartografia.routing.importer;

/**
 * What a way allows.
 *
 * @param foot       pedestrians may use it (always in both directions)
 * @param bike       bicycles may use it
 * @param bikeOneWay bicycles may only ride in the (possibly reversed) way direction
 * @param reversed   the way is tagged against its drawing direction (oneway=-1), so the edge must be flipped
 */
public record WayAccess(boolean foot, boolean bike, boolean bikeOneWay, boolean reversed) {
}
