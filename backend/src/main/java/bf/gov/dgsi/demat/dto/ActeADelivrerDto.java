package bf.gov.dgsi.demat.dto;

import java.time.Instant;

/** Un dossier accepté dont l'acte n'est pas encore délivré. */
public record ActeADelivrerDto(String dossierReference, String usagerNom, String procedureLibelle, Instant accepteLe) {
}
