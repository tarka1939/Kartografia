import { TestBed } from '@angular/core/testing';
import { of, throwError } from 'rxjs';
import { App } from './app';
import { RoutingApi } from './api/routing-api';
import { I18nService } from './i18n/i18n.service';
import { RouteSession } from './routing/route-session';

const FEATURE = {
  type: 'Feature' as const,
  geometry: { type: 'LineString' as const, coordinates: [[18.65, 54.35], [18.66, 54.36]] },
  properties: {
    profile: 'bike' as const, algorithm: 'astar' as const, distanceM: 9886.7, durationS: 2434.3, settledNodes: 28701,
    computeMs: 10, start: { lat: 54.35, lon: 18.65, snapDistanceM: 42.6 }, end: { lat: 54.36, lon: 18.66, snapDistanceM: 45.7 },
  },
};

describe('App', () => {
  let route: ReturnType<typeof vi.fn>;

  beforeEach(async () => {
    localStorage.clear();
    route = vi.fn(() => of(FEATURE));
    await TestBed.configureTestingModule({
      imports: [App],
      providers: [
        {
          provide: RoutingApi,
          useValue: {
            route,
            meta: () => of({ bounds: { minLat: 54.27, minLon: 18.4, maxLat: 54.45, maxLon: 18.95 } }),
          },
        },
      ],
    }).compileComponents();
  });

  async function render() {
    const fixture = TestBed.createComponent(App);
    TestBed.inject(I18nService).setLang('en');
    await fixture.whenStable();
    return { fixture, el: fixture.nativeElement as HTMLElement };
  }

  it('renders the title and re-renders after a language switch', async () => {
    const { fixture, el } = await render();
    expect(el.querySelector('h1')?.textContent).toContain('OSM Graph Routing');
    TestBed.inject(I18nService).setLang('pl');
    fixture.detectChanges();
    expect(el.querySelector('h1')?.textContent).toContain('Routing na grafie OSM');
  });

  it('shows the OSM attribution', async () => {
    const { el } = await render();
    expect(el.querySelector('footer')?.textContent).toContain('OpenStreetMap');
  });

  it('offers both profiles and all three algorithms', async () => {
    const { el } = await render();
    expect(el.querySelectorAll('select[name=profile] option')).toHaveLength(2);
    expect(el.querySelectorAll('select[name=algo] option')).toHaveLength(3);
  });

  it('shows the statistics of a route', async () => {
    const { fixture, el } = await render();
    const session = TestBed.inject(RouteSession);
    session.click({ lat: 54.35, lon: 18.65 });
    session.click({ lat: 54.36, lon: 18.66 });
    fixture.detectChanges();
    const stats = el.querySelector('.stats')?.textContent ?? '';
    expect(stats).toContain('9.89 km');
    expect(stats).toContain('41 min');
    expect(stats).toContain('28701');
  });

  it('shows an error in the active language and translates it when the language changes', async () => {
    route.mockReturnValue(throwError(() => ({ code: 'START_OUT_OF_COVERAGE' })));
    const { fixture, el } = await render();
    const session = TestBed.inject(RouteSession);
    session.click({ lat: 1, lon: 1 });
    session.click({ lat: 2, lon: 2 });
    fixture.detectChanges();
    const en = el.querySelector('[role=alert]')?.textContent ?? '';
    expect(en).toContain('start');

    TestBed.inject(I18nService).setLang('pl');
    fixture.detectChanges();
    const pl = el.querySelector('[role=alert]')?.textContent ?? '';
    expect(pl).not.toBe(en);
    expect(pl).toContain('start');
  });

  it('clear button removes the route', async () => {
    const { fixture, el } = await render();
    const session = TestBed.inject(RouteSession);
    session.click({ lat: 1, lon: 1 });
    session.click({ lat: 2, lon: 2 });
    fixture.detectChanges();
    (el.querySelector('button.clear') as HTMLButtonElement).click();
    fixture.detectChanges();
    expect(session.result()).toBeNull();
    expect(el.querySelector('.stats')).toBeNull();
  });
});
