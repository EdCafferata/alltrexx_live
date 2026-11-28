package info.cafferata.alltrexx.model;

import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDateTime;

/**
 * Een tracker-object: boot, fiets, auto, vliegtuig of persoon.
 * Heeft een naam, type en optioneel een externe ID (bijv. MMSI voor boten).
 */
@Entity
@Table(name = "trackers")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Tracker {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String naam;

    @Column(nullable = false)
    @Enumerated(EnumType.STRING)
    private TrackerType type;

    /** Externe ID — MMSI/AIS-nummer voor boten, vluchtnummer voor vliegtuigen, etc. */
    private String externeId;

    /** Bootnaam — afkomstig van MarineTraffic (SHIPNAME); kan afwijken van 'naam'. */
    private String bootnaam;

    /** Schipper — handmatig of via de RNH/mobile-app ingevoerd (niet van MarineTraffic). */
    private String schipper;

    /** Telefoonnummer — sleutel waarmee de mobiele app posities binnenstuurt (niet-boten). */
    private String telefoon;

    /** Geheime token per toestel: de mobiele app stuurt posities met deze token.
     *  Basis voor abonnement/activatie per toestel (samen met 'actief'). */
    @Column(unique = true)
    private String token;

    /** Abonnement van deze sleutel: "FREE" (gratis) of "PRO" (betaald, binnenkort).
     *  Gate voor toekomstige Pro-features per toestel. */
    @Builder.Default
    private String abonnement = "FREE";

    /** Herkomst-app van een gratis sleutel, bijv. "rnh" (RNH Tracker); null = Alltrexx Mobile/handmatig.
     *  Losstaand van Positie.bron (databron per positie: AISHUB/ADSB/MOBIEL…). */
    @Column(length = 20)
    private String bron;

    /** Omschrijving / extra info */
    private String omschrijving;

    /** URL naar een afbeelding van de tracker */
    private String afbeeldingUrl;

    private boolean actief = true;

    /** Tijdstip van de laatste betaling (Pro, binnenkort). Bepaalt de bewaartermijn van
     *  betaalde trackers: tot 7 jaar na de laatste betaling (zie BewaartermijnService).
     *  null = (nog) nooit betaald. Kolom wordt via ddl-auto=update nullable toegevoegd. */
    private LocalDateTime laatsteBetaling;

    @Column(updatable = false)
    private LocalDateTime aangemaakt = LocalDateTime.now();
}
