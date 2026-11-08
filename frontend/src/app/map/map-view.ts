import { Component, ElementRef, OnDestroy, effect, input, output, signal, viewChild, AfterViewInit } from '@angular/core';
import * as L from 'leaflet';
import { Bounds, LatLon } from '../api/routing-api';

const GDANSK: L.LatLngExpression = [54.372, 18.638];

function pin(kind: 'start' | 'end'): L.Marker['options']['icon'] {
  return L.divIcon({ className: `pin pin-${kind}`, iconSize: [18, 18], iconAnchor: [9, 9] });
}

/** Thin wrapper around a Leaflet map: draws what it is given and reports clicks. It holds no routing state. */
@Component({
  selector: 'app-map-view',
  template: '<div #host class="map"></div>',
  styles: ':host { display: block; height: 100%; } .map { height: 100%; width: 100%; }',
})
export class MapView implements AfterViewInit, OnDestroy {
  readonly start = input<LatLon | null>(null);
  readonly end = input<LatLon | null>(null);
  /** Route as GeoJSON positions, [lon, lat]. */
  readonly route = input<number[][] | null>(null);
  readonly bounds = input<Bounds | null>(null);
  readonly mapClick = output<LatLon>();

  readonly map = signal<L.Map | null>(null);
  private readonly host = viewChild.required<ElementRef<HTMLElement>>('host');
  private readonly overlay = L.layerGroup();

  constructor() {
    effect(() => {
      const map = this.map();
      if (!map) return;
      const start = this.start();
      const end = this.end();
      const route = this.route();
      this.overlay.clearLayers();
      if (start) this.overlay.addLayer(L.marker([start.lat, start.lon], { icon: pin('start'), interactive: false }));
      if (end) this.overlay.addLayer(L.marker([end.lat, end.lon], { icon: pin('end'), interactive: false }));
      if (route && route.length > 0) {
        // GeoJSON is [lon, lat]; Leaflet wants lat first.
        const line = L.polyline(route.map(([lon, lat]) => L.latLng(lat, lon)), { color: '#1565c0', weight: 5, opacity: 0.85 });
        this.overlay.addLayer(line);
        map.invalidateSize();
        map.fitBounds(line.getBounds(), { padding: [40, 40] });
      }
    });

    effect(() => {
      const map = this.map();
      const b = this.bounds();
      if (map && b) {
        map.invalidateSize(); // the container may have been laid out after the map was created
        map.fitBounds([[b.minLat, b.minLon], [b.maxLat, b.maxLon]]);
      }
    });
  }

  ngAfterViewInit(): void {
    const map = L.map(this.host().nativeElement, { center: GDANSK, zoom: 12 });
    L.tileLayer('https://tile.openstreetmap.org/{z}/{x}/{y}.png', {
      maxZoom: 19,
      attribution: '&copy; <a href="https://www.openstreetmap.org/copyright">OpenStreetMap</a> contributors',
    }).addTo(map);
    this.overlay.addTo(map);
    map.on('click', (e: L.LeafletMouseEvent) => this.mapClick.emit({ lat: e.latlng.lat, lon: e.latlng.lng }));
    this.map.set(map);
  }

  ngOnDestroy(): void {
    this.map()?.remove();
  }
}
