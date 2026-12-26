// AIS stuurt 102,3 knopen als de snelheid niet beschikbaar is; de server bewaart dat als 189,5 km/u.
const AIS_ONBEKEND_KMU = 102.25 * 1.852;

/** Snelheid van een positie als tekst, in km/u. */
export function snelheidTekst(positie, decimalen = 1) {
  const kmu = positie?.snelheid ?? 0;
  if (positie?.type === 'BOAT' && kmu >= AIS_ONBEKEND_KMU) return 'snelheid onbekend';
  return `${kmu.toFixed(decimalen)} km/u`;
}
