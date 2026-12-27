package bf.gov.dgsi.demat.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.UUID;

/**
 * Demande de transition d'état d'un dossier.
 *
 * L'auteur de la transition n'est JAMAIS fourni par le client :
 * il est lu dans le jeton JWT (côté contrôleur) et passé au service.
 */
public class TransitionEtatDto {

    @NotNull
    private UUID dossierId;

    /** Valeur textuelle d'un des 7 statuts : SOUMIS, EN_COURS, EN_ATTENTE_COMPLEMENT, ACCEPTE, REFUSE, ANNULE. */
    @NotBlank
    @Size(max = 30)
    private String nouveauStatut;

    @Size(max = 1000)
    private String commentaire;

    public UUID getDossierId() { return dossierId; }
    public void setDossierId(UUID dossierId) { this.dossierId = dossierId; }

    public String getNouveauStatut() { return nouveauStatut; }
    public void setNouveauStatut(String nouveauStatut) { this.nouveauStatut = nouveauStatut; }

    public String getCommentaire() { return commentaire; }
    public void setCommentaire(String commentaire) { this.commentaire = commentaire; }
}
