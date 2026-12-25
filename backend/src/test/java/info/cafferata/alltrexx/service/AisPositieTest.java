package info.cafferata.alltrexx.service;

import info.cafferata.alltrexx.model.Positie;
import info.cafferata.alltrexx.repository.PositieRepository;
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
import static org.assertj.core.api.Assertions.within;

@DataJpaTest
@Import(TrackerService.class)
class AisPositieTest {

    @Autowired TrackerService service;
    @Autowired PositieRepository positieRepo;

    boolean stuur(String bron, double lat, Instant gemeten) {
        return service.slaAisPositieOp("244001", "boot", lat, 4, 10, 0, bron, gemeten);
    }

    Positie live() {
        positieRepo.flush();
        return positieRepo.findLaatstePositiesActieveTrackers().get(0);
    }

    @Test
    void oudePositieKomtNietBovenEenVerse() {
        Instant vers = Instant.now().minus(Duration.ofMinutes(5)).truncatedTo(ChronoUnit.SECONDS);
        assertThat(stuur("AISHUB", 52, vers)).isTrue();
        assertThat(stuur("KPLER", 51, vers.minus(Duration.ofHours(5)))).isFalse();
        assertThat(stuur("AISHUB", 52, vers)).isFalse();

        assertThat(positieRepo.count()).isEqualTo(1);
        assertThat(live().getLat()).isEqualTo(52);
        assertThat(live().getTijdstip()).isEqualTo(LocalDateTime.ofInstant(vers, ZoneId.systemDefault()));
    }

    @Test
    void nieuwerePositieVanAndereBronWint() {
        Instant uurGeleden = Instant.now().minus(Duration.ofHours(1));
        assertThat(stuur("AISHUB", 51, uurGeleden)).isTrue();
        assertThat(stuur("KPLER", 52, uurGeleden.plus(Duration.ofMinutes(30)))).isTrue();
        assertThat(live().getBron()).isEqualTo("KPLER");
    }

    @Test
    void bronnenStatusBlijftEenMinuutStaan() {
        TrackerService vers = new TrackerService(null, positieRepo, null);
        stuur("AISHUB", 52, Instant.now().minus(Duration.ofHours(1)));
        assertThat(vers.bronnenStatus()).hasSize(1);
        stuur("KPLER", 52, Instant.now());
        assertThat(vers.bronnenStatus()).hasSize(1);
        assertThat(new TrackerService(null, positieRepo, null).bronnenStatus()).hasSize(2);
    }

    @Test
    void zonderMeettijdOfInDeToekomstGeldtNu() {
        assertThat(stuur("KPLER", 52, null)).isTrue();
        assertThat(live().getTijdstip()).isCloseTo(LocalDateTime.now(), within(10, ChronoUnit.SECONDS));
        stuur("KPLER", 52, Instant.now().plus(Duration.ofHours(2)));
        assertThat(live().getTijdstip()).isCloseTo(LocalDateTime.now(), within(10, ChronoUnit.SECONDS));
    }
}
