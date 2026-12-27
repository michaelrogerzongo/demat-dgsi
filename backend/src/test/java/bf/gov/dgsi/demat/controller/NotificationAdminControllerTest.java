package bf.gov.dgsi.demat.controller;

import bf.gov.dgsi.demat.dto.NotificationAdminDto;
import bf.gov.dgsi.demat.notification.Notification;
import bf.gov.dgsi.demat.notification.repo.NotificationRepository;
import bf.gov.dgsi.demat.service.NotificationEnvoiService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.ResponseEntity;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class NotificationAdminControllerTest {

    @Mock private NotificationRepository repository;
    @Mock private NotificationEnvoiService notificationEnvoiService;

    private NotificationAdminController controller;

    @BeforeEach
    void setUp() {
        controller = new NotificationAdminController(repository, notificationEnvoiService);
    }

    private Notification notif(String statut, String type) {
        Notification n = new Notification();
        n.setId(UUID.randomUUID());
        n.setDestinataireId("citoyen");
        n.setDestinataireEmail("f@t.bf");
        n.setTypeNotification(type);
        n.setCanal("EMAIL");
        n.setSujet("Sujet");
        n.setCorps("Corps");
        n.setPriorite(0);
        n.setStatut(statut);
        n.setTentatives(0);
        n.setDateCreation(Instant.now());
        return n;
    }

    @Test
    void listerSansFiltreRetourneTout() {
        when(repository.findAll()).thenReturn(List.of(notif("EN_ATTENTE", "STATUT_DOSSIER"), notif("ENVOYEE", "STATUT_DOSSIER")));

        ResponseEntity<List<NotificationAdminDto>> resp = controller.lister(null, null);

        assertEquals(200, resp.getStatusCode().value());
        assertEquals(2, resp.getBody().size());
    }

    @Test
    void listerFiltreParStatut() {
        when(repository.findByStatut("EN_ATTENTE")).thenReturn(List.of(notif("EN_ATTENTE", "STATUT_DOSSIER")));

        ResponseEntity<List<NotificationAdminDto>> resp = controller.lister("EN_ATTENTE", null);

        assertEquals(1, resp.getBody().size());
        assertEquals("EN_ATTENTE", resp.getBody().get(0).getStatut());
    }

    @Test
    void listerFiltreParType() {
        when(repository.findByTypeNotificationAndCanal("ESCALADE_OPERATION", "EMAIL"))
                .thenReturn(List.of(notif("EN_ATTENTE", "ESCALADE_OPERATION")));

        ResponseEntity<List<NotificationAdminDto>> resp = controller.lister(null, "ESCALADE_OPERATION");

        assertEquals(1, resp.getBody().size());
        assertEquals("ESCALADE_OPERATION", resp.getBody().get(0).getTypeNotification());
    }

    @Test
    void listerListeVideRetourneListeVide() {
        when(repository.findAll()).thenReturn(List.of());

        ResponseEntity<List<NotificationAdminDto>> resp = controller.lister(null, null);

        assertEquals(200, resp.getStatusCode().value());
        assertTrue(resp.getBody().isEmpty());
    }

    @Test
    void envoyerRetourneLeNombreEnvoye() {
        when(notificationEnvoiService.envoiEnAttente()).thenReturn(3);

        var resp = controller.envoyer();

        assertEquals(200, resp.getStatusCode().value());
        assertEquals(3, resp.getBody().get("notificationsEnvoyees"));
    }
}
