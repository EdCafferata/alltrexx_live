import React, { act } from 'react';
import { createRoot } from 'react-dom/client';
import { getLiveKaart, getRoute, getRouteTussen } from '../services/api';
import TrackerKaart from './TrackerKaart';

const mockSetView = jest.fn();
jest.mock('react-leaflet', () => {
  const Leeg = ({ children }) => <div>{children}</div>;
  const map = { setView: (...a) => mockSetView(...a), fitBounds: () => {} };
  return {
    MapContainer: Leeg, TileLayer: () => null, LayerGroup: Leeg, Popup: () => null, Polyline: () => null,
    Marker: () => <i className="marker" />, CircleMarker: () => null, Tooltip: () => null,
    useMap: () => map, useMapEvents: () => map,
  };
});
jest.mock('../services/api', () => ({
  getLiveKaart: jest.fn(), getRoute: jest.fn(), getRouteTussen: jest.fn(),
}));

const fiets = { trackerId: 196, trackerNaam: 'Testfiets', type: 'BIKE', lat: 51.9, lon: 5.4, snelheid: 0, koers: 0, hoogte: 0, tijdstip: '2026-12-12T12:00:00' };
const boot = { ...fiets, trackerId: 2, trackerNaam: 'Testboot', type: 'BOAT', lat: 52.8, lon: 5.6 };

let root;
async function open(query) {
  window.history.replaceState(null, '', `/${query}`);
  const el = document.createElement('div');
  root = createRoot(el);
  await act(async () => { root.render(<TrackerKaart />); });
  return el;
}

beforeEach(() => {
  global.IS_REACT_ACT_ENVIRONMENT = true;
  localStorage.clear();
  mockSetView.mockClear();
  getLiveKaart.mockReset().mockResolvedValue([boot, fiets]);
  getRoute.mockReset().mockResolvedValue([]);
  getRouteTussen.mockReset().mockResolvedValue([]);
});
afterEach(async () => { await act(async () => root.unmount()); jest.useRealTimers(); });

test('?tracker=<id> zoomt in op de tracker, selecteert hem en maakt hem zichtbaar', async () => {
  localStorage.setItem('alltrexx-verborgen', '[196]');
  const el = await open('?laag=boot&types=BOAT&tracker=196');
  expect(mockSetView).toHaveBeenCalledWith([51.9, 5.4], 14);
  expect(getRouteTussen.mock.calls[0][0]).toBe(196);
  expect(el.querySelectorAll('.marker')).toHaveLength(2);
});

test('tracker die later binnenkomt wordt één keer gefocust', async () => {
  jest.useFakeTimers();
  getLiveKaart.mockResolvedValueOnce([boot]);
  await open('?tracker=196');
  expect(mockSetView).not.toHaveBeenCalled();
  await act(async () => { jest.advanceTimersByTime(300000); });
  await act(async () => { jest.advanceTimersByTime(300000); });
  expect(mockSetView).toHaveBeenCalledTimes(1);
});

test('zonder of met ongeldige tracker verspringt de kaart niet', async () => {
  await open('?tracker=abc');
  expect(mockSetView).not.toHaveBeenCalled();
});
