package bf.gov.dgsi.demat.service;

public interface EmailSender {
    void envoyer(String destinataire, String sujet, String corps);
}
