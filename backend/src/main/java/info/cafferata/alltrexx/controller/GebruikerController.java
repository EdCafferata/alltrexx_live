package info.cafferata.alltrexx.controller;

import info.cafferata.alltrexx.model.Gebruiker;
import info.cafferata.alltrexx.security.AdminKey;
import info.cafferata.alltrexx.security.RateLimiter;
import info.cafferata.alltrexx.service.GebruikerService;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.time.Duration;
import java.util.List;
import java.util.Map;

/**
 * Gebruikers: zelf-aanmelden bij login (publiek) + beheer (X-Admin-Key, zie AdminKey).
 * Minimaal model: opaak CloudKit-ID + abonnement (FREE/PRO). Geen persoonsgegevens.
 *
 *  POST   /api/gebruikers/aanmelden        body { externeId, naam? }  (publiek, per IP gelimiteerd)
 *  GET    /api/gebruikers                  X-Admin-Key  → lijst
 *  PUT    /api/gebruikers/{id}/abonnement  X-Admin-Key  body { abonnement }
 *  DELETE /api/gebruikers/{id}             X-Admin-Key
 */
@RestController
@RequestMapping("/api/gebruikers")
@RequiredArgsConstructor
@CrossOrigin(origins = "*")
public class GebruikerController {

    private final GebruikerService service;
    private final AdminKey adminKey;
    private final RateLimiter rateLimiter;

    @PostMapping("/aanmelden")
    public ResponseEntity<Gebruiker> aanmelden(@RequestBody Map<String, Object> body, HttpServletRequest request) {
        if (!rateLimiter.probeer("aanmelden:ip:" + RateLimiter.clientIp(request), 30, Duration.ofHours(1))) {
            throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS, "Te veel verzoeken — probeer het later opnieuw");
        }
        if (!(body.get("externeId") instanceof String externeId) || !externeId.matches("[A-Za-z0-9_-]{8,100}")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "externeId ontbreekt of is ongeldig");
        }
        String naam = body.get("naam") instanceof String n ? n.substring(0, Math.min(n.length(), 100)) : null;
        // Of iemand beheerder is bepaalt alleen de server (PRO_ACCOUNT_IDS); een veld daarvoor in de body telt niet.
        return ResponseEntity.ok(service.aanmelden(externeId, naam));
    }

    @GetMapping
    public ResponseEntity<List<Gebruiker>> lijst(
            @RequestHeader(value = "X-Admin-Key", required = false) String key) {
        adminKey.controleer(key);
        return ResponseEntity.ok(service.alle());
    }

    @PutMapping("/{id}/abonnement")
    public ResponseEntity<Gebruiker> zetAbonnement(
            @RequestHeader(value = "X-Admin-Key", required = false) String key,
            @PathVariable Long id, @RequestBody Map<String, String> body) {
        adminKey.controleer(key);
        return ResponseEntity.ok(service.zetAbonnement(id, body.get("abonnement")));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> verwijder(
            @RequestHeader(value = "X-Admin-Key", required = false) String key,
            @PathVariable Long id) {
        adminKey.controleer(key);
        service.verwijder(id);
        return ResponseEntity.noContent().build();
    }
}
