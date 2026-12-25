package info.cafferata.alltrexx.service;

import info.cafferata.alltrexx.model.Positie;
import info.cafferata.alltrexx.model.Tracker;
import info.cafferata.alltrexx.repository.PositieRepository;
import info.cafferata.alltrexx.repository.TrackerRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;

/**
 * Mobiele Alltrexx-app: posities binnenhalen op basis van de per-toestel token.
 * Los gehouden van TrackerService (die puur over trackers/posities-beheer gaat).
 */
@Service
@RequiredArgsConstructor
public class MobielService {

    private static final Duration MAX_OUDERDOM = Duration.ofDays(7);

    private final TrackerRepository trackerRepo;
    private final PositieRepository positieRepo;

    /**
     * Sla een positie op aan de hand van de toestel-token. Matcht de token op een
     * actieve tracker; gooit een fout als de token onbekend of inactief is.
     */
    @Transactional
    public Positie slaPositieOpViaToken(String token, double lat, double lon,
                                        double snelheid, double koers, double hoogte, Long tijdstipMs) {
        Tracker tracker = trackerRepo.findByToken(token)
            .filter(Tracker::isActief)
            .orElseThrow(() -> new IllegalArgumentException("Onbekende of inactieve token"));

        Positie positie = Positie.builder()
            .tracker(tracker)
            .lat(lat).lon(lon)
            .snelheid(snelheid).koers(koers).hoogte(hoogte)
            .tijdstip(bepaalTijdstip(tijdstipMs))
            .bron("MOBIEL")
            .build();
        return positieRepo.save(positie);
    }

    /**
     * Meettijd van de app (epoch-milliseconden), voor posities die na een periode zonder
     * verbinding worden nagestuurd. Ontbreekt hij (oude app-versies) of ligt hij in de
     * toekomst (klok loopt voor), dan geldt de tijd van aankomst.
     */
    private static LocalDateTime bepaalTijdstip(Long tijdstipMs) {
        Instant nu = Instant.now();
        if (tijdstipMs == null || tijdstipMs > nu.toEpochMilli()) {
            return LocalDateTime.ofInstant(nu, ZoneId.systemDefault());
        }
        if (tijdstipMs < nu.minus(MAX_OUDERDOM).toEpochMilli()) {
            throw new PositieTeOudException();
        }
        return LocalDateTime.ofInstant(Instant.ofEpochMilli(tijdstipMs), ZoneId.systemDefault());
    }

    /** De meting is ouder dan de server nog aanneemt; opnieuw sturen heeft geen zin. */
    public static class PositieTeOudException extends RuntimeException {
        PositieTeOudException() {
            super("Positie is ouder dan " + MAX_OUDERDOM.toDays() + " dagen");
        }
    }

    /** Wijzig de naam van de tracker die bij deze toestel-token hoort. */
    @Transactional
    public void wijzigNaamViaToken(String token, String naam) {
        trackerRepo.findByToken(token)
            .filter(Tracker::isActief)
            .orElseThrow(() -> new IllegalArgumentException("Onbekende of inactieve token"))
            .setNaam(naam);
    }

    /**
     * In-app dataverwijdering (App Store 5.1.1(v)): wis de tracker die bij deze
     * toestel-token hoort, inclusief al zijn posities. Alleen de houder van de token
     * kan dit; onbekende token → IllegalArgumentException.
     *
     * @return het aantal verwijderde posities
     */
    @Transactional
    public long verwijderViaToken(String token) {
        Tracker tracker = trackerRepo.findByToken(token)
            .orElseThrow(() -> new IllegalArgumentException("Onbekende token"));
        long posities = positieRepo.deleteByTracker(tracker);
        trackerRepo.delete(tracker);
        return posities;
    }
}
