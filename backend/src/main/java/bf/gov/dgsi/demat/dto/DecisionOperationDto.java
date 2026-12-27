package bf.gov.dgsi.demat.dto;

import bf.gov.dgsi.demat.dossier.DecisionOperation;
import jakarta.validation.constraints.NotNull;

public class DecisionOperationDto {

    @NotNull(message = "Le numéro de révision est obligatoire.")
    private Long revision;

    @NotNull(message = "La décision est obligatoire.")
    private DecisionOperation decision;

    private String commentaire;

    public Long getRevision() { return revision; }
    public void setRevision(Long revision) { this.revision = revision; }

    public DecisionOperation getDecision() { return decision; }
    public void setDecision(DecisionOperation decision) { this.decision = decision; }

    public String getCommentaire() { return commentaire; }
    public void setCommentaire(String commentaire) { this.commentaire = commentaire; }
}
