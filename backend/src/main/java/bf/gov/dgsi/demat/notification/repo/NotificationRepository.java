package bf.gov.dgsi.demat.notification.repo;

import java.util.UUID;
import java.util.List;
import bf.gov.dgsi.demat.notification.Notification;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface NotificationRepository extends JpaRepository<Notification, UUID> {

    List<Notification> findByDestinataireId(String destinataireId);

    List<Notification> findByStatut(String statut);

    List<Notification> findByTypeNotificationAndCanal(String typeNotification, String canal);

    List<Notification> findByPrioriteOrderByDateCreationDesc(Integer priorite);
}