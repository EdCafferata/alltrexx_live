package info.cafferata.alltrexx.repository;

import info.cafferata.alltrexx.model.Tracker;
import info.cafferata.alltrexx.model.TrackerType;
import org.springframework.data.jpa.repository.JpaRepository;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface TrackerRepository extends JpaRepository<Tracker, Long> {
    List<Tracker> findByActief(boolean actief);
    List<Tracker> findByType(TrackerType type);
    List<Tracker> findByTypeAndActief(TrackerType type, boolean actief);
    Optional<Tracker> findByExterneId(String externeId);
    Optional<Tracker> findByToken(String token);

    /** Gebruikers-trackers (sleutel met token, geen MMSI/ICAO) met dit abonnement, aangemaakt vóór 'grens'. */
    List<Tracker> findByAbonnementAndTokenIsNotNullAndExterneIdIsNullAndAangemaaktBefore(
        String abonnement, LocalDateTime grens);

    /** Betaalde gebruikers-trackers waarvan de laatste betaling vóór 'grens' ligt (null telt niet mee). */
    List<Tracker> findByAbonnementNotAndTokenIsNotNullAndExterneIdIsNullAndLaatsteBetalingBefore(
        String abonnement, LocalDateTime grens);
}
