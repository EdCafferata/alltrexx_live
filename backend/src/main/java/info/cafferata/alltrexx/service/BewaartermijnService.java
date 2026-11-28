package info.cafferata.alltrexx.service;

import info.cafferata.alltrexx.model.Tracker;
import info.cafferata.alltrexx.repository.PositieRepository;
import info.cafferata.alltrexx.repository.TrackerRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Bewaartermijn van gebruikers-trackers (issue #42), zoals beloofd in de privacyverklaringen
 * van BVK/RNH Tracker en het Play Data safety-formulier:
 * <ul>
 *   <li>Gratis tracker ({@code abonnement = "FREE"}): maximaal 7 jaar na aanmaken.</li>
 *   <li>Betaald abonnement: tot 7 jaar na de laatste betaling.</li>
 * </ul>
 * Alleen gebruikers-trackers: een token (sleutel) en géén externeId. AIS/ADS-B/Kpler-trackers
 * hebben altijd een MMSI/ICAO-externeId en vallen hier dus nooit onder (ook al krijgen
 * admin-toegevoegde boten een token en standaard "FREE").
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class BewaartermijnService {

    static final int BEWAAR_JAREN = 7;

    private final TrackerRepository trackerRepo;
    private final PositieRepository positieRepo;

    public record Resultaat(int trackers, long posities) {}

    /** Dagelijks om 03:30 (NL-tijd, zie AlltrexxApplication). */
    @Scheduled(cron = "${app.bewaartermijn.cron:0 30 3 * * *}")
    public void dagelijks() {
        ruimOp(LocalDateTime.now());
    }

    @Transactional
    public Resultaat ruimOp(LocalDateTime nu) {
        LocalDateTime grens = nu.minusYears(BEWAAR_JAREN);

        List<Tracker> teVerwijderen = new ArrayList<>(trackerRepo
            .findByAbonnementAndTokenIsNotNullAndExterneIdIsNullAndAangemaaktBefore("FREE", grens));

        // Betaald: 7 jaar na de laatste betaling.
        // TODO(Pro): laatsteBetaling wordt nog nergens gezet — tot Pro er is, is dit een no-op.
        //  Bij de Pro-betaalflow: laatsteBetaling bij elke betaling bijwerken. Een PRO-tracker
        //  zonder laatsteBetaling wordt bewust nooit automatisch verwijderd.
        teVerwijderen.addAll(trackerRepo
            .findByAbonnementNotAndTokenIsNotNullAndExterneIdIsNullAndLaatsteBetalingBefore("FREE", grens));

        long posities = 0;
        for (Tracker t : teVerwijderen) {
            posities += positieRepo.deleteByTracker(t);
            trackerRepo.delete(t);
        }
        log.info("Bewaartermijn: {} trackers en {} posities verwijderd (grens {})",
            teVerwijderen.size(), posities, grens.toLocalDate());
        return new Resultaat(teVerwijderen.size(), posities);
    }
}
