package info.cafferata.alltrexx.service;

import info.cafferata.alltrexx.dto.PositieDto;
import info.cafferata.alltrexx.model.*;
import info.cafferata.alltrexx.repository.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class TrackerService {

    private final TrackerRepository trackerRepo;
    private final PositieRepository positieRepo;
    private final MeldingRepository meldingRepo;

    /** Aantal openstaande meldingen waarboven een tracker-naam op de kaart wordt gemaskeerd. */
    @Value("${app.meld.verberg-drempel:3}")
    private int verbergDrempel;

    // ── Trackers ──────────────────────────────────────────────────────────────

    public List<Tracker> alleActieveTrackers() {
        return trackerRepo.findByActief(true);
    }

    public List<Tracker> trackerPerType(TrackerType type) {
        return trackerRepo.findByTypeAndActief(type, true);
    }

    public Optional<Tracker> vindPerExterneId(String externeId) {
        return trackerRepo.findByExterneId(externeId);
    }

    /**
     * Voeg een tracker toe of werk hem bij op basis van externeId (AIS/MMSI).
     * Bestaat er al een tracker met dat externeId, dan worden de meegegeven velden
     * bijgewerkt; anders wordt een nieuwe aangemaakt.
     */
    @Transactional
    public Tracker opslaanOfBijwerken(Tracker invoer) {
        Tracker doel = (invoer.getExterneId() != null
                ? trackerRepo.findByExterneId(invoer.getExterneId()).orElse(null)
                : null);
        if (doel == null) doel = invoer.getId() != null
                ? trackerRepo.findById(invoer.getId()).orElse(new Tracker())
                : new Tracker();

        if (invoer.getNaam() != null)        doel.setNaam(invoer.getNaam());
        if (invoer.getType() != null)        doel.setType(invoer.getType());
        if (invoer.getExterneId() != null)   doel.setExterneId(invoer.getExterneId());
        if (invoer.getBootnaam() != null)    doel.setBootnaam(invoer.getBootnaam());
        if (invoer.getSchipper() != null)    doel.setSchipper(invoer.getSchipper());
        if (invoer.getTelefoon() != null)    doel.setTelefoon(invoer.getTelefoon());
        if (invoer.getOmschrijving() != null) doel.setOmschrijving(invoer.getOmschrijving());
        if (doel.getNaam() == null) doel.setNaam(invoer.getExterneId()); // fallback
        // Geef elk toestel een eigen token (sleutel voor de mobiele app / abonnement).
        if (doel.getToken() == null || doel.getToken().isBlank()) {
            doel.setToken(UUID.randomUUID().toString());
        }
        doel.setActief(true);
        return trackerRepo.save(doel);
    }

    @Transactional
    public void verwijderTracker(Long id) {
        // Eerst de posities: posities.tracker_id is een FK zonder cascade.
        trackerRepo.findById(id).ifPresent(t -> {
            positieRepo.deleteByTracker(t);
            trackerRepo.delete(t);
        });
    }

    /** Wis alle posities (track-historie) van een tracker; de tracker zelf blijft bestaan. */
    @Transactional
    public long verwijderPosities(Long trackerId) {
        return trackerRepo.findById(trackerId)
            .map(positieRepo::deleteByTracker)
            .orElse(0L);
    }

    /**
     * Werk de scheepsgegevens van een tracker bij (op externeId/MMSI).
     * Lege waarden worden genegeerd zodat bestaande gegevens niet worden gewist.
     * Bootnaam komt doorgaans uit de AIS-bron, schipper handmatig/via app.
     */
    @Transactional
    public void werkScheepsgegevensBij(String externeId, String bootnaam, String schipper) {
        trackerRepo.findByExterneId(externeId).ifPresent(t -> {
            boolean gewijzigd = false;
            if (bootnaam != null && !bootnaam.isBlank() && !bootnaam.equals(t.getBootnaam())) {
                t.setBootnaam(bootnaam);
                gewijzigd = true;
            }
            if (schipper != null && !schipper.isBlank() && !schipper.equals(t.getSchipper())) {
                t.setSchipper(schipper);
                gewijzigd = true;
            }
            if (gewijzigd) trackerRepo.save(t);
        });
    }

    // ── Posities ──────────────────────────────────────────────────────────────

    /**
     * Sla een nieuwe positie op. Vindt de tracker op externeId.
     * Maakt de tracker automatisch aan als die nog niet bestaat.
     */
    @Transactional
    public Positie slaPositieOp(String externeId, TrackerType type, String naam,
                                 double lat, double lon, double snelheid,
                                 double koers, double hoogte, String bron) {
        Tracker tracker = trackerRepo.findByExterneId(externeId)
            .orElseGet(() -> {
                log.info("Nieuwe tracker aangemaakt: {} ({})", naam, type);
                return trackerRepo.save(Tracker.builder()
                    .naam(naam)
                    .type(type)
                    .externeId(externeId)
                    .actief(true)
                    .build());
            });

        Positie positie = Positie.builder()
            .tracker(tracker)
            .lat(lat)
            .lon(lon)
            .snelheid(snelheid)
            .koers(koers)
            .hoogte(hoogte)
            .tijdstip(LocalDateTime.now())
            .bron(bron)
            .build();

        return positieRepo.save(positie);
    }

    /**
     * AIS-positie met de meettijd uit het bericht (#50). Twee bronnen vullen elkaar aan, dus een
     * bericht dat niet nieuwer is dan wat we al hebben slaan we over. Zonder leesbare meettijd,
     * of met een tijd in de toekomst, geldt het moment van ophalen.
     *
     * @return true als de positie is opgeslagen
     */
    @Transactional
    public boolean slaAisPositieOp(String mmsi, String naam, double lat, double lon,
                                   double snelheid, double koers, String bron, Instant gemeten) {
        Instant nu = Instant.now();
        if (gemeten == null) log.warn("{}: geen leesbare meettijd voor {}", bron, mmsi);
        LocalDateTime tijdstip = LocalDateTime.ofInstant(
            gemeten == null || gemeten.isAfter(nu) ? nu : gemeten, ZoneId.systemDefault());

        boolean alNieuwer = trackerRepo.findByExterneId(mmsi)
            .flatMap(positieRepo::findTopByTrackerOrderByTijdstipDesc)
            .filter(p -> !tijdstip.isAfter(p.getTijdstip()))
            .isPresent();
        if (alNieuwer) return false;

        slaPositieOp(mmsi, TrackerType.BOAT, naam, lat, lon, snelheid, koers, 0, bron)
            .setTijdstip(tijdstip);
        return true;
    }

    /** Alle laatste posities voor de live kaart */
    public List<PositieDto> liveKaart() {
        return maskeerGemeldeNamen(positieRepo.findLaatstePositiesActieveTrackers()
            .stream()
            .map(PositieDto::van)
            .toList());
    }

    /** Laatste posities gefilterd op type */
    public List<PositieDto> liveKaartPerType(TrackerType type) {
        return maskeerGemeldeNamen(positieRepo.findLaatstePositiesPerType(type.name())
            .stream()
            .map(PositieDto::van)
            .toList());
    }

    /**
     * Maskeer de zelfgekozen naam van trackers met ≥ {@code verbergDrempel} openstaande
     * meldingen (App Store Guideline 1.2). Eén goedkope aggregatie over de kleine
     * meldingen-tabel; de positie/route blijft zichtbaar, alleen de naam wordt vervangen.
     */
    private List<PositieDto> maskeerGemeldeNamen(List<PositieDto> posities) {
        if (posities.isEmpty()) return posities;
        Set<Long> verborgen = new HashSet<>(meldingRepo.trackerIdsVanafDrempel(verbergDrempel));
        if (verborgen.isEmpty()) return posities;
        for (PositieDto dto : posities) {
            if (dto.getTrackerId() != null && verborgen.contains(dto.getTrackerId())) {
                dto.setTrackerNaam("⚠️ Gemelde naam");
            }
        }
        return posities;
    }

    private List<PositieRepository.BronStatus> bronnen;
    private Instant bronnenOpgehaald;

    /**
     * Laatste update + aantal per databron (voor de bron-ticker). De query telt alle posities en
     * elke open pagina vraagt dit elke minuut, dus het antwoord blijft een minuut staan (#52).
     */
    public synchronized List<PositieRepository.BronStatus> bronnenStatus() {
        Instant nu = Instant.now();
        if (bronnen == null || bronnenOpgehaald.plusSeconds(60).isBefore(nu)) {
            bronnen = positieRepo.findLaatsteUpdatePerBron();
            bronnenOpgehaald = nu;
        }
        return bronnen;
    }

    /** Route van een tracker over de afgelopen X uur */
    public List<PositieDto> route(Long trackerId, int uur) {
        return trackerRepo.findById(trackerId)
            .map(tracker -> positieRepo.findRoute(trackerId,
                    LocalDateTime.now().minusHours(uur))
                .stream()
                .map(PositieDto::van)
                .toList())
            .orElse(List.of());
    }

    /** Zo ver terug is een route openbaar (7 dagen); ouder alleen met een sleutel (#49). */
    public static final int MAX_UUR_OPENBAAR = 168;

    /** Hoort deze sleutel bij deze tracker? */
    public boolean isEigenSleutel(Long trackerId, String token) {
        if (token == null || token.isBlank()) return false;
        return trackerRepo.findByToken(token).filter(t -> t.getId().equals(trackerId)).isPresent();
    }

    private record RoutesSleutel(TrackerType type, int uur) {}
    private record RoutesAntwoord(Map<Long, List<double[]>> routes, Instant opgehaald) {}
    private final Map<RoutesSleutel, RoutesAntwoord> routesPerType = new HashMap<>();

    /**
     * Routes van alle actieve trackers van een type in een keer: trackerId -> [[lat, lon], ...] (#54).
     * Elke bezoeker vraagt dit bij het openen van de kaart, dus het antwoord blijft een minuut staan.
     */
    public synchronized Map<Long, List<double[]>> routesPerType(TrackerType type, int uur) {
        Instant nu = Instant.now();
        routesPerType.values().removeIf(a -> a.opgehaald().plusSeconds(60).isBefore(nu));
        RoutesSleutel sleutel = new RoutesSleutel(type, uur);
        RoutesAntwoord bewaard = routesPerType.get(sleutel);
        if (bewaard != null) return bewaard.routes();

        Map<Long, List<double[]>> routes = new LinkedHashMap<>();
        for (Object[] rij : positieRepo.findRoutesPerType(type, LocalDateTime.now().minusHours(uur))) {
            routes.computeIfAbsent((Long) rij[0], id -> new ArrayList<>())
                .add(new double[]{(double) rij[1], (double) rij[2]});
        }
        // Begrensd, zodat steeds een andere periode vragen het geheugen niet vult.
        if (routesPerType.size() >= 20) routesPerType.clear();
        routesPerType.put(sleutel, new RoutesAntwoord(routes, nu));
        return routes;
    }

    /** Route van een tracker binnen een expliciet tijdvenster (begin/eind). */
    public List<PositieDto> routeTussen(Long trackerId, LocalDateTime van, LocalDateTime tot) {
        return trackerRepo.findById(trackerId)
            .map(tracker -> positieRepo
                .findByTrackerAndTijdstipBetweenOrderByTijdstip(tracker, van, tot)
                .stream()
                .map(PositieDto::van)
                .toList())
            .orElse(List.of());
    }
}
