package info.cafferata.alltrexx.controller;

import info.cafferata.alltrexx.model.Positie;
import info.cafferata.alltrexx.security.RateLimiter;
import info.cafferata.alltrexx.service.MobielService;
import info.cafferata.alltrexx.service.NaamFilter;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.time.Duration;
import java.util.Map;

/**
 * API voor de mobiele Alltrexx-app (zoals BVK/RHN): de app stuurt posities in
 * met een per-toestel token. De token hoort bij één tracker en is de basis voor
 * abonnement/activatie per toestel. Geen JWT — de token is de sleutel.
 *
 * POST /api/mobiel/positie
 * Body: { "token": "...", "lat": 52.37, "lon": 4.89, "snelheid": 12.3, "koers": 180, "hoogte": 0, "tijdstip": 1766664000000 }
 * snelheid in km/u; tijdstip (optioneel) = meettijd in epoch-milliseconden, hoogstens 7 dagen oud (anders 400).
 */
@RestController
@RequestMapping("/api/mobiel")
@RequiredArgsConstructor
@CrossOrigin(origins = "*")
public class MobielController {

    static final int POSITIES_PER_UUR = 2000;

    private final MobielService mobielService;
    private final RateLimiter rateLimiter;
    private final NaamFilter naamFilter;

    @PostMapping("/positie")
    public ResponseEntity<Positie> nieuwePositie(@RequestBody Map<String, Object> body) {
        if (!(body.get("token") instanceof String token) || token.isBlank() || token.length() > 100) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Token ontbreekt");
        }
        // Alleen tegen het volschrijven van de database: de apps sturen er hoogstens 720 per uur, en na een
        // periode zonder verbinding alles tegelijk.
        if (!rateLimiter.probeer("positie:" + token, POSITIES_PER_UUR, Duration.ofHours(1))) {
            throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS, "Te veel posities");
        }
        double lat = getal(body, "lat", Double.NaN), lon = getal(body, "lon", Double.NaN);
        if (!(Math.abs(lat) <= 90) || !(Math.abs(lon) <= 180)) {       // NaN = ontbreekt of geen getal
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "lat en lon zijn verplicht en moeten geldig zijn");
        }
        double snelheid = getal(body, "snelheid", 0), koers = getal(body, "koers", 0), hoogte = getal(body, "hoogte", 0);
        Long tijdstip = body.get("tijdstip") instanceof Number n ? n.longValue() : null;

        try {
            Positie opgeslagen = mobielService.slaPositieOpViaToken(token, lat, lon, snelheid, koers, hoogte, tijdstip);
            return ResponseEntity.ok(opgeslagen);
        } catch (MobielService.PositieTeOudException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, e.getMessage());
        } catch (IllegalArgumentException e) {
            // onbekende of inactieve token → 403 (toestel niet (meer) geactiveerd/geabonneerd)
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, e.getMessage());
        }
    }

    private static double getal(Map<String, Object> body, String veld, double anders) {
        return body.get(veld) instanceof Number n && Double.isFinite(n.doubleValue()) ? n.doubleValue() : anders;
    }

    /**
     * Naam van de eigen tracker wijzigen.
     * POST /api/mobiel/naam, body { "token": "...", "naam": "..." }; zelfde naamregels als bij een nieuwe sleutel.
     */
    @PostMapping("/naam")
    public ResponseEntity<Map<String, Object>> wijzigNaam(@RequestBody Map<String, Object> body, HttpServletRequest request) {
        if (!rateLimiter.probeer("naam:ip:" + RateLimiter.clientIp(request), 20, Duration.ofHours(1))) {
            throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS, "Te veel verzoeken — probeer het later opnieuw");
        }
        if (!(body.get("token") instanceof String token) || token.isBlank()) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Token ontbreekt");
        }
        String naam = body.get("naam") instanceof String s ? s.trim() : "";
        if (naam.length() > 100) naam = naam.substring(0, 100);
        if (naam.isEmpty() || !naamFilter.isToegestaan(naam)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Deze naam is niet toegestaan. Kies een andere naam.");
        }
        try {
            mobielService.wijzigNaamViaToken(token.trim(), naam);
            return ResponseEntity.ok(Map.of("naam", naam));
        } catch (IllegalArgumentException e) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, e.getMessage());
        }
    }

    /**
     * In-app verwijderen van tracker + alle posities (App Store 5.1.1(v)).
     * POST /api/mobiel/verwijder of DELETE /api/mobiel/tracker, body { "token": "..." }
     * (of header X-Tracker-Token). Alleen de token-houder wist zijn eigen tracker.
     * Per IP gelimiteerd tegen token-raden.
     */
    @RequestMapping(value = {"/verwijder", "/tracker"}, method = {RequestMethod.POST, RequestMethod.DELETE})
    public ResponseEntity<Map<String, Object>> verwijder(@RequestBody(required = false) Map<String, Object> body,
                                                         @RequestHeader(value = "X-Tracker-Token", required = false) String headerToken,
                                                         HttpServletRequest request) {
        if (!rateLimiter.probeer("verwijder:ip:" + RateLimiter.clientIp(request), 20, Duration.ofHours(1))) {
            throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS, "Te veel verzoeken — probeer het later opnieuw");
        }
        String token = body != null && body.get("token") instanceof String s ? s : headerToken;
        if (token == null || token.isBlank()) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Token ontbreekt");
        }
        try {
            long posities = mobielService.verwijderViaToken(token.trim());
            return ResponseEntity.ok(Map.of("verwijderd", true, "posities", posities));
        } catch (IllegalArgumentException e) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, e.getMessage());
        }
    }
}
