import { TestBed } from '@angular/core/testing';
import * as L from 'leaflet';
import { MapView } from './map-view';

describe('MapView', () => {
  function create() {
    const fixture = TestBed.createComponent(MapView);
    fixture.componentRef.setInput('start', null);
    fixture.componentRef.setInput('end', null);
    fixture.componentRef.setInput('route', null);
    fixture.componentRef.setInput('bounds', null);
    fixture.detectChanges();
    return fixture;
  }

  function layers(map: L.Map, type: new (...a: never[]) => L.Layer): L.Layer[] {
    const found: L.Layer[] = [];
    map.eachLayer((l) => {
      if (l instanceof type) found.push(l);
    });
    return found;
  }

  it('draws the route swapping GeoJSON [lon, lat] into Leaflet lat/lng', () => {
    const fixture = create();
    fixture.componentRef.setInput('route', [[18.65, 54.35], [18.66, 54.36]]);
    fixture.detectChanges();
    const line = layers(fixture.componentInstance.map()!, L.Polyline)[0] as L.Polyline;
    const pts = line.getLatLngs() as L.LatLng[];
    expect(pts[0].lat).toBe(54.35);
    expect(pts[0].lng).toBe(18.65);
  });

  it('shows a marker per point and removes them when cleared', () => {
    const fixture = create();
    const map = fixture.componentInstance.map()!;
    fixture.componentRef.setInput('start', { lat: 54.35, lon: 18.65 });
    fixture.componentRef.setInput('end', { lat: 54.36, lon: 18.66 });
    fixture.detectChanges();
    expect(layers(map, L.Marker)).toHaveLength(2);
    fixture.componentRef.setInput('start', null);
    fixture.componentRef.setInput('end', null);
    fixture.detectChanges();
    expect(layers(map, L.Marker)).toHaveLength(0);
  });

  it('emits the clicked position', () => {
    const fixture = create();
    const clicks: { lat: number; lon: number }[] = [];
    fixture.componentInstance.mapClick.subscribe((p) => clicks.push(p));
    fixture.componentInstance.map()!.fire('click', { latlng: L.latLng(54.4, 18.6) });
    expect(clicks).toEqual([{ lat: 54.4, lon: 18.6 }]);
  });

  it('removes the map when destroyed', () => {
    const fixture = create();
    const remove = vi.spyOn(fixture.componentInstance.map()!, 'remove');
    fixture.destroy();
    expect(remove).toHaveBeenCalledTimes(1);
  });
});
