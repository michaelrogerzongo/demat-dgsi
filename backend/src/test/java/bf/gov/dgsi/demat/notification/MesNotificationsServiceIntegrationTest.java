package bf.gov.dgsi.demat.notification;

import bf.gov.dgsi.demat.dto.MaNotificationDto;
import bf.gov.dgsi.demat.dto.PageDto;
import bf.gov.dgsi.demat.notification.repo.NotificationRepository;
import bf.gov.dgsi.demat.service.MesNotificationsService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/** Chacun ne voit et ne marque que ses propres notifications. */
@SpringBootTest
@ActiveProfiles("test")
@Transactional
class MesNotificationsServiceIntegrationTest {

    @Autowired private MesNotificationsService service;
    @Autowired private NotificationRepository repository;

    private final String fatimata = UUID.randomUUID().toString();
    private final String voisin = UUID.randomUUID().toString();

    private Notification creer(String destinataire, String metadonnees) {
        Notification n = new Notification();
        n.setDestinataireId(destinataire);
        n.setTypeNotification("STATUT_DOSSIER");
        n.setCanal("EMAIL");
        n.setSujet("Sujet");
        n.setCorps("Votre demande a été acceptée.");
        n.setMetadonneesJson(metadonnees);
        return repository.saveAndFlush(n);
    }

    @Test
    void listeSeulementLesSiennesAvecLeDossier() {
        creer(fatimata, "{\"reference\":\"D-0099\",\"nouveauStatut\":\"ACCEPTE\"}");
        creer(voisin, null);

        PageDto<MaNotificationDto> page = service.lister(fatimata, false, 1, 10);

        assertThat(page.total()).isEqualTo(1);
        MaNotificationDto n = page.lignes().get(0);
        assertThat(n.reference()).isEqualTo("D-0099");
        assertThat(n.statutDossier()).isEqualTo("ACCEPTE");
        assertThat(n.lue()).isFalse();
        assertThat(service.lister(voisin, false, 1, 10).lignes().get(0).reference()).isNull();
    }

    @Test
    void marquerLueNeTouchePasCellesDesAutres() {
        Notification mienne = creer(fatimata, null);
        creer(fatimata, null);
        Notification autre = creer(voisin, null);

        service.marquerLue(mienne.getId(), fatimata);
        service.marquerLue(autre.getId(), fatimata);

        assertThat(service.compterNonLues(fatimata)).isEqualTo(1);
        assertThat(service.compterNonLues(voisin)).isEqualTo(1);
        assertThat(service.lister(fatimata, true, 1, 10).lignes())
                .extracting(MaNotificationDto::id).doesNotContain(mienne.getId());
        assertThat(service.lister(fatimata, false, 1, 10).total()).isEqualTo(2);

        service.toutMarquerLu(fatimata);
        assertThat(service.compterNonLues(fatimata)).isZero();
        assertThat(service.compterNonLues(voisin)).isEqualTo(1);
    }
}
