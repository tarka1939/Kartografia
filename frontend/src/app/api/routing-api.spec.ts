import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TRANSLATIONS } from '../i18n/translations';
import { API_ERROR_CODES, errorKey, RoutingApi, formatDistance, formatDuration } from './routing-api';

describe('RoutingApi', () => {
  let api: RoutingApi;
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting()] });
    api = TestBed.inject(RoutingApi);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('requests the route with lat,lon pairs and the chosen profile and algorithm', () => {
    api.route({ lat: 54.35, lon: 18.65 }, { lat: 54.36, lon: 18.66 }, 'foot', 'dijkstra').subscribe();
    const req = http.expectOne((r) => r.url === '/api/route');
    expect(req.request.params.get('from')).toBe('54.35,18.65');
    expect(req.request.params.get('to')).toBe('54.36,18.66');
    expect(req.request.params.get('profile')).toBe('foot');
    expect(req.request.params.get('algo')).toBe('dijkstra');
    req.flush({});
  });

  it('turns an API error body into its code', () => {
    let code = '';
    api.route({ lat: 1, lon: 1 }, { lat: 2, lon: 2 }, 'bike', 'astar').subscribe({ error: (e) => (code = e.code) });
    http.expectOne((r) => r.url === '/api/route').flush(
      { status: 422, code: 'START_OUT_OF_COVERAGE', message: 'x' },
      { status: 422, statusText: 'Unprocessable' },
    );
    expect(code).toBe('START_OUT_OF_COVERAGE');
  });

  it('reports NETWORK when the server cannot be reached', () => {
    let code = '';
    api.meta().subscribe({ error: (e) => (code = e.code) });
    http.expectOne('/api/meta').error(new ProgressEvent('error'));
    expect(code).toBe('NETWORK');
  });

  it('reports UNKNOWN when the body has no usable code', () => {
    let code = '';
    api.meta().subscribe({ error: (e) => (code = e.code) });
    http.expectOne('/api/meta').flush('<html>oops</html>', { status: 502, statusText: 'Bad Gateway' });
    expect(code).toBe('UNKNOWN');
  });
});

describe('errorKey', () => {
  it('maps known codes to dictionary keys and everything else to error.UNKNOWN', () => {
    expect(errorKey('NO_ROUTE')).toBe('error.NO_ROUTE');
    expect(errorKey('NETWORK')).toBe('error.NETWORK');
    expect(errorKey('SOMETHING_NEW')).toBe('error.UNKNOWN');
  });
});

describe('error messages', () => {
  it('exist in both languages for every code the API and the client can produce', () => {
    for (const code of [...API_ERROR_CODES, 'NETWORK', 'UNKNOWN']) {
      expect(TRANSLATIONS.en[`error.${code}`], `en ${code}`).toBeTruthy();
      expect(TRANSLATIONS.pl[`error.${code}`], `pl ${code}`).toBeTruthy();
    }
  });
});

describe('formatting', () => {
  it('shows metres below one kilometre and kilometres above', () => {
    expect(formatDistance(842.4)).toBe('842 m');
    expect(formatDistance(9886.7)).toBe('9.89 km');
  });

  it('shows minutes, rounded up to a whole minute below ten and to the nearest above', () => {
    expect(formatDuration(30)).toBe('1 min');
    expect(formatDuration(2434.3)).toBe('41 min');
    expect(formatDuration(7260)).toBe('2 h 1 min');
  });
});
