# Alltrexx Live

🔒 Laatste security check: 2027-01-01 13:18 CET

Realtime tracking-platform — live kaart op **https://alltrexx.live** voor boten ⛵,
fietsen 🚴, auto's 🚗, vliegtuigen ✈️, personen 🚶 en treinen 🚆.

## Wat het doet
- **Live kaart** (Leaflet) met per-type knoppen, zoeken, routes met instelbare periode (openbaar: de laatste 7 dagen),
  en een deelbare/vast-te-houden weergave (`?lat&lon&z&laag&types`).
- **Databronnen per type** (elke 15 min): AIS via **AISHub** (boten, op MMSI), ADS-B via
  **adsb.lol** (vliegtuigen, op ICAO-hex). Een tweede AIS-bron (**Kpler**) is ingebouwd, maar levert nog geen data.
- **Live delen vanaf je telefoon** (op toestel-token): **Alltrexx Mobile**, **BVK Tracker** en **RNH Tracker**.
- **Accounts (Free/Pro)**: login via Apple/CloudKit. **Free** = eigen voertuig & data +
  📖 logboek (type + periode dag/week/maand/alles); **Pro** = alle beheer-/kijk-opties.
  Gratis inlogsleutel (token) aan te maken voor de mobiele app.
- **Beheer** (Pro): trackers van elk type toevoegen/bewerken/wissen, registratie→ICAO-hex
  opzoeken (hexdb.io), token per toestel, en 👥 gebruikers (Pro-vlag) beheren.
- **Privacy**: inloggen gaat via Apple/CloudKit; de server bewaart geen e-mailadres. Wel bewaard:
  - per gebruiker een anoniem account-ID, een naam-label en de abonnementsstatus (FREE/PRO);
  - per tracker de naam, het type, de posities (plaats, tijd, snelheid, koers, hoogte) en eventuele extra gegevens
    die een beheerder invult;
  - bij een melding over een tracker de reden en het IP-adres van de melder.

  Openbaar is alleen de route van de laatste 7 dagen. In de app kun je je tracker met alle posities wissen; gratis
  trackers van gebruikers blijven maximaal 7 jaar bewaard.

## Stack
Spring Boot 3.2 · Java 21 · MySQL 8 · React 18 · Leaflet · Docker (Synology Container Manager).

## Eigenaar
- **Ed Cafferata** (the-it-crowd@cafferata.info) · The IT Crowd

## Documentatie
- `CLAUDE.md` — projectcontext, structuur, endpoints, deploy-samenvatting
- `ONTWERP_KEUZES.md` — alle ontwerp- en techniekkeuzes (incl. sessie 15–17 juni 2026)
- `DEPLOY_NAS.md` — deploy op de Synology NAS
- `BOUW_HANDLEIDING.md` — bouwen & omgevingsvariabelen
- `data/BACKUP.md` — backup & herstel

## Sessie start / einde
1. `git pull origin main` · lees `CLAUDE.md`
2. einde: `git add -A && git commit && git push` · werk `CLAUDE.md` + `ONTWERP_KEUZES.md` bij

## GitHub
https://github.com/EdCafferata/alltrexx_live — branch `main`
