import { Component, computed, inject, signal } from '@angular/core';
import { ALGORITHMS, Algorithm, Bounds, PROFILES, Profile, RoutingApi, errorKey, formatDistance, formatDuration } from './api/routing-api';
import { I18nService } from './i18n/i18n.service';
import { Lang, SUPPORTED_LANGS } from './i18n/translations';
import { MapView } from './map/map-view';
import { RouteSession } from './routing/route-session';

@Component({
  selector: 'app-root',
  imports: [MapView],
  templateUrl: './app.html',
  styleUrl: './app.css',
})
export class App {
  protected readonly i18n = inject(I18nService);
  protected readonly session = inject(RouteSession);
  protected readonly langs = SUPPORTED_LANGS;
  protected readonly profiles = PROFILES;
  protected readonly algorithms = ALGORITHMS;
  protected readonly formatDistance = formatDistance;
  protected readonly formatDuration = formatDuration;

  protected readonly bounds = signal<Bounds | null>(null);
  private readonly metaError = signal<string | null>(null);

  /** The error to show: a route error, or failing that the error from loading /api/meta. */
  protected readonly errorMessageKey = computed(() => {
    const code = this.session.errorCode() ?? this.metaError();
    return code ? errorKey(code) : null;
  });

  protected readonly hintKey = computed(() => {
    if (!this.session.start()) return 'hint.start';
    return this.session.end() ? 'hint.restart' : 'hint.end';
  });

  /** Markers sit at the snapped junctions once a route exists, otherwise where the user clicked. */
  protected readonly startMarker = computed(() => this.session.result()?.properties.start ?? this.session.start());
  protected readonly endMarker = computed(() => this.session.result()?.properties.end ?? this.session.end());
  protected readonly line = computed(() => this.session.result()?.geometry.coordinates ?? null);

  constructor() {
    inject(RoutingApi)
      .meta()
      .subscribe({
        next: (m) => this.bounds.set(m.bounds),
        error: (e: { code: string }) => this.metaError.set(e.code),
      });
  }

  protected select(lang: Lang): void {
    this.i18n.setLang(lang);
  }

  protected onProfile(event: Event): void {
    this.session.setProfile((event.target as HTMLSelectElement).value as Profile);
  }

  protected onAlgorithm(event: Event): void {
    this.session.setAlgorithm((event.target as HTMLSelectElement).value as Algorithm);
  }
}
