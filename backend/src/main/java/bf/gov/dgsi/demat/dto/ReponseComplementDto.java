package bf.gov.dgsi.demat.dto;

import jakarta.validation.constraints.NotBlank;

public class ReponseComplementDto {

    @NotBlank(message = "Le code de suivi est obligatoire.")
    private String codeSuivi;

    private String commentaire;

    public String getCodeSuivi() { return codeSuivi; }
    public void setCodeSuivi(String codeSuivi) { this.codeSuivi = codeSuivi; }

    public String getCommentaire() { return commentaire; }
    public void setCommentaire(String commentaire) { this.commentaire = commentaire; }
}
