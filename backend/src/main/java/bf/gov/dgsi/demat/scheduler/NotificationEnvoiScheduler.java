package bf.gov.dgsi.demat.scheduler;

import bf.gov.dgsi.demat.service.NotificationEnvoiService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "demat.notifications.envoi.enabled", havingValue = "true")
public class NotificationEnvoiScheduler {

    private static final Logger log = LoggerFactory.getLogger(NotificationEnvoiScheduler.class);
    private final NotificationEnvoiService service;

    public NotificationEnvoiScheduler(NotificationEnvoiService service) {
        this.service = service;
    }

    @Scheduled(
        fixedDelayString = "${demat.notifications.envoi.delai-ms:300000}",
        initialDelayString = "${demat.notifications.envoi.initial-delay-ms:30000}"
    )
    public void executer() {
        try {
            int n = service.envoiEnAttente();
            if (n > 0) {
                log.info("Envoi notifications : {} envoyee(s)", n);
            }
        } catch (Exception e) {
            log.error("Envoi notifications : echec : {}", e.getMessage(), e);
        }
    }
}
