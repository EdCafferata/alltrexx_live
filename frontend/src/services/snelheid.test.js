import { snelheidTekst } from './snelheid';

test('AIS-waarde 102,3 knopen is onbekend, alleen bij boten', () => {
  expect(snelheidTekst({ type: 'BOAT', snelheid: 102.3 * 1.852 })).toBe('snelheid onbekend');
  expect(snelheidTekst({ type: 'BOAT', snelheid: 102.2 * 1.852 })).toBe('189.3 km/u');
  expect(snelheidTekst({ type: 'PLANE', snelheid: 800 }, 0)).toBe('800 km/u');
  expect(snelheidTekst(undefined)).toBe('0.0 km/u');
});
