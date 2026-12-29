package bf.gov.dgsi.demat.controller;

import bf.gov.dgsi.demat.dto.NotificationAdminDto;
import bf.gov.dgsi.demat.dto.PageDto;
import bf.gov.dgsi.demat.notification.Notification;
import bf.gov.dgsi.demat.notification.repo.NotificationRepository;
import bf.gov.dgsi.demat.service.NotificationEnvoiService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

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

    private static Page<Notification> page(List<Notification> lignes, int index, int taille, long total) {
        return new PageImpl<>(lignes, PageRequest.of(index, taille), total);
    }

    @Test
    void listerSansFiltreRetourneLaPageEtSaPosition() {
        when(repository.journal("", "", PageRequest.of(1, 10))).thenReturn(page(
                List.of(notif("EN_ATTENTE", "STATUT_DOSSIER"), notif("ENVOYEE", "STATUT_DOSSIER")), 1, 10, 12));

        PageDto<NotificationAdminDto> p = controller.lister("", "", 2, 10).getBody();

        assertEquals(2, p.lignes().size());
        assertEquals(List.of(2, 2, 11, 12), List.of(p.numero(), p.pages(), p.de(), p.a()));
        assertEquals(12, p.total());
    }

    @Test
    void listerCombineLesFiltres() {
        when(repository.journal("EN_ATTENTE", "ESCALADE_OPERATION", PageRequest.of(0, 10)))
                .thenReturn(page(List.of(notif("EN_ATTENTE", "ESCALADE_OPERATION")), 0, 10, 1));

        PageDto<NotificationAdminDto> p = controller.lister("EN_ATTENTE", "ESCALADE_OPERATION", 1, 10).getBody();

        assertEquals("EN_ATTENTE", p.lignes().get(0).getStatut());
        assertEquals("ESCALADE_OPERATION", p.lignes().get(0).getTypeNotification());
    }

    @Test
    void unePageTropLoinRameneALaDerniere() {
        when(repository.journal("", "", PageRequest.of(98, 10))).thenReturn(page(List.of(), 98, 10, 12));
        when(repository.journal("", "", PageRequest.of(1, 10)))
                .thenReturn(page(List.of(notif("ENVOYEE", "STATUT_DOSSIER")), 1, 10, 12));

        assertEquals(2, controller.lister("", "", 99, 10).getBody().numero());
    }

    @Test
    void listerListeVideEtTailleBornee() {
        when(repository.journal("", "", PageRequest.of(0, 100))).thenReturn(page(List.of(), 0, 100, 0));

        PageDto<NotificationAdminDto> p = controller.lister("", "", -5, 100000).getBody();

        assertTrue(p.lignes().isEmpty());
        assertEquals(List.of(1, 1, 0, 0), List.of(p.numero(), p.pages(), p.de(), p.a()));
    }

    @Test
    void envoyerRetourneLeNombreEnvoye() {
        when(notificationEnvoiService.envoiEnAttente()).thenReturn(3);

        var resp = controller.envoyer();

        assertEquals(200, resp.getStatusCode().value());
        assertEquals(3, resp.getBody().get("notificationsEnvoyees"));
    }
}
