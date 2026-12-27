package bf.gov.dgsi.demat.service;

import bf.gov.dgsi.demat.notification.Notification;
import bf.gov.dgsi.demat.notification.repo.NotificationRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

@Service
@Transactional
public class NotificationEnvoiService {

    private static final Logger log = LoggerFactory.getLogger(NotificationEnvoiService.class);

    private final NotificationRepository repository;
    private final EmailSender emailSender;

    public NotificationEnvoiService(NotificationRepository repository, EmailSender emailSender) {
        this.repository = repository;
        this.emailSender = emailSender;
    }

    public int envoiEnAttente() {
        List<Notification> enAttente = repository.findByStatut("EN_ATTENTE");
        int envoyees = 0;
        Instant now = Instant.now();
        for (Notification n : enAttente) {
            try {
                emailSender.envoyer(n.getDestinataireEmail(), n.getSujet(), n.getCorps());
                n.setStatut("ENVOYEE");
                n.setDateEnvoi(now);
                n.setDernierEssai(now);
                n.setTentatives((n.getTentatives() == null ? 0 : n.getTentatives()) + 1);
                n.setErreurMessage(null);
                repository.save(n);
                envoyees++;
            } catch (Exception e) {
                int tentatives = (n.getTentatives() == null ? 0 : n.getTentatives()) + 1;
                int max = n.getMaxTentatives() == null ? 3 : n.getMaxTentatives();
                n.setTentatives(tentatives);
                n.setDernierEssai(now);
                n.setErreurMessage(e.getMessage());
                if (tentatives >= max) {
                    n.setStatut("ECHEC");
                }
                repository.save(n);
                log.warn("Envoi notification {} echoue (tentative {}/{}) : {}",
                        n.getId(), tentatives, max, e.getMessage());
            }
        }
        return envoyees;
    }
}
