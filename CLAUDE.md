# Alltrexx Live — Claude instructies

## Projectoverzicht
Realtime tracking-platform voor boten ⛵, fietsen 🚴, auto's 🚗, vliegtuigen ✈️,
personen 🚶 en treinen 🚆. Live kaart op **https://alltrexx.live**. Data komt uit
meerdere bronnen per type (AIS, ADS-B, mobiele app).

## Eigenaar
- **Ed Cafferata** (edcafferata@icloud.com)
- **Team ID:** `9J2S23WJH3` · Ondersteund door The IT Crowd

## Locatie & deploy
- **Project (Mac):** `/Volumes/Backup-Ed/AI/alltrexx_live/`
- **GitHub:** https://github.com/EdCafferata/alltrexx_live — branch `main`
- **NAS-projectmap (gemount):** `/Volumes/Backup-Ed/alltrexx-nas/` (= `/volume1/Backup-Ed/alltrexx-nas/`)
  — bevat `.env` met echte keys, de bind-mounts en `docker-compose.yml`.

## Stack
- Spring Boot 3.2 · Java 21 · Spring Data JPA · WebClient (reactor)
- MySQL 8 (prod, named volume) / H2 (dev)
- React 18 · Leaflet 1.9 · OpenStreetMap/OpenSeaMap/CyclOSM/OpenTopoMap/OpenRailwayMap
- Docker Compose op Synology Container Manager: **één app-container** (serveert site+API
  op 8080) + `database` + `backup`. Reverse proxy alltrexx.live:443 → localhost:8080.
- CloudKit (Apple Sign In, alleen login — geen trackdata op de server)

## Databronnen (elk een eigen scheduler, elke 15 min)
| Type | Bron | Sleutel = externeId | bron-tag |
|---|---|---|---|
| ⛵ Boot | AISHub (gratis, `AISHUB_USERNAME`=`AH_2596_23A5E304`) | MMSI | AISHUB |
| ✈️ Vliegtuig | airplanes.live (gratis, geen key) | ICAO 24-bit hex (lowercase) | ADSB |
| 🚶🚴🚗 | mobiele app (toestel-token) | telefoonnummer | MOBIEL |
| ⛵ (2e) | Kpler/MarineTraffic (wacht op grant) | MMSI | KPLER |
- Registratie→ICAO-hex: hexdb.io via `GET /api/admin/vliegtuig/icao?reg=PH-USN`.
- AISHub: max 1 request/min; respons ~2,6 MB → `SPRING_CODEC_MAX_IN_MEMORY_SIZE=16MB`.

## Structuur (modulair — kleine losse bestanden)
```
backend/  Spring Boot
  controller/  KaartController, AdminController, VliegtuigController,
               MobielController, SleutelController, GebruikerController
  scheduler/   AisHubScheduler, VliegtuigScheduler, KplerScheduler
  service/     TrackerService, VliegtuigService, MobielService, SleutelService, GebruikerService
  security/    AdminKey (herbruikbare X-Admin-Key-check)
  model/       Tracker (+ telefoon, token, abonnement), Positie, TrackerType, Gebruiker
  repository/  TrackerRepository, PositieRepository, GebruikerRepository
frontend/ React
  components/  TrackerKaart(.js/.css), BeheerBoten, BeheerGebruikers, VliegtuigZoek,
               BronnenTicker, Logboek, AccountMenu
  services/    api.js, cloudkit.js
  public/      index.html, logo-alltrexx.png, favicon.png, apple-touch-icon.png
data/     boten-backup.json, restore-boten.sh, BACKUP.md
docker-compose.yml · database/init.sql
```
`AlltrexxApplication.main` zet `TimeZone.setDefault("Europe/Amsterdam")` (NL-tijd in posities).

