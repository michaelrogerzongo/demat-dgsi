package bf.gov.dgsi.demat.notification.repo;

import java.time.Instant;
import java.util.UUID;
import java.util.List;
import bf.gov.dgsi.demat.notification.Notification;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

@Repository
public interface NotificationRepository extends JpaRepository<Notification, UUID> {

    List<Notification> findByDestinataireId(String destinataireId);

    List<Notification> findByStatut(String statut);

    List<Notification> findByTypeNotificationAndCanal(String typeNotification, String canal);

    /** Journal, le plus récent en premier. Un filtre vide ne filtre pas. */
    @Query("""
        SELECT n FROM Notification n
         WHERE (:statut = '' OR n.statut = :statut)
           AND (:type = '' OR n.typeNotification = :type)
         ORDER BY n.dateCreation DESC, n.id
        """)
    Page<Notification> journal(@Param("statut") String statut, @Param("type") String type, Pageable page);

    @Query("""
        SELECT n FROM Notification n
         WHERE n.destinataireId = :destinataireId
           AND (:nonLues = false OR n.lueLe IS NULL)
         ORDER BY n.dateCreation DESC, n.id
        """)
    Page<Notification> duDestinataire(@Param("destinataireId") String destinataireId,
                                      @Param("nonLues") boolean nonLues, Pageable page);

    long countByDestinataireIdAndLueLeIsNull(String destinataireId);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
        UPDATE Notification n SET n.lueLe = :maintenant
         WHERE n.id = :id AND n.destinataireId = :destinataireId AND n.lueLe IS NULL
        """)
    int marquerLue(@Param("id") UUID id, @Param("destinataireId") String destinataireId,
                   @Param("maintenant") Instant maintenant);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("UPDATE Notification n SET n.lueLe = :maintenant WHERE n.destinataireId = :destinataireId AND n.lueLe IS NULL")
    int toutMarquerLu(@Param("destinataireId") String destinataireId, @Param("maintenant") Instant maintenant);

    List<Notification> findByPrioriteOrderByDateCreationDesc(Integer priorite);
}