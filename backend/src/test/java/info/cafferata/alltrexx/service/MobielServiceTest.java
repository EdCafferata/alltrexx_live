package info.cafferata.alltrexx.service;

import info.cafferata.alltrexx.model.Positie;
import info.cafferata.alltrexx.model.Tracker;
import info.cafferata.alltrexx.model.TrackerType;
import info.cafferata.alltrexx.repository.PositieRepository;
import info.cafferata.alltrexx.repository.TrackerRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;

@DataJpaTest
@Import(MobielService.class)
class MobielServiceTest {

    @Autowired MobielService service;
    @Autowired TrackerRepository trackerRepo;
    @Autowired PositieRepository positieRepo;

    Tracker tracker;

    @BeforeEach
    void maakTracker() {
        tracker = trackerRepo.save(Tracker.builder().naam("t").type(TrackerType.BIKE)
            .token("tok").actief(true).aangemaakt(LocalDateTime.now()).build());
    }

    Positie stuur(double lat, Long tijdstip) {
        return service.slaPositieOpViaToken("tok", lat, 4, 18, 0, 0, tijdstip);
    }

    static long geleden(Duration d) {
        return Instant.now().minus(d).toEpochMilli();
    }

    @Test
    void nagestuurdePositieHoudtMeettijdEnWordtNietDeLivePositie() {
        Positie live = stuur(52, null);
        long uurGeleden = geleden(Duration.ofHours(1));
        Positie oud = stuur(51, uurGeleden);

        assertThat(oud.getTijdstip()).isEqualTo(
            LocalDateTime.ofInstant(Instant.ofEpochMilli(uurGeleden), ZoneId.systemDefault()));
        assertThat(positieRepo.findLaatstePositiesActieveTrackers())
            .extracting(Positie::getId).containsExactly(live.getId());
    }

    @Test
    void zonderTijdstipOfInDeToekomstGeldtNu() {
        assertThat(stuur(52, null).getTijdstip())
            .isCloseTo(LocalDateTime.now(), within(10, ChronoUnit.SECONDS));
        assertThat(stuur(52, geleden(Duration.ofHours(-2))).getTijdstip())
            .isCloseTo(LocalDateTime.now(), within(10, ChronoUnit.SECONDS));
    }

    @Test
    void ouderDanZevenDagenWordtGeweigerd() {
        assertThat(stuur(52, geleden(Duration.ofDays(6)))).isNotNull();
        assertThatThrownBy(() -> stuur(52, geleden(Duration.ofDays(8))))
            .isInstanceOf(MobielService.PositieTeOudException.class);
        assertThat(positieRepo.count()).isEqualTo(1);
    }

    @Test
    void gelijkTijdstipGeeftEenMarkerMetHoogsteId() {
        long t = geleden(Duration.ofMinutes(5));
        stuur(51, t);
        Positie tweede = stuur(52, t);

        assertThat(positieRepo.findLaatstePositiesActieveTrackers())
            .extracting(Positie::getId).containsExactly(tweede.getId());
        assertThat(positieRepo.findLaatstePositiesPerType("BIKE"))
            .extracting(Positie::getId).containsExactly(tweede.getId());
    }
}