## API endpoints
| Method | URL | Auth |
|--------|-----|------|
| GET | `/api/kaart/live` · `/live/{type}` · `/route/{id}?uur=` · `/routes/{type}?uur=` (max 168; `/route` ouder dan 7 dagen alleen met `X-Tracker-Token` of `X-Admin-Key`, #49) · `/bronnen` | nee |
| GET/POST | `/api/admin/trackers` · DELETE `/{id}` · DELETE `/{id}/posities` | X-Admin-Key |
| GET | `/api/admin/vliegtuig/icao?reg=` | X-Admin-Key |
| POST | `/api/mobiel/positie` `{token,lat,lon,snelheid?,koers?,hoogte?}` | toestel-token |
| POST | `/api/mobiel/naam` `{token,naam}` → naam van eigen tracker wijzigen; 20/IP/uur | toestel-token |
| POST/DELETE | `/api/mobiel/verwijder` · `/api/mobiel/tracker` `{token}` → wist eigen tracker + posities (5.1.1(v)) | toestel-token |
| POST | `/api/sleutel/gratis` `{naam?,type?,bron?}` → tracker met UUID-token (FREE; `bron` bv. `rnh`, `[a-z0-9-]{1,20}`); rate-limit 5/IP/uur + 200/uur totaal → 429 | nee |
| POST | `/api/gebruikers/aanmelden` `{externeId,naam?}` (upsert; beheerder alleen via `PRO_ACCOUNT_IDS`) | nee |
| GET | `/api/gebruikers` · PUT `/{id}/abonnement` `{abonnement}` · DELETE `/{id}` | X-Admin-Key |

TrackerType: `BOAT` · `BIKE` · `CAR` · `PLANE` · `PERSON` · `TRAIN`

## Accounts, sleutel & abonnement (Free/Pro) — 29 juni 2026
- **Login** = CloudKit (Apple). Bij login meldt de frontend de gebruiker aan
  (`POST /api/gebruikers/aanmelden`) → minimaal serverrecord: opaak CloudKit-`externeId`
  + optioneel naam-label + `abonnement` (FREE/PRO) + `beheerder` + tijdstippen. Géén e-mail
  of trackdata op de server (trackdata blijft in CloudKit).
- **Free**: eigen voertuig & data + 📖 Logboek (type-keuze + periode dag/week/maand/alles;
  vliegtuig toont hoogte/koers). **Pro**: alle beheer-/kijk-opties (BeheerBoten, Gebruikers, …).
  Frontend gate: `isPro = abonnement==='PRO' || isBeheerder`. Echte beheer-API blijft
  X-Admin-Key-beveiligd.
- **CloudKit deelt het e-mailadres meestal NIET** → automatische beheerder→PRO-herkenning
  (`BEHEERDER_EMAIL` in cloudkit.js) vuurt vaak niet. Daarom: **`PRO_ACCOUNT_IDS`** (env,
  komma-gescheiden opake CloudKit-ID's) → die accounts krijgen bij aanmelden altijd
  PRO + beheerder. Staat in de NAS `.env` (niet in de repo), overleeft een verse DB.
  Pro ook handmatig te (de)activeren via het 👥 Gebruikers-scherm.
- 🔑 **Gratis sleutel** = `POST /api/sleutel/gratis` maakt een tracker met UUID-token; de
  mobiele app stuurt posities met die token (`/api/mobiel/positie`). Pro-sleutel = binnenkort.

## Bouwen & deployen (zie ook DEPLOY_NAS.md, BOUW_HANDLEIDING.md)
```bash
# Backend jar
cd backend && JAVA_HOME=/opt/homebrew/opt/openjdk@21/libexec/openjdk.jdk/Contents/Home \
  mvn clean package -DskipTests        # -> target/alltrexx-live-1.0.0.jar
# Frontend
cd ../frontend && CI=false npm run build   # -> build/
# Naar de NAS (bind-mounts):
rsync -a backend/target/alltrexx-live-1.0.0.jar /Volumes/Backup-Ed/alltrexx-nas/backend/target/
rsync -a --delete frontend/build/ /Volumes/Backup-Ed/alltrexx-nas/frontend/build/
```
- **Jar/frontend = bind-mounts** → een **restart** pakt ze. **Compose-wijzigingen
  (env/volumes/extra_hosts) vereisen Build/recreate.** **Build, géén project-delete**
  (delete = named volume `alltrexx-db-fresh` weg = data weg).
- **Container-DNS werkt niet** → externe hosts staan in `extra_hosts` (data.aishub.net,
  hexdb.io, api.airplanes.live).

## NAS-toegang (29 juni 2026)
- **NAS:** `192.168.1.179` (KROON-9-NAS, LAN). SSH-user **`Ed`** (administrators).
  Passwordless SSH-sleutel staat geïnstalleerd: `ssh -i ~/.ssh/id_ed25519 Ed@192.168.1.179`.
- **Docker** zit op `/usr/local/bin/docker` (niet in non-interactief PATH) en `docker.sock`
  is `root:root` → docker vereist `sudo`. **Passwordless docker-sudo werkt** (NOPASSWD), maar
  **alleen voor `sudo /usr/local/bin/docker …` zelf**, niet voor `sudo sh script`.
- **Container Manager-project heet `alltrexx`** (NIET `alltrexx-live` van de compose-`name:`;
  een kale `docker compose up` botst dus). Restart (jar/frontend bind-mount):
  `ssh -i ~/.ssh/id_ed25519 Ed@192.168.1.179 'sudo /usr/local/bin/docker restart alltrexx-app'`.
  **Recreate** (compose-/env-wijziging), DB blijft draaien:
  `ssh … 'cd /volume1/Backup-Ed/alltrexx-nas && sudo /usr/local/bin/docker compose -p alltrexx up -d --remove-orphans'`.

## Backup (issue #5) — ACTIEF sinds 29 juni 2026
- `backup`-container draait: elk uur `mysqldump` → `./db-backups` (laatste 168 = 7 dagen).
  Geverifieerd: dumps ~360 KB (77 trackers + ~18k posities). `TZ=Europe/Amsterdam` zodat
  de timestamp in de bestandsnaam de wandklok volgt.
- 24 dec 2026: `set -o pipefail` toegevoegd; daarvoor werd een mislukte `mysqldump` als "klaar" gelogd en bleef er
  een lege dump van 20 bytes staan (22 dec gebeurd). **Live op de NAS sinds 24 dec 13:20** (alleen `backup` opnieuw aangemaakt).
  Let op: de compose op de NAS heeft extra `APP_VLIEGTUIG_URL`-regels, dus voeg alleen de pipefail-regel toe.
- Handmatige dump: `ssh -t Ed@192.168.1.179 'sudo sh ~/alltrexx-backup.sh'` (script leest het
  root-wachtwoord uit de container, dumpt → `db-backups/alltrexx-handmatig-<ts>.sql.gz`).
- Restore: `gzip -dc <dump>.sql.gz | sudo /usr/local/bin/docker exec -i alltrexx-db mysql -uroot -p<pw> alltrexx`.
- Snelle trackers-restore: `cd data && ./restore-boten.sh` (leest `.env`, upsert op externeId).
- `data/boten-backup.json` bevat alle trackers (boten + vliegtuigen).

## Sessie start / einde
```bash
git -C /Volumes/Backup-Ed/AI/alltrexx_live pull origin main
# … einde: commit + push; werk CLAUDE.md / ONTWERP_KEUZES.md bij
```

## JWT-secret naar .env voor lokale dev (29 juli 2026)
- **Gevonden bij de dagelijkse security-check:** `backend/src/main/resources/application.properties`
  (dev-profiel, H2) had een hardcoded `app.jwt.secret`, terwijl `application-prod.properties`
  al netjes `${JWT_SECRET}` gebruikte. Statische secret in een publieke repo — laag risico
  (alleen lokale H2 in-memory demodata) maar niet consistent met de prod-aanpak.
- **Fix:** `me.paulschwarz:springboot3-dotenv:5.1.0` toegevoegd aan `backend/pom.xml` —
  leest de root-`.env` (via `springdotenv.directory=../`, want IntelliJ/`mvn spring-boot:run`
  draait met working dir = `backend/`) als extra PropertySource, zonder dat er iets in de
  prod-Docker-flow verandert (env-vars komen daar al via docker-compose binnen; ontbreekt
  `.env`, dan negeert de library dat gewoon — `springdotenv.ignoreIfMissing=true` is default).
  `app.jwt.secret` is nu `${JWT_SECRET:AllTrexxLiveSecretKey2024ChangeInProduction!}` — pakt
  de root-`.env`-waarde (dezelfde die docker-compose ook gebruikt), valt terug op de oude
  hardcoded waarde als er geen `.env` is (bv. verse checkout zonder `.env`).
  Geverifieerd met een tijdelijke debug-log + synthetische testwaarde in een losse temp-`.env`
  (nooit de echte secret gelogd) dat de directory-override en de root-`.env` allebei werken;
  debug-regel weer verwijderd na de test.
- **Bewust niet meegenomen:** de 7 dev-only Dependabot-alerts (webpack-dev-server/svgo,
  zie hieronder) — dat vereist een aparte afweging (craco-patch / CRA-eject / Vite), nog
  geen keuze gemaakt.

## Frontend Dependabot-alerts alsnog opgelost + nieuwe brace-expansion-CVE (29/30 juli 2026)
- **`brace-expansion` (alert #36, high, CVE-2026-14257, GHSA-mh99-v99m-4gvg):** nieuw
  ontdekt bij de dagelijkse check, ná de 21-juli-fixronde. Echte DoS (`expand()` bouwt
  onbegrensd lange resultaten op, OOM-crash met een ~7,5 KB input) in de legitieme
  `juliangruber/brace-expansion`-repo — geen supply-chain-hijack, geverifieerd via de
  GHSA/CVE/officiële-commit-links. Alleen build-tooling (via `minimatch`, nooit in de
  bundle). Override `^2.1.2` → `^5.0.8`. `npm run build` geverifieerd (zelfde bundle-
  grootte: 129,49 kB JS / 11,25 kB CSS).
- **De 7 al langer bekende dev-only alerts alsnog gefixed** (webpack-dev-server ×6,
  svgo ×1) — na expliciet verzoek om ook deze op te lossen i.p.v. te accepteren.
  **Aanpak: `@craco/craco@7.1.0`**, niet ejecten en niet naar Vite migreren.
  - `frontend/craco.config.js` herbouwt react-scripts' devServer-config voor
    webpack-dev-server v5 (react-scripts 5.0.1 zelf is nooit bijgewerkt):
    - `onBeforeSetupMiddleware`/`onAfterSetupMiddleware` (verwijderd in v5) →
      herbouwd met de vervangende `setupMiddlewares`-API.
    - losse `https`-optie (verwijderd in v5) → geconverteerd naar de nieuwe
      `server`-optie (`'https'` of `{type:'https',options:{cert,key}}`).
    - `react-dev-utils/evalSourceMapMiddleware` (het "view compiled source"-linkje
      in de foutoverlay) **bewust weggelaten**: leest `devServer._stats`, een veld
      dat in webpack-dev-server v5 nergens meer bestaat (geverifieerd: 0 matches in
      heel `lib/`) — was hoe dan ook allang een no-op/exception-op-elk-request
      geworden omdat react-dev-utils nooit is bijgewerkt voor v5. Enige echte
      impact: dat ene linkje in de dev-foutoverlay werkt niet meer; HMR, live
      reload, de proxy naar de backend en de rest van de dev-server werken
      gewoon door (getest: `npm start` boot, pagina laadt, bestand opslaan
      triggert een recompile — wel merkbaar trager dan verwacht, maar dat is de
      externe-schijf-locatie van dit project, geen gevolg van deze wijziging).
  - Scripts (`package.json`) aangepast: `start`/`build`/`test` draaien nu via
    `craco` i.p.v. rechtstreeks `react-scripts` (`eject` blijft `react-scripts
    eject`, craco heeft daar geen eigen variant voor).
  - Overrides toegevoegd: `webpack-dev-server: ^5.2.6`, `svgo: ^2.8.3`.
    svgo/@svgr/plugin-svgo wordt hier sowieso nooit uitgevoerd (geen enkel
    `.svg`-bestand wordt als React-component geïmporteerd in `src/`), dus de
    v1→v2-APIbreuk in die keten raakt deze app niet.
  - `npm run build` geverifieerd: exact dezelfde bundle-output als vóór de
    migratie. `npm start` geverifieerd: boot zonder fouten, serveert de site,
    proxy naar `localhost:8080` werkt, HMR-recompile bevestigd na file-edit.
  - **Resultaat: `npm audit` → 0 vulnerabilities**, alle Dependabot-alerts in
    `alltrexx_live` opgelost (GitHub-dashboard rescant na de push).

## Security & performance-fix (21 juli 2026)
- **Alle Dependabot-alerts opgelost** (32 → 7 open, alle 7 bewust geaccepteerd):
  spring-boot-starter-parent → 3.2.12, h2 → 2.3.232, mysql-connector-j → 8.4.0,
  axios → ^1.18.0, plus `overrides` in frontend/package.json voor 10 transitieve
  npm-kwetsbaarheden. De 6 pom.xml-alerts (postgresql/devtools/mysql-connector-
  **java**) bleken een **stale GitHub dependency-graph-snapshot** te zijn — die
  packages stonden al niet meer in pom.xml; een push forceert een verse scan.
  **Bewust NIET gefixed:** webpack-dev-server naar v5 (6 medium alerts) en de
  svgo/@svgr-keten (1 high) — beide alleen bereikbaar via react-scripts' interne
  build/dev-tooling (nooit in de productie-bundle), en een "fix" zou `npm start`
  breken (v5 laat `onAfterSetupMiddleware` vallen) resp. react-scripts@0.0.0
  vereisen. Alleen op te lossen door van CRA te ejecten — niet vanavond gedaan.
- **PRODUCTIE-INCIDENT gevonden en opgelost:** `/api/kaart/live` en `/live/{type}`
  gebruikten een gecorreleerde subquery (`WHERE tijdstip = (SELECT MAX(...) ...)`)
  om de laatste positie per tracker te vinden. Bij 96k+ posities / 212 actieve
  trackers liep dit query-patroon vast (zelfs een kale `COUNT(*)` haalde de 20s-
  timeout niet — bevestigd via `EXPLAIN` op de live DB). Herschreven naar een
  niet-gecorreleerde JOIN met een `MAX(tijdstip)`-per-tracker-subquery in de
  FROM-clause (`PositieRepository.findLaatstePositiesActieveTrackers/PerType`,
  nu `nativeQuery = true`). Resultaat: van hangend/timeout → 1,6s op productie.
  **Let op bij toekomstige `Positie`-queries:** vermijd het "gecorreleerde
  subquery per rij"-patroon zodra de tabel groot wordt — gebruik de JOIN-vorm.
- **Drie lege Pro-knoppen afgemaakt** (deden nog niks): 🔍 Data zoeken
  (`DataZoeken.js`, hergebruikt `/kaart/route/{id}`), 📊 Rapportages
  (`Rapportages.js`, hergebruikt `/admin/trackers` + `/kaart/bronnen`),
  ⚙️ Instellingen (`Instellingen.js`, puur lokaal — admin-key/app-sleutel/
  toestemming beheren+wissen). Geen backend-wijziging nodig, alle drie op
  bestaande endpoints.

## Rate-limiting + in-app verwijderen (7 nov 2026, issues #27/#25)
- `security/RateLimiter` = in-memory sliding window (geen dependency; één container).
  Client-IP via `X-Real-IP` — de Synology reverse proxy zet die op `$remote_addr`
  (geverifieerd in de nginx-config), dus niet door de client te vervalsen.
- `POST /api/sleutel/gratis`: 5/IP/uur + 200/uur globaal (`app.sleutel.max-per-ip-per-uur`,
  `app.sleutel.max-totaal-per-uur`); naam afgekapt op 100 tekens.
- `POST /api/mobiel/verwijder` (wat alltrexx_mobile aanroept) én `DELETE /api/mobiel/tracker`,
  body `{token}` of header `X-Tracker-Token` → wist tracker + alle posities; 20/IP/uur.
- Gedeployed + live geverifieerd; oude jar staat als `alltrexx-live-1.0.0.jar.bak-20261107`
  in de NAS-target-map. TEST-trackers 216/217 via admin-API verwijderd.

## RNH-knop + Tracker.bron (25 nov 2026, issue #37)
- `Tracker.bron` (kolom `bron`, nullable, via `ddl-auto=update`) = herkomst-app van een gratis
  sleutel (`rnh` = RNH Tracker). Staat los van `Positie.bron` (AISHUB/ADSB/MOBIEL per positie).
  Kaart-DTO geeft het mee als `trackerBron`.
- Frontend (bijgewerkt 25 nov 2026): knop **⛵ Zeilwedstrijden** (boven midden; mobiel onderin) opent
  een kiezer met illustratie + tekst + twee opties: **RNH** (Ronde om Noord-Holland, `trackerBron==='rnh'`)
  en **BVK** (Blocq van Kuffeler, Markermeer, `trackerBron==='bvk'`). Config in `WEDSTRIJDEN`
  (TrackerKaart.js) — nieuwe wedstrijd = één entry + `public/race-<bron>.png`. Deel-links:
  `https://alltrexx.live/?bron=rnh` / `?bron=bvk` (oud `?rnh=1` werkt nog).
- Parcourslijn (optioneel in #37) bewust niet getekend: geen betrouwbare route-data.
- Gedeployed + e2e geverifieerd (testtracker aangemaakt/gewist); backups
  `alltrexx-live-1.0.0.jar.bak-20261125` en `frontend/build.bak-20261125` op de NAS.

## Kaart-UI: logo, kaart-icoon, vinkjes per tracker (28 nov 2026, issues #38-#41)
- Logo/favicon/apple-touch-icon = `Icon.png` van alltrexx_mobile, verkleind met `sips` (#38).
- `.lagen-knop` toont een inline SVG in Apple-stijl i.p.v. de wereldkaart-emoji (#39, wacht op Eds oordeel).
- Klik op lege kaart sluit lagenpaneel, categoriemenu én afspeelpaneel (`ViewVolger.onKlik`) (#40).
- Vinkje per tracker + Alle/Wissen per categorie (`verborgen`-Set, localStorage `alltrexx-verborgen`) (#41).
- Alleen frontend; live zonder container-restart. Backup op de NAS: `frontend/build.bak-20261128`.

## Deep link naar één tracker (12 dec 2026, issue #26)
- `https://alltrexx.live/?tracker=<id>` (combineerbaar met `laag`/`types`): de kaart springt eenmalig naar die
  tracker (zoom 14), selecteert hem en zet zijn type/vinkje aan. Nog geen positie → opnieuw proberen bij elke verversing.
- Test: `TrackerKaart.test.js` (`CI=true npm test -- --watchAll=false`).
- Live sinds de frontend-deploy van 13 dec; op 23 dec in een echte browser bekeken (`?tracker=2` selecteert de tracker).

## Geen standaard Spring-user (13 dec 2026)
- `AlltrexxApplication` sluit `UserDetailsServiceAutoConfiguration` uit: anders maakt Spring een in-memory `user`
  aan en zet het gegenereerde wachtwoord in de log. De app gebruikt geen httpBasic/formLogin.
  Gedeployed 13 dec (backup `alltrexx-live-1.0.0.jar.bak-20261213` op de NAS).

## Frontend-kwetsbaarheden (23 dec 2026)
- domutils 2.8.0 → 4.1.2 (override; ESM-only, build vereist Node ≥ 20.19), postcss-selector-parser 7.2.1, axios 1.23.0.
  `npm audit` = 0, tests en productiebuild geslaagd. domutils/postcss-selector-parser zitten alleen in de buildtooling,
  axios zit in de bundel. Live sinds 23 dec 2026 18:49
  (`main.8421638a.js`), kaart en tracker-link in de browser bekeken; backup op de NAS: `frontend/build.bak-20261223`.
- **Bouwen buiten de werkmap?** Kopieer `frontend/.env` mee (staat niet in git). Zonder dat bestand bouwt alles foutloos,
  maar valt de CloudKit-login uit de bundel. Controle: `grep -c cdn.apple-cloudkit build/static/js/main.*.js` moet 1 geven.

## jjwt verwijderd (24 dec 2026)
- `io.jsonwebtoken:jjwt-*` stond in `backend/pom.xml` maar werd nergens in de code gebruikt. Verwijderd vanwege
  GHSA-j78m-9g88-c867 (high, geen gepatchte versie). Build, 3 tests en opstarten met H2 geslaagd.
- Sinds de deploy van 26 dec 2026 ook uit de live jar.

## Dode code weg (25 dec 2026, #55)
- `TrackerController` (`/api/trackers`), `MarineTrafficScheduler`, `/api/auth/**`, `bewaarTrack`/`zoekTracks`, `stuurPositie`
  en de properties `app.jwt.*`/`app.marinetraffic.*` zijn verwijderd. De backend start nu zonder `JWT_SECRET`.
- `JWT_SECRET` en `MARINETRAFFIC_API_KEY` staan bewust nog in `docker-compose.yml`: de vorige jar start niet zonder
  `JWT_SECRET`, dus dat is nodig om terug te kunnen. Weghalen nadat de nieuwe versie (#51) goed draait.

## Meettijd van app-posities (25 dec 2026)
- `POST /api/mobiel/positie` kent een optioneel veld `tijdstip` (epoch-ms). Ontbreekt het of ligt het in de toekomst: aankomsttijd.
  Ouder dan 7 dagen: 400, de apps beschouwen de positie dan als afgehandeld (#48). `snelheid` is km/u.
- Gelijk tijdstip: alleen het hoogste `id` telt als laatste positie (#56). Live sinds 26 dec 2026.

## Deploy 26 dec 2026 (#51)
- Jar + website (`main.e2b67f7e.js`) live sinds 17:44; back-ups op de NAS: `alltrexx-live-1.0.0.jar.bak-20261226` en `frontend/build.bak-20261226`.
- Openbare route = laatste 7 dagen (#49), op de live site gecontroleerd. De melding daarover staat alleen in het categoriemenu, niet in het afspeelpaneel.
- AISHub geeft sinds 26 dec 16:33 `Blocked account!` (al vóór de deploy); het log zegt dan alleen "onverwachte respons".
- Tweede deploy 19:11 (#57, ca3ff5c): jar + `main.22a79cfb.js`; het log toont nu de foutmelding van AISHub en 102,3 knopen heet "snelheid onbekend".
  Back-ups van de versie van 17:44: `alltrexx-live-1.0.0.jar.bak-20261226b` en `frontend/build.bak-20261226b`.
- **Bouwen vanaf een verse kloon:** eerst `frontend/.env` erin kopiëren (niet in git). Zonder dat bestand vallen Apple-login en de luchtvaartlaag stil weg, zonder bouwfout.

## Volgende stappen
- [ ] alltrexx_mobile koppelen via `/api/mobiel/positie` (toestel-token)
- [ ] Abonnement per toestel (gate op `actief`/token)
- [ ] Treinen/auto's databron onderzoeken (issue #9)
- [ ] Kpler-grant afwachten → KplerScheduler op OAuth ombouwen
- [ ] Off-site kopie van de db-backups (bv. naar een bucket)
- [x] ~~webpack-dev-server/svgo-alerts (dev-only)~~ — opgelost via craco, zie
      "Frontend Dependabot-alerts alsnog opgelost" (29/30 juli 2026)
