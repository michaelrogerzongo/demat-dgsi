package bf.gov.dgsi.demat.casier;

import org.springframework.test.context.ActiveProfiles;

import bf.gov.dgsi.demat.procedure.Champ;
import bf.gov.dgsi.demat.procedure.Operation;
import bf.gov.dgsi.demat.procedure.Procedure;
import bf.gov.dgsi.demat.procedure.ProcedureVersion;
import bf.gov.dgsi.demat.procedure.StatutVersion;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class CasierJudiciaireDataTest {

    @Autowired
    private EntityManager entityManager;

    @Test
    void procedureCasierJudiciaireExiste() {
        Procedure procedure = entityManager.createQuery(
                        "SELECT p FROM Procedure p WHERE p.code = :code", Procedure.class)
                .setParameter("code", "CASIER_JUD")
                .getSingleResult();

        assertThat(procedure).isNotNull();
        assertThat(procedure.getCode()).isEqualTo("CASIER_JUD");
        assertThat(procedure.getLibelle()).isEqualTo("Demande d'extrait de casier judiciaire");
        assertThat(procedure.getActive()).isTrue();
    }

    @Test
    void version1ExisteEtEstActive() {
        // Le nom est historique (session 2). Le test verifie que la version 1 de CASIER_JUD
        // existe avec ses metadonnees de seed V5, et qu'elle a bien ete publiee.
        // Le statut n'est plus asserte a EN_VIGUEUR : toute publication ulterieure
        // (v2 en session 17) fait passer v1 en REMPLACEE. L'invariant qui tient
        // dans le temps est double :
        //   1. v1 n'est pas BROUILLON (elle a bien ete publiee par V5 -> V8)
        //   2. exactement une version est EN_VIGUEUR pour cette procedure
        // Cela reste vrai que v1 soit EN_VIGUEUR (DB vierge) ou REMPLACEE (v2 publiee).
        Procedure procedure = entityManager.createQuery(
                        "SELECT p FROM Procedure p WHERE p.code = :code", Procedure.class)
                .setParameter("code", "CASIER_JUD")
                .getSingleResult();

        ProcedureVersion version = entityManager.createQuery(
                        "SELECT v FROM ProcedureVersion v WHERE v.procedure = :procedure AND v.versionNumero = 1", ProcedureVersion.class)
                .setParameter("procedure", procedure)
                .getSingleResult();

        assertThat(version).isNotNull();
        assertThat(version.getVersionNumero()).isEqualTo(1);
        assertThat(version.getLibelle()).isEqualTo("Version 1 - Procédure standard");
        assertThat(version.getDateDebutValidite()).isNotNull();
        assertThat(version.getStatut()).isNotEqualTo(StatutVersion.BROUILLON);

        Long versionsEnVigueur = entityManager.createQuery(
                        "SELECT COUNT(v) FROM ProcedureVersion v WHERE v.procedure = :procedure AND v.statut = :statut", Long.class)
                .setParameter("procedure", procedure)
                .setParameter("statut", StatutVersion.EN_VIGUEUR)
                .getSingleResult();
        assertThat(versionsEnVigueur).isEqualTo(1L);
    }

    @Test
    void sixOperationsPhases0a5ExistentDansLOrdre() {
        ProcedureVersion version = entityManager.createQuery(
                        "SELECT v FROM ProcedureVersion v JOIN v.procedure p WHERE p.code = :code AND v.versionNumero = 1", ProcedureVersion.class)
                .setParameter("code", "CASIER_JUD")
                .getSingleResult();

        List<Operation> operations = entityManager.createQuery(
                        "SELECT o FROM Operation o WHERE o.procedureVersion = :version ORDER BY o.ordre", Operation.class)
                .setParameter("version", version)
                .getResultList();

        assertThat(operations).hasSize(6);

        assertThat(operations.get(0).getCode()).isEqualTo("DEPOT");
        assertThat(operations.get(0).getLibelle()).isEqualTo("Dépôt de la demande");
        assertThat(operations.get(0).getOrdre()).isEqualTo(0);
        assertThat(operations.get(0).getTypeOperation()).isEqualTo("SAISIE");
        assertThat(operations.get(0).getEstObligatoire()).isTrue();

        assertThat(operations.get(1).getCode()).isEqualTo("VERIFICATION_PIECES");
        assertThat(operations.get(1).getLibelle()).isEqualTo("Vérification des pièces");
        assertThat(operations.get(1).getOrdre()).isEqualTo(1);
        assertThat(operations.get(1).getTypeOperation()).isEqualTo("VALIDATION");

        assertThat(operations.get(2).getCode()).isEqualTo("INSTRUCTION");
        assertThat(operations.get(2).getLibelle()).isEqualTo("Instruction du dossier");
        assertThat(operations.get(2).getOrdre()).isEqualTo(2);
        assertThat(operations.get(2).getTypeOperation()).isEqualTo("INSTRUCTION");

        assertThat(operations.get(3).getCode()).isEqualTo("VALIDATION");
        assertThat(operations.get(3).getLibelle()).isEqualTo("Validation de la décision");
        assertThat(operations.get(3).getOrdre()).isEqualTo(3);
        assertThat(operations.get(3).getTypeOperation()).isEqualTo("VALIDATION");

        assertThat(operations.get(4).getCode()).isEqualTo("DELIVRANCE");
        assertThat(operations.get(4).getLibelle()).isEqualTo("Délivrance de l'acte");
        assertThat(operations.get(4).getOrdre()).isEqualTo(4);
        assertThat(operations.get(4).getTypeOperation()).isEqualTo("DELIVRANCE");

        assertThat(operations.get(5).getCode()).isEqualTo("CLOTURE");
        assertThat(operations.get(5).getLibelle()).isEqualTo("Clôture du dossier");
        assertThat(operations.get(5).getOrdre()).isEqualTo(5);
        assertThat(operations.get(5).getTypeOperation()).isEqualTo("CLOTURE");
    }

    @Test
    void operationDepotA14ChampsRequisEtOptionnels() {
        Operation depot = entityManager.createQuery(
                        "SELECT o FROM Operation o WHERE o.code = :code AND o.procedureVersion.versionNumero = 1", Operation.class)
                .setParameter("code", "DEPOT")
                .getSingleResult();

        List<Champ> champs = entityManager.createQuery(
                        "SELECT c FROM Champ c WHERE c.operation = :operation ORDER BY c.ordre", Champ.class)
                .setParameter("operation", depot)
                .getResultList();

        assertThat(champs).hasSize(14);

        assertThat(champs.get(0).getCode()).isEqualTo("TYPE_DEMANDEUR");
        assertThat(champs.get(0).getTypeChamp()).isEqualTo(Champ.TypeChamp.LISTE);
        assertThat(champs.get(0).getEstObligatoire()).isTrue();
        assertThat(champs.get(0).getEstEnLigne()).isTrue();

        assertThat(champs.get(2).getCode()).isEqualTo("NOM");
        assertThat(champs.get(2).getEstObligatoire()).isTrue();
        assertThat(champs.get(2).getValidationRegex()).isNotNull();

        assertThat(champs.get(3).getCode()).isEqualTo("PRENOMS");
        assertThat(champs.get(3).getEstObligatoire()).isTrue();

        assertThat(champs.get(4).getCode()).isEqualTo("DATE_NAISSANCE");
        assertThat(champs.get(4).getTypeChamp()).isEqualTo(Champ.TypeChamp.DATE);
        assertThat(champs.get(4).getEstObligatoire()).isTrue();

        assertThat(champs.get(5).getCode()).isEqualTo("LIEU_NAISSANCE");
        assertThat(champs.get(5).getEstObligatoire()).isTrue();

        assertThat(champs.get(6).getCode()).isEqualTo("NATIONALITE");
        assertThat(champs.get(6).getTypeChamp()).isEqualTo(Champ.TypeChamp.LISTE);
        assertThat(champs.get(6).getEstObligatoire()).isTrue();

        assertThat(champs.get(7).getCode()).isEqualTo("NUM_PIECE_IDENTITE");
        assertThat(champs.get(7).getEstObligatoire()).isTrue();
        assertThat(champs.get(7).getValidationRegex()).isNotNull();

        assertThat(champs.get(8).getCode()).isEqualTo("TYPE_BULLETIN");
        assertThat(champs.get(8).getTypeChamp()).isEqualTo(Champ.TypeChamp.LISTE);
        assertThat(champs.get(8).getEstObligatoire()).isTrue();

        assertThat(champs.get(9).getCode()).isEqualTo("EMAIL");
        assertThat(champs.get(9).getTypeChamp()).isEqualTo(Champ.TypeChamp.EMAIL);
        assertThat(champs.get(9).getEstObligatoire()).isTrue();
        assertThat(champs.get(9).getValidationRegex()).isNotNull();

        assertThat(champs.get(12).getCode()).isEqualTo("PIECE_IDENTITE");
        assertThat(champs.get(12).getTypeChamp()).isEqualTo(Champ.TypeChamp.FICHIER);
        assertThat(champs.get(12).getEstObligatoire()).isTrue();
        assertThat(champs.get(12).getOptionsJson()).contains("image/jpeg", "image/png", "application/pdf");
    }

    @Test
    void operationVerificationPiecesA5ChampsAgent() {
        Operation verification = entityManager.createQuery(
                        "SELECT o FROM Operation o WHERE o.code = :code AND o.procedureVersion.versionNumero = 1", Operation.class)
                .setParameter("code", "VERIFICATION_PIECES")
                .getSingleResult();

        List<Champ> champs = entityManager.createQuery(
                        "SELECT c FROM Champ c WHERE c.operation = :operation ORDER BY c.ordre", Champ.class)
                .setParameter("operation", verification)
                .getResultList();

        assertThat(champs).hasSize(5);
        assertThat(champs).allMatch(c -> c.getEstEnLigne() == false);
        assertThat(champs).allMatch(c -> c.getEstVisible() == true);

        assertThat(champs.get(0).getCode()).isEqualTo("PIECES_COMPLETES");
        assertThat(champs.get(0).getTypeChamp()).isEqualTo(Champ.TypeChamp.BOOLEAN);
        assertThat(champs.get(0).getEstObligatoire()).isTrue();

        assertThat(champs.get(2).getCode()).isEqualTo("DATE_VERIFICATION");
        assertThat(champs.get(2).getTypeChamp()).isEqualTo(Champ.TypeChamp.DATE);
        assertThat(champs.get(2).getEstObligatoire()).isTrue();
    }

    @Test
    void operationInstructionA6ChampsAvecDecision() {
        Operation instruction = entityManager.createQuery(
                        "SELECT o FROM Operation o WHERE o.code = :code AND o.procedureVersion.versionNumero = 1", Operation.class)
                .setParameter("code", "INSTRUCTION")
                .getSingleResult();

        List<Champ> champs = entityManager.createQuery(
                        "SELECT c FROM Champ c WHERE c.operation = :operation ORDER BY c.ordre", Champ.class)
                .setParameter("operation", instruction)
                .getResultList();

        assertThat(champs).hasSize(6);

        assertThat(champs.get(0).getCode()).isEqualTo("RESULTAT_CONSULTATION");
        assertThat(champs.get(0).getTypeChamp()).isEqualTo(Champ.TypeChamp.LISTE);
        assertThat(champs.get(0).getOptionsJson()).contains("VIERGE", "AVEC_MENTIONS", "ERREUR_CONSULTATION");

        assertThat(champs.get(2).getCode()).isEqualTo("DECISION_INSTRUCTION");
        assertThat(champs.get(2).getTypeChamp()).isEqualTo(Champ.TypeChamp.LISTE);
        assertThat(champs.get(2).getOptionsJson()).contains("ACCORDER", "REFUSER", "AJOURNER");
        assertThat(champs.get(2).getEstObligatoire()).isTrue();

        assertThat(champs.get(3).getCode()).isEqualTo("MOTIF_REFUS");
        assertThat(champs.get(3).getEstObligatoire()).isFalse();
    }

    @Test
    void operationValidationA4ChampsHierarchiques() {
        Operation validation = entityManager.createQuery(
                        "SELECT o FROM Operation o WHERE o.code = :code AND o.procedureVersion.versionNumero = 1", Operation.class)
                .setParameter("code", "VALIDATION")
                .getSingleResult();

        List<Champ> champs = entityManager.createQuery(
                        "SELECT c FROM Champ c WHERE c.operation = :operation ORDER BY c.ordre", Champ.class)
                .setParameter("operation", validation)
                .getResultList();

        assertThat(champs).hasSize(4);

        assertThat(champs.get(0).getCode()).isEqualTo("VALIDATION_SUPERIEUR");
        assertThat(champs.get(0).getTypeChamp()).isEqualTo(Champ.TypeChamp.LISTE);
        assertThat(champs.get(0).getOptionsJson()).contains("APPROUVEE", "REJETEE", "RETOUR_INSTRUCTION");
        assertThat(champs.get(0).getEstObligatoire()).isTrue();
    }

    @Test
    void operationDelivranceA5ChampsAvecNumeroActe() {
        Operation delivrance = entityManager.createQuery(
                        "SELECT o FROM Operation o WHERE o.code = :code AND o.procedureVersion.versionNumero = 1", Operation.class)
                .setParameter("code", "DELIVRANCE")
                .getSingleResult();

        List<Champ> champs = entityManager.createQuery(
                        "SELECT c FROM Champ c WHERE c.operation = :operation ORDER BY c.ordre", Champ.class)
                .setParameter("operation", delivrance)
                .getResultList();

        assertThat(champs).hasSize(5);

        assertThat(champs.get(0).getCode()).isEqualTo("MODE_DELIVRANCE");
        assertThat(champs.get(0).getTypeChamp()).isEqualTo(Champ.TypeChamp.LISTE);
        assertThat(champs.get(0).getOptionsJson()).contains("MAIN_PROPRE", "COURRIER", "NUMERIQUE");

        assertThat(champs.get(1).getCode()).isEqualTo("NUMERO_ACTE");
        assertThat(champs.get(1).getValidationRegex()).isEqualTo("^CJ-[0-9]{4}-[0-9]{6}$");
        assertThat(champs.get(1).getEstObligatoire()).isTrue();
    }

    @Test
    void operationClotureA4Champs() {
        Operation cloture = entityManager.createQuery(
                        "SELECT o FROM Operation o WHERE o.code = :code AND o.procedureVersion.versionNumero = 1", Operation.class)
                .setParameter("code", "CLOTURE")
                .getSingleResult();

        List<Champ> champs = entityManager.createQuery(
                        "SELECT c FROM Champ c WHERE c.operation = :operation ORDER BY c.ordre", Champ.class)
                .setParameter("operation", cloture)
                .getResultList();

        assertThat(champs).hasSize(4);

        assertThat(champs.get(0).getCode()).isEqualTo("DATE_CLOTURE");
        assertThat(champs.get(0).getTypeChamp()).isEqualTo(Champ.TypeChamp.DATE);
        assertThat(champs.get(0).getEstObligatoire()).isTrue();

        assertThat(champs.get(3).getCode()).isEqualTo("NOTIFICATION_ENVOYEE");
        assertThat(champs.get(3).getTypeChamp()).isEqualTo(Champ.TypeChamp.BOOLEAN);
        assertThat(champs.get(3).getEstObligatoire()).isTrue();
    }

    @Test
    void totalChampsToutesOperations() {
        ProcedureVersion version = entityManager.createQuery(
                        "SELECT v FROM ProcedureVersion v JOIN v.procedure p WHERE p.code = :code AND v.versionNumero = 1", ProcedureVersion.class)
                .setParameter("code", "CASIER_JUD")
                .getSingleResult();

        List<Operation> operations = entityManager.createQuery(
                        "SELECT o FROM Operation o WHERE o.procedureVersion = :version", Operation.class)
                .setParameter("version", version)
                .getResultList();

        long totalChamps = operations.stream()
                .mapToLong(op -> entityManager.createQuery(
                                "SELECT COUNT(c) FROM Champ c WHERE c.operation = :operation", Long.class)
                        .setParameter("operation", op)
                        .getSingleResult())
                .sum();

        assertThat(totalChamps).isEqualTo(38);
    }
}
