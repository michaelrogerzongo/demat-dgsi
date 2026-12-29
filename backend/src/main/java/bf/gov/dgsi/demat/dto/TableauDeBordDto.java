package bf.gov.dgsi.demat.dto;

import java.time.LocalDate;
import java.util.List;

/**
 * Les chiffres du tableau de bord. Chaque bloc est absent (null) quand la personne n'a pas le rôle correspondant.
 */
public record TableauDeBordDto(Plateforme plateforme, Pilotage pilotage, long traitesCeMois,
                               List<Jour> traitesParJour) {

    /** Toute la plateforme : super administrateur seulement. */
    public record Plateforme(long organisations, long utilisateurs, long proceduresPubliees, long dossiers,
                             long agentsSansRole, List<ProcedureRef> sansOrganisation, List<ProcedureRef> sansManager,
                             Compteurs etats, List<Jour> depots) { }

    /** Les procédures administrées ou pilotées. Étapes et agents : seulement celles dont la personne est manager. */
    public record Pilotage(Compteurs total, List<LigneProcedure> procedures,
                           List<LigneEtape> etapes, List<LigneAgent> agents, List<Jour> depots) { }

    /** Un point des graphiques sur 30 jours. Les jours sans dossier sont présents, à zéro. */
    public record Jour(LocalDate date, long nombre) { }

    /** Dossiers déposés, hors brouillons et annulés. Les dossiers en retard sont aussi comptés dans « en cours ». */
    public record Compteurs(long enCours, long enRetard, long acceptes, long refuses) { }

    public record ProcedureRef(String code, String libelle) { }

    public record LigneProcedure(String code, String libelle, Compteurs dossiers) { }

    public record LigneEtape(String procedureLibelle, String operationLibelle, long enAttente, long enRetard,
                             long joursPlusAncien) { }

    public record LigneAgent(String nom, long enCharge, long enRetard) { }
}
