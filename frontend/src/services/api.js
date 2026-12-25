import axios from 'axios';

const api = axios.create({ baseURL: '/api' });

/** Haal alle live posities op */
export const getLiveKaart = () => api.get('/kaart/live').then(r => r.data);

/** Live posities per type */
export const getLivePerType = (type) =>
  api.get(`/kaart/live/${type}`).then(r => r.data);

/**
 * Een route is openbaar tot 7 dagen terug; ouder geeft de server alleen met de eigen sleutel
 * van die tracker of met de beheersleutel. Stuur mee wat in deze browser staat.
 */
const routeHeaders = (trackerId) => {
  const headers = {};
  try {
    const eigen = JSON.parse(localStorage.getItem('alltrexx-sleutel'));
    if (eigen?.token && String(eigen.id) === String(trackerId)) headers['X-Tracker-Token'] = eigen.token;
    const beheer = localStorage.getItem('alltrexx-admin-key');
    if (beheer) headers['X-Admin-Key'] = beheer;
  } catch { /* geen of onleesbare opslag: alleen het openbare deel */ }
  return headers;
};

/** Route van een tracker (laatste X uur) */
export const getRoute = (trackerId, uur = 24) =>
  api.get(`/kaart/route/${trackerId}`, { params: { uur }, headers: routeHeaders(trackerId) }).then(r => r.data);

/** Langste periode die getRoutesPerType aankan (zelfde grens als de server) */
export const MAX_UUR_PER_TYPE = 168;

/** Routes van alle trackers van een type in één verzoek: { trackerId: [[lat, lon], ...] } */
export const getRoutesPerType = (type, uur = 24) =>
  api.get(`/kaart/routes/${type}`, { params: { uur } }).then(r => r.data);

/** Route van een tracker binnen een tijdvenster (ISO-datetimes 'van' en 'tot') */
export const getRouteTussen = (trackerId, van, tot) =>
  api.get(`/kaart/route/${trackerId}`, { params: { van, tot }, headers: routeHeaders(trackerId) }).then(r => r.data);

/** Laatste update per databron (AISHUB, KPLER, ...) */
export const getBronnen = () => api.get('/kaart/bronnen').then(r => r.data);

/** Maak een gratis inlogsleutel (token) aan voor de mobiele app */
export const maakGratisSleutel = (naam, type = 'PERSON') =>
  api.post('/sleutel/gratis', { naam, type }).then(r => r.data);

/** Meld een aanstootgevende tracker-naam (user-generated content) — publiek, rate-limited */
export const meldTracker = (trackerId, reden) =>
  api.post('/meld', { trackerId, reden }).then(r => r.data);

/** Meld de ingelogde gebruiker aan bij de backend (upsert) → geeft abonnement terug */
export const aanmeldenGebruiker = (externeId, naam) =>
  api.post('/gebruikers/aanmelden', { externeId, naam }).then(r => r.data);

// ── Beheer (admin-key in header X-Admin-Key) ────────────────────────────────
const adminHeaders = (key) => ({ headers: { 'X-Admin-Key': key } });

/** Alle trackers ophalen (beheer) */
export const adminGetTrackers = (key) =>
  api.get('/admin/trackers', adminHeaders(key)).then(r => r.data);

/** Boot toevoegen/bijwerken (upsert op AIS-nummer) */
export const adminSaveTracker = (key, tracker) =>
  api.post('/admin/trackers', tracker, adminHeaders(key)).then(r => r.data);

/** Tracker verwijderen */
export const adminDeleteTracker = (key, id) =>
  api.delete(`/admin/trackers/${id}`, adminHeaders(key));

/** Alle posities (track-historie) van een tracker wissen; de boot blijft bestaan */
export const adminWisPosities = (key, id) =>
  api.delete(`/admin/trackers/${id}/posities`, adminHeaders(key));

/** Zoek ICAO 24-bit hex bij een vliegtuigregistratie (bv. PH-USN) */
export const adminZoekIcao = (key, reg) =>
  api.get('/admin/vliegtuig/icao', { params: { reg }, headers: { 'X-Admin-Key': key } }).then(r => r.data);

// ── Gebruikersbeheer (admin-key) ────────────────────────────────────────────
/** Alle gebruikers ophalen (beheer) */
export const adminGetGebruikers = (key) =>
  api.get('/gebruikers', adminHeaders(key)).then(r => r.data);

/** Abonnement (Pro-vlag) van een gebruiker zetten: 'PRO' of 'FREE' */
export const adminZetAbonnement = (key, id, abonnement) =>
  api.put(`/gebruikers/${id}/abonnement`, { abonnement }, adminHeaders(key)).then(r => r.data);

/** Gebruiker verwijderen */
export const adminVerwijderGebruiker = (key, id) =>
  api.delete(`/gebruikers/${id}`, adminHeaders(key));
