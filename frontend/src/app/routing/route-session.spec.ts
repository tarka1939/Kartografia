import { TestBed } from '@angular/core/testing';
import { Subject, of, throwError } from 'rxjs';
import { RouteFeature, RoutingApi } from '../api/routing-api';
import { RouteSession } from './route-session';

function feature(distanceM: number): RouteFeature {
  return {
    type: 'Feature',
    geometry: { type: 'LineString', coordinates: [[18.65, 54.35], [18.66, 54.36]] },
    properties: {
      profile: 'bike', algorithm: 'astar', distanceM, durationS: 100, settledNodes: 5, computeMs: 1,
      start: { lat: 54.35, lon: 18.65, snapDistanceM: 3 }, end: { lat: 54.36, lon: 18.66, snapDistanceM: 4 },
    },
  };
}

describe('RouteSession', () => {
  let calls: { profile: string; algo: string }[];
  let answer: (from: unknown, to: unknown) => ReturnType<RoutingApi['route']>;
  let session: RouteSession;

  beforeEach(() => {
    calls = [];
    answer = () => of(feature(1000));
    TestBed.configureTestingModule({
      providers: [
        {
          provide: RoutingApi,
          useValue: {
            route: (from: unknown, to: unknown, profile: string, algo: string) => {
              calls.push({ profile, algo });
              return answer(from, to);
            },
          },
        },
      ],
    });
    session = TestBed.inject(RouteSession);
  });

  it('first click sets the start, second sets the end and requests a route', () => {
    session.click({ lat: 54.35, lon: 18.65 });
    expect(session.start()).toEqual({ lat: 54.35, lon: 18.65 });
    expect(session.end()).toBeNull();
    expect(calls).toHaveLength(0);

    session.click({ lat: 54.36, lon: 18.66 });
    expect(session.end()).toEqual({ lat: 54.36, lon: 18.66 });
    expect(calls).toHaveLength(1);
    expect(session.result()?.properties.distanceM).toBe(1000);
  });

  it('a third click starts over with a new start and drops the old route', () => {
    session.click({ lat: 1, lon: 1 });
    session.click({ lat: 2, lon: 2 });
    session.click({ lat: 3, lon: 3 });
    expect(session.start()).toEqual({ lat: 3, lon: 3 });
    expect(session.end()).toBeNull();
    expect(session.result()).toBeNull();
  });

  it('changing profile or algorithm re-requests only when both points are set', () => {
    session.setProfile('foot');
    expect(calls).toHaveLength(0);
    session.click({ lat: 1, lon: 1 });
    session.click({ lat: 2, lon: 2 });
    session.setProfile('bike');
    session.setAlgorithm('dijkstra');
    expect(calls.map((c) => `${c.profile}/${c.algo}`)).toEqual(['foot/astar', 'bike/astar', 'bike/dijkstra']);
  });

  it('keeps an error code and clears it on the next successful request', () => {
    answer = () => throwError(() => ({ code: 'NO_ROUTE' }));
    session.click({ lat: 1, lon: 1 });
    session.click({ lat: 2, lon: 2 });
    expect(session.errorCode()).toBe('NO_ROUTE');
    expect(session.result()).toBeNull();

    answer = () => of(feature(5));
    session.setProfile('foot');
    expect(session.errorCode()).toBeNull();
    expect(session.result()?.properties.distanceM).toBe(5);
  });

  it('ignores a slow answer to an older request', () => {
    const first = new Subject<RouteFeature>();
    answer = () => first;
    session.click({ lat: 1, lon: 1 });
    session.click({ lat: 2, lon: 2 }); // request 1, still pending

    answer = () => of(feature(222));
    session.setProfile('foot'); // request 2 answers at once
    first.next(feature(111)); // the old answer arrives late
    expect(session.result()?.properties.distanceM).toBe(222);
  });

  it('shows loading while a request is pending', () => {
    const pending = new Subject<RouteFeature>();
    answer = () => pending;
    session.click({ lat: 1, lon: 1 });
    session.click({ lat: 2, lon: 2 });
    expect(session.loading()).toBe(true);
    pending.next(feature(1));
    expect(session.loading()).toBe(false);
  });

  it('clear resets points, route and error', () => {
    session.click({ lat: 1, lon: 1 });
    session.click({ lat: 2, lon: 2 });
    session.clear();
    expect(session.start()).toBeNull();
    expect(session.end()).toBeNull();
    expect(session.result()).toBeNull();
    expect(session.errorCode()).toBeNull();
  });
});
