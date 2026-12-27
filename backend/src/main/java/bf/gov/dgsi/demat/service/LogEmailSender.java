package bf.gov.dgsi.demat.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class LogEmailSender implements EmailSender {

    private static final Logger log = LoggerFactory.getLogger(LogEmailSender.class);

    @Override
    public void envoyer(String destinataire, String sujet, String corps) {
        log.info("EMAIL (log-only) -> to={} | subject='{}' | body='{}'",
                destinataire, sujet, corps);
    }
}
