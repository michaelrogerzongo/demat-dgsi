package bf.gov.dgsi.demat.dto;

import bf.gov.dgsi.demat.dossier.StatutDossier;
import java.time.Instant;

public class DossierSuiviPublicDto {

    private String reference;
    private StatutDossier statut;
    private Instant dateDepot;
    private Instant dateDerniereModification;
    private String agentInstructeurNom;
    private String derniereDecision;
    private String dernierCommentaire;
    private Instant dateDerniereDecision;
    /** Faux : seul le numéro a été donné, le détail n'est pas communiqué. */
    private boolean codeVerifie;

    public boolean isCodeVerifie() { return codeVerifie; }
    public void setCodeVerifie(boolean v) { this.codeVerifie = v; }
    public String getReference() { return reference; }
    public void setReference(String reference) { this.reference = reference; }
    public StatutDossier getStatut() { return statut; }
    public void setStatut(StatutDossier statut) { this.statut = statut; }
    public Instant getDateDepot() { return dateDepot; }
    public void setDateDepot(Instant dateDepot) { this.dateDepot = dateDepot; }
    public Instant getDateDerniereModification() { return dateDerniereModification; }
    public void setDateDerniereModification(Instant v) { this.dateDerniereModification = v; }
    public String getAgentInstructeurNom() { return agentInstructeurNom; }
    public void setAgentInstructeurNom(String v) { this.agentInstructeurNom = v; }
    public String getDerniereDecision() { return derniereDecision; }
    public void setDerniereDecision(String v) { this.derniereDecision = v; }
    public String getDernierCommentaire() { return dernierCommentaire; }
    public void setDernierCommentaire(String v) { this.dernierCommentaire = v; }
    public Instant getDateDerniereDecision() { return dateDerniereDecision; }
    public void setDateDerniereDecision(Instant v) { this.dateDerniereDecision = v; }
}
