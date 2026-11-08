import { HttpClient, HttpErrorResponse, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable, catchError, throwError } from 'rxjs';

export type Profile = 'foot' | 'bike';
export type Algorithm = 'dijkstra' | 'astar' | 'bidirectional-astar';

export const PROFILES: readonly Profile[] = ['foot', 'bike'];
export const ALGORITHMS: readonly Algorithm[] = ['dijkstra', 'astar', 'bidirectional-astar'];

export interface LatLon {
  lat: number;
  lon: number;
}

export interface SnappedPoint extends LatLon {
  snapDistanceM: number;
}

/** Mirrors the backend's RouteFeature (ADR-0004). Coordinates are [lon, lat]. */
export interface RouteFeature {
  type: 'Feature';
  geometry: { type: 'LineString'; coordinates: number[][] };
  properties: {
    profile: Profile;
    algorithm: Algorithm;
    distanceM: number;
    durationS: number;
    settledNodes: number;
    computeMs: number;
    start: SnappedPoint;
    end: SnappedPoint;
  };
}

export interface Bounds {
  minLat: number;
  minLon: number;
  maxLat: number;
  maxLon: number;
}

export interface Meta {
  bounds: Bounds;
}

/** What a failed call looks like to the rest of the app: a stable code, never a message. */
export interface ApiFailure {
  code: string;
}

/** Codes the backend can send (ADR-0004). */
export const API_ERROR_CODES = [
  'MISSING_PARAMETER',
  'INVALID_COORDINATES',
  'INVALID_PROFILE',
  'INVALID_ALGORITHM',
  'START_OUT_OF_COVERAGE',
  'END_OUT_OF_COVERAGE',
  'NO_ROUTE',
  'GRAPH_NOT_READY',
  'INTERNAL_ERROR',
] as const;

/** Dictionary key for an error code; codes this frontend does not know fall back to error.UNKNOWN. */
export function errorKey(code: string): string {
  const known = (API_ERROR_CODES as readonly string[]).includes(code) || code === 'NETWORK';
  return known ? `error.${code}` : 'error.UNKNOWN';
}

export function formatDistance(meters: number): string {
  return meters < 1000 ? `${Math.round(meters)} m` : `${(meters / 1000).toFixed(2)} km`;
}

/** Whole minutes (rounded up below ten minutes, so a short walk never shows 0 min), then hours and minutes. */
export function formatDuration(seconds: number): string {
  const minutes = seconds / 60;
  const whole = minutes < 10 ? Math.ceil(minutes) : Math.round(minutes);
  if (whole < 60) return `${whole} min`;
  return `${Math.floor(whole / 60)} h ${whole % 60} min`;
}

function toFailure(e: unknown): ApiFailure {
  if (e instanceof HttpErrorResponse) {
    if (e.status === 0) return { code: 'NETWORK' };
    const code = (e.error as { code?: unknown } | null)?.code;
    if (typeof code === 'string') return { code };
  }
  return { code: 'UNKNOWN' };
}

@Injectable({ providedIn: 'root' })
export class RoutingApi {
  private readonly http = inject(HttpClient);

  route(from: LatLon, to: LatLon, profile: Profile, algo: Algorithm): Observable<RouteFeature> {
    const params = new HttpParams()
      .set('from', `${from.lat},${from.lon}`)
      .set('to', `${to.lat},${to.lon}`)
      .set('profile', profile)
      .set('algo', algo);
    return this.http.get<RouteFeature>('/api/route', { params }).pipe(catchError((e) => throwError(() => toFailure(e))));
  }

  meta(): Observable<Meta> {
    return this.http.get<Meta>('/api/meta').pipe(catchError((e) => throwError(() => toFailure(e))));
  }
}
