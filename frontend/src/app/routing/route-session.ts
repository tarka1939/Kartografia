import { Injectable, inject, signal } from '@angular/core';
import { Subject, catchError, map, of, switchMap, tap } from 'rxjs';
import { Algorithm, ApiFailure, LatLon, Profile, RouteFeature, RoutingApi } from '../api/routing-api';

interface Request {
  from: LatLon;
  to: LatLon;
  profile: Profile;
  algo: Algorithm;
}

type Outcome = { route: RouteFeature } | { failure: ApiFailure };

/**
 * All state of the page (ADR-0005). Click sequence: start, then end (which requests the route), then a new start.
 * Requests go through switchMap, so only the latest one can set the result.
 */
@Injectable({ providedIn: 'root' })
export class RouteSession {
  private readonly api = inject(RoutingApi);

  readonly start = signal<LatLon | null>(null);
  readonly end = signal<LatLon | null>(null);
  readonly profile = signal<Profile>('bike');
  readonly algorithm = signal<Algorithm>('astar');
  readonly result = signal<RouteFeature | null>(null);
  readonly errorCode = signal<string | null>(null);
  readonly loading = signal(false);

  /** A request, or null to cancel whatever is in flight. */
  private readonly requests = new Subject<Request | null>();

  constructor() {
    this.requests
      .pipe(
        switchMap((req): import('rxjs').Observable<Outcome | null> => {
          if (!req) return of(null);
          return this.api.route(req.from, req.to, req.profile, req.algo).pipe(
            map((route): Outcome => ({ route })),
            catchError((failure: ApiFailure) => of<Outcome>({ failure })),
          );
        }),
        tap(() => this.loading.set(false)),
      )
      .subscribe((outcome) => {
        if (!outcome) return;
        if ('route' in outcome) {
          this.result.set(outcome.route);
          this.errorCode.set(null);
        } else {
          this.result.set(null);
          this.errorCode.set(outcome.failure.code);
        }
      });
  }

  click(point: LatLon): void {
    if (this.start() === null || this.end() !== null) {
      this.start.set(point);
      this.end.set(null);
      this.result.set(null);
      this.errorCode.set(null);
      this.loading.set(false);
      this.requests.next(null);
    } else {
      this.end.set(point);
      this.request();
    }
  }

  setProfile(profile: Profile): void {
    this.profile.set(profile);
    this.request();
  }

  setAlgorithm(algorithm: Algorithm): void {
    this.algorithm.set(algorithm);
    this.request();
  }

  clear(): void {
    this.start.set(null);
    this.end.set(null);
    this.result.set(null);
    this.errorCode.set(null);
    this.loading.set(false);
    this.requests.next(null);
  }

  private request(): void {
    const from = this.start();
    const to = this.end();
    if (!from || !to) return;
    this.errorCode.set(null);
    this.loading.set(true);
    this.requests.next({ from, to, profile: this.profile(), algo: this.algorithm() });
  }
}
