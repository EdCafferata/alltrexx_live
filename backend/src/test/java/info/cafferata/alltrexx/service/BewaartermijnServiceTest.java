package info.cafferata.alltrexx.service;

import info.cafferata.alltrexx.model.Positie;
import info.cafferata.alltrexx.model.Tracker;
import info.cafferata.alltrexx.model.TrackerType;
import info.cafferata.alltrexx.repository.PositieRepository;
import info.cafferata.alltrexx.repository.TrackerRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
@Import({BewaartermijnService.class, TrackerService.class})
class BewaartermijnServiceTest {

    @Autowired BewaartermijnService service;
    @Autowired TrackerService trackerService;
    @Autowired TrackerRepository trackerRepo;
    @Autowired PositieRepository positieRepo;

    static final LocalDateTime NU = LocalDateTime.of(2034, 1, 1, 12, 0);

    Tracker tracker(String abonnement, String token, String externeId,
                    LocalDateTime aangemaakt, LocalDateTime laatsteBetaling) {
        return trackerRepo.save(Tracker.builder()
            .naam("t").type(TrackerType.PERSON).abonnement(abonnement)
            .token(token).externeId(externeId).actief(true)
            .aangemaakt(aangemaakt).laatsteBetaling(laatsteBetaling).build());
    }

    void posities(Tracker t, int n) {
        for (int i = 0; i < n; i++) {
            positieRepo.save(Positie.builder().tracker(t).lat(52).lon(4)
                .tijdstip(NU.minusDays(i)).bron("MOBIEL").build());
        }
    }

    @Test
    void verwijdertAlleenVerlopenGebruikersTrackersMetPosities() {
        Tracker oudGratis = tracker("FREE", "tok-1", null, NU.minusYears(7).minusDays(1), null);
        posities(oudGratis, 3);
        Tracker jongGratis = tracker("FREE", "tok-2", null, NU.minusYears(7).plusDays(1), null);
        posities(jongGratis, 2);
        // AIS-boot (MMSI + token van admin-scherm, standaard FREE): nooit verwijderen
        Tracker aisBoot = tracker("FREE", "tok-3", "244123456", NU.minusYears(10), null);
        posities(aisBoot, 2);
        // Pro: laatste betaling > 7 jaar geleden → weg; recent of nooit betaald → blijft
        Tracker proVerlopen = tracker("PRO", "tok-4", null, NU.minusYears(12), NU.minusYears(8));
        posities(proVerlopen, 1);
        Tracker proRecent = tracker("PRO", "tok-5", null, NU.minusYears(12), NU.minusYears(1));
        Tracker proNooitBetaald = tracker("PRO", "tok-6", null, NU.minusYears(12), null);

        var r = service.ruimOp(NU);

        assertThat(r.trackers()).isEqualTo(2);
        assertThat(r.posities()).isEqualTo(4);
        assertThat(trackerRepo.findAll()).extracting(Tracker::getId)
            .containsExactlyInAnyOrder(jongGratis.getId(), aisBoot.getId(),
                proRecent.getId(), proNooitBetaald.getId());
        assertThat(positieRepo.count()).isEqualTo(4);
    }

    @Test
    void nietsTeDoen() {
        tracker("FREE", "tok-1", null, NU.minusYears(1), null);
        assertThat(service.ruimOp(NU)).isEqualTo(new BewaartermijnService.Resultaat(0, 0));
    }

    @Test
    void adminVerwijderenWistOokPosities() {
        Tracker t = tracker("FREE", "tok-1", null, NU, null);
        posities(t, 2);
        trackerService.verwijderTracker(t.getId());
        positieRepo.flush();
        assertThat(trackerRepo.count()).isZero();
        assertThat(positieRepo.count()).isZero();
    }
}
