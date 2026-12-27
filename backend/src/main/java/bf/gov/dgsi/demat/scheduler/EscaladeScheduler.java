package bf.gov.dgsi.demat.scheduler;

import bf.gov.dgsi.demat.service.EscaladeService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "demat.escalade.enabled", havingValue = "true")
public class EscaladeScheduler {

    private static final Logger log = LoggerFactory.getLogger(EscaladeScheduler.class);

    private final EscaladeService escaladeService;

    public EscaladeScheduler(EscaladeService escaladeService) {
        this.escaladeService = escaladeService;
    }

    @Scheduled(
        fixedDelayString = "${demat.escalade.delai-ms:3600000}",
        initialDelayString = "${demat.escalade.initial-delay-ms:60000}"
    )
    public void executer() {
        try {
            int n = escaladeService.declencher();
            if (n > 0) {
                log.info("Escalade planifiee : {} notification(s) creee(s)", n);
            }
        } catch (Exception e) {
            log.error("Escalade planifiee : echec : {}", e.getMessage(), e);
        }
    }
}
