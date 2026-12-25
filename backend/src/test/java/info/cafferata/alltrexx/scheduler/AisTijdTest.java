package info.cafferata.alltrexx.scheduler;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

class AisTijdTest {

    @ParameterizedTest
    @ValueSource(strings = {"2026-12-25 12:00:00 GMT", "2026-12-25 12:00:00 UTC", "2026-12-25T12:00:00Z",
        "2026-12-25T12:00:00", "2026-12-25T12:00:00.000Z", "2026-12-25T13:00:00+01:00", "1798200000"})
    void leestAlleVormenAlsUtc(String tekst) {
        assertThat(AisTijd.lees(tekst)).isEqualTo(Instant.parse("2026-12-25T12:00:00Z"));
    }

    @Test
    void geenTijdGeeftNull() {
        assertThat(AisTijd.lees(null)).isNull();
        assertThat(AisTijd.lees("")).isNull();
        assertThat(AisTijd.lees("onbekend")).isNull();
    }
}
