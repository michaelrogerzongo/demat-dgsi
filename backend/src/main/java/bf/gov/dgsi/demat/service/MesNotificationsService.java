package bf.gov.dgsi.demat.service;

import bf.gov.dgsi.demat.dto.MaNotificationDto;
import bf.gov.dgsi.demat.dto.PageDto;
import bf.gov.dgsi.demat.notification.Notification;
import bf.gov.dgsi.demat.notification.repo.NotificationRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.time.Instant;
import java.util.UUID;

/** Les notifications de la personne connectée. L'identifiant vient toujours du jeton, jamais de la requête. */
@Service
@Transactional
public class MesNotificationsService {

    private static final JsonMapper JSON = new JsonMapper();

    private final NotificationRepository repository;

    public MesNotificationsService(NotificationRepository repository) {
        this.repository = repository;
    }

    @Transactional(readOnly = true)
    public PageDto<MaNotificationDto> lister(String destinataireId, boolean nonLues, int page, int taille) {
        return PageDto.charger(p -> repository.duDestinataire(destinataireId, nonLues, p),
                page, taille, MesNotificationsService::toDto);
    }

    @Transactional(readOnly = true)
    public long compterNonLues(String destinataireId) {
        return repository.countByDestinataireIdAndLueLeIsNull(destinataireId);
    }

    /** Sans effet si la notification est à quelqu'un d'autre ou déjà lue. */
    public void marquerLue(UUID id, String destinataireId) {
        repository.marquerLue(id, destinataireId, Instant.now());
    }

    public void toutMarquerLu(String destinataireId) {
        repository.toutMarquerLu(destinataireId, Instant.now());
    }

    private static MaNotificationDto toDto(Notification n) {
        JsonNode infos = infos(n.getMetadonneesJson());
        return new MaNotificationDto(n.getId(), n.getTypeNotification(), n.getCorps(),
                texte(infos, "reference"), texte(infos, "nouveauStatut"), n.getDateCreation(), n.getLueLe() != null);
    }

    private static JsonNode infos(String json) {
        if (json == null || json.isBlank()) return null;
        try {
            return JSON.readTree(json);
        } catch (JacksonException e) {
            return null;
        }
    }

    private static String texte(JsonNode infos, String champ) {
        JsonNode valeur = infos == null ? null : infos.get(champ);
        return valeur == null || valeur.isNull() ? null : valeur.asString();
    }
}
