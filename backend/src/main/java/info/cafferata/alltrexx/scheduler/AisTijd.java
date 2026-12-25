package info.cafferata.alltrexx.scheduler;

import java.time.DateTimeException;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;

/** Leest de meettijd (UTC) uit AIS-berichten van AISHub en Kpler. */
final class AisTijd {

    private AisTijd() {}

    /**
     * Accepteert "2026-12-25 12:00:00 GMT" (AISHub), ISO 8601 met of zonder zone (Kpler)
     * en epoch-seconden. Geeft null als de tekst geen tijd is.
     */
    static Instant lees(String tekst) {
        if (tekst == null || tekst.isBlank()) return null;
        String t = tekst.trim();
        try {
            if (t.matches("\\d{9,11}")) return Instant.ofEpochSecond(Long.parseLong(t));
            t = t.replaceFirst("\\s*(GMT|UTC)$", "Z").replaceFirst(" ", "T");
            return t.matches(".*(Z|[+-]\\d{2}:\\d{2})$")
                ? OffsetDateTime.parse(t).toInstant()
                : LocalDateTime.parse(t).toInstant(ZoneOffset.UTC);
        } catch (DateTimeException e) {
            return null;
        }
    }
}
