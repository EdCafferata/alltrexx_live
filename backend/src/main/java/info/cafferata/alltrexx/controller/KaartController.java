package info.cafferata.alltrexx.controller;

import info.cafferata.alltrexx.dto.PositieDto;
import info.cafferata.alltrexx.model.TrackerType;
import info.cafferata.alltrexx.security.AdminKey;
import info.cafferata.alltrexx.service.TrackerService;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * Publieke API voor de kaart — geen authenticatie vereist voor lezen.
 */
@RestController
@RequestMapping("/api/kaart")
@RequiredArgsConstructor
@CrossOrigin(origins = "*")
public class KaartController {

    private final TrackerService trackerService;
    private final AdminKey adminKey;

    /**
     * Alle actuele posities voor de live kaart.
     * GET /api/kaart/live
     */
    @GetMapping("/live")
    public ResponseEntity<List<PositieDto>> liveKaart() {
        return ResponseEntity.ok(trackerService.liveKaart());
    }

    /**
     * Laatste update per databron (AISHUB, KPLER, ...) — voor de bron-ticker.
     * GET /api/kaart/bronnen
     */
    @GetMapping("/bronnen")
    public ResponseEntity<List<info.cafferata.alltrexx.repository.PositieRepository.BronStatus>> bronnen() {
        return ResponseEntity.ok(trackerService.bronnenStatus());
    }

    /**
     * Actuele posities gefilterd op type.
     * GET /api/kaart/live?type=BOAT
     */
    @GetMapping("/live/{type}")
    public ResponseEntity<List<PositieDto>> liveKaartPerType(
            @PathVariable TrackerType type) {
        return ResponseEntity.ok(trackerService.liveKaartPerType(type));
    }

    /**
     * Route van een tracker. Standaard de afgelopen X uur
     * ({@code GET /api/kaart/route/1?uur=24}), of een expliciet tijdvenster met
     * begin/eind ({@code GET /api/kaart/route/1?van=2026-10-01T00:00:00&tot=2026-10-07T23:59:59}).
     * Openbaar zijn alleen de laatste 7 dagen; ouder alleen met de eigen sleutel van de tracker
     * (X-Tracker-Token) of de beheersleutel (X-Admin-Key). Anders wordt het begin ingekort (#49).
     */
    @GetMapping("/route/{trackerId}")
    public ResponseEntity<List<PositieDto>> route(
            @PathVariable Long trackerId,
            @RequestHeader(value = "X-Tracker-Token", required = false) String token,
            @RequestHeader(value = "X-Admin-Key", required = false) String beheersleutel,
            @RequestParam(defaultValue = "24") int uur,
            @RequestParam(required = false)
                @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime van,
            @RequestParam(required = false)
                @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime tot) {
        if (!adminKey.klopt(beheersleutel) && !trackerService.isEigenSleutel(trackerId, token)) {
            uur = Math.min(uur, TrackerService.MAX_UUR_OPENBAAR);
            LocalDateTime grens = LocalDateTime.now().minusHours(TrackerService.MAX_UUR_OPENBAAR);
            if (van != null && van.isBefore(grens)) van = grens;
        }
        if (van != null && tot != null) {
            return ResponseEntity.ok(trackerService.routeTussen(trackerId, van, tot));
        }
        return ResponseEntity.ok(trackerService.route(trackerId, uur));
    }

    /**
     * Routes van alle trackers van een type in een keer: {"trackerId": [[lat, lon], ...]}.
     * GET /api/kaart/routes/BOAT?uur=24 (1 t/m 168 uur, anders 400)
     */
    @GetMapping("/routes/{type}")
    public ResponseEntity<Map<Long, List<double[]>>> routesPerType(
            @PathVariable TrackerType type,
            @RequestParam(defaultValue = "24") int uur) {
        if (uur < 1 || uur > TrackerService.MAX_UUR_OPENBAAR) return ResponseEntity.badRequest().build();
        return ResponseEntity.ok(trackerService.routesPerType(type, uur));
    }
}
