package bf.gov.dgsi.demat.service;

import bf.gov.dgsi.demat.notification.Notification;
import bf.gov.dgsi.demat.notification.repo.NotificationRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class NotificationEnvoiServiceTest {

    @Mock private NotificationRepository repository;
    @Mock private EmailSender emailSender;

    private NotificationEnvoiService service;

    @BeforeEach
    void setUp() {
        service = new NotificationEnvoiService(repository, emailSender);
        lenient().when(repository.save(any(Notification.class)))
                .thenAnswer(inv -> inv.getArgument(0));
    }

    private Notification notif(String statut, int tentatives, int max) {
        Notification n = new Notification();
        n.setId(UUID.randomUUID());
        n.setDestinataireId("citoyen");
        n.setDestinataireEmail("f@t.bf");
        n.setSujet("Sujet");
        n.setCorps("Corps");
        n.setStatut(statut);
        n.setTentatives(tentatives);
        n.setMaxTentatives(max);
        return n;
    }

    @Test
    void envoiEnAttenteEnvoieLesNotifications() {
        Notification n = notif("EN_ATTENTE", 0, 3);
        when(repository.findByStatut("EN_ATTENTE")).thenReturn(List.of(n));
        doNothing().when(emailSender).envoyer(anyString(), anyString(), anyString());

        int envoyees = service.envoiEnAttente();

        assertEquals(1, envoyees);
        assertEquals("ENVOYEE", n.getStatut());
        assertNotNull(n.getDateEnvoi());
        assertEquals(1, n.getTentatives());
        assertNull(n.getErreurMessage());
    }

    @Test
    void envoiEnAttenteAucuneNotification() {
        when(repository.findByStatut("EN_ATTENTE")).thenReturn(List.of());

        int envoyees = service.envoiEnAttente();

        assertEquals(0, envoyees);
        verify(emailSender, never()).envoyer(anyString(), anyString(), anyString());
    }

    @Test
    void echecAugmenteTentativesMaisResteEnAttente() {
        Notification n = notif("EN_ATTENTE", 0, 3);
        when(repository.findByStatut("EN_ATTENTE")).thenReturn(List.of(n));
        doThrow(new RuntimeException("SMTP down")).when(emailSender)
                .envoyer(anyString(), anyString(), anyString());

        int envoyees = service.envoiEnAttente();

        assertEquals(0, envoyees);
        assertEquals("EN_ATTENTE", n.getStatut());
        assertEquals(1, n.getTentatives());
        assertNotNull(n.getErreurMessage());
        assertTrue(n.getErreurMessage().contains("SMTP down"));
    }

    @Test
    void echecAuMaxTentativesPasseEnEchec() {
        Notification n = notif("EN_ATTENTE", 2, 3);
        when(repository.findByStatut("EN_ATTENTE")).thenReturn(List.of(n));
        doThrow(new RuntimeException("boom")).when(emailSender)
                .envoyer(anyString(), anyString(), anyString());

        service.envoiEnAttente();

        assertEquals("ECHEC", n.getStatut());
        assertEquals(3, n.getTentatives());
    }

    @Test
    void melangeSuccesEchec() {
        Notification ok = notif("EN_ATTENTE", 0, 3);
        Notification ko = notif("EN_ATTENTE", 2, 3);
        when(repository.findByStatut("EN_ATTENTE")).thenReturn(List.of(ok, ko));
        doNothing().doThrow(new RuntimeException("fail"))
                .when(emailSender).envoyer(anyString(), anyString(), anyString());

        int envoyees = service.envoiEnAttente();

        assertEquals(1, envoyees);
        assertEquals("ENVOYEE", ok.getStatut());
        assertEquals("ECHEC", ko.getStatut());
        verify(repository, times(2)).save(any(Notification.class));
    }
}
