package bf.gov.dgsi.demat.dto;

import java.time.Instant;
import java.util.UUID;

/** Un modèle de la liste d'une organisation, sans le contenu du fichier. */
public record ModeleDocumentDto(UUID id, String nom, String fichierNom, UUID organisationId, String organisationNom,
                                Instant dateCreation, long nombreProcedures,
                                boolean verrouille, String verrouillePar, Instant verrouilleLe,
                                int numeroVersion, Instant dateModification, String modifiePar) {

    /** Sans les informations d'édition : modèle tout juste créé, ou appels antérieurs à l'atelier. */
    public ModeleDocumentDto(UUID id, String nom, String fichierNom, UUID organisationId, String organisationNom,
                             Instant dateCreation, long nombreProcedures) {
        this(id, nom, fichierNom, organisationId, organisationNom, dateCreation, nombreProcedures,
                false, null, null, 1, dateCreation, null);
    }
}
