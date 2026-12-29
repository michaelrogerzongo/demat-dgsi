package bf.gov.dgsi.demat.notification;

import bf.gov.dgsi.demat.notification.repo.NotificationRepository;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class JournalNotificationsIntegrationTest {

    @Autowired private NotificationRepository repository;
    @Autowired private EntityManager em;

    /** Type propre au test : la base peut contenir d'autres notifications. */
    private final String type = "T" + UUID.randomUUID().toString().substring(0, 8);

    private void creer(int rang, String statut) {
        Notification n = new Notification();
        n.setDestinataireId("citoyen");
        n.setTypeNotification(type);
        n.setCanal("EMAIL");
        n.setSujet("N" + rang);
        n.setCorps("Corps");
        n.setStatut(statut);
        repository.saveAndFlush(n);
        // La date est posée à l'enregistrement : on l'écarte ensuite pour un ordre certain.
        em.createQuery("UPDATE Notification n SET n.dateCreation = :date WHERE n.id = :id")
                .setParameter("date", Instant.parse("2026-01-01T00:00:00Z").plusSeconds(rang))
                .setParameter("id", n.getId()).executeUpdate();
    }

    @Test
    void lesPlusRecentesDAbordPageParPageEtFiltresCombines() {
        for (int i = 1; i <= 12; i++) creer(i, i % 2 == 0 ? "ENVOYEE" : "ECHEC");

        Page<Notification> premiere = repository.journal("", type, PageRequest.of(0, 5));
        assertThat(premiere.getTotalElements()).isEqualTo(12);
        assertThat(premiere.getTotalPages()).isEqualTo(3);
        assertThat(premiere).extracting(Notification::getSujet).containsExactly("N12", "N11", "N10", "N9", "N8");

        assertThat(repository.journal("", type, PageRequest.of(2, 5)))
                .extracting(Notification::getSujet).containsExactly("N2", "N1");
        assertThat(repository.journal("ECHEC", type, PageRequest.of(0, 3)))
                .extracting(Notification::getSujet).containsExactly("N11", "N9", "N7");
    }
}
