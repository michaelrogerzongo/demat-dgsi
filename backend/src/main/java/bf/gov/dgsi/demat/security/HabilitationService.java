package bf.gov.dgsi.demat.security;

import bf.gov.dgsi.demat.dossier.Dossier;
import bf.gov.dgsi.demat.dossier.StatutDossier;
import bf.gov.dgsi.demat.organisation.Organisation;
import bf.gov.dgsi.demat.organisation.Profil;
import bf.gov.dgsi.demat.procedure.Operation;
import bf.gov.dgsi.demat.procedure.Procedure;
import bf.gov.dgsi.demat.procedure.repo.OperationIntervenantRepository;
import bf.gov.dgsi.demat.utilisateur.Affectation;
import bf.gov.dgsi.demat.utilisateur.Utilisateur;
import bf.gov.dgsi.demat.utilisateur.repo.AffectationRepository;
import bf.gov.dgsi.demat.utilisateur.repo.UtilisateurRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Point unique de contrôle des droits métier.
 *
 * Keycloak dit qui est l'utilisateur ; les profils (affectations) et les désignations
 * disent ce qu'il peut faire et où :
 * - INTERVENANT : traite les opérations où il est désigné ;
 * - RESPONSABLE_PROCEDURE : délivre et annule les actes des procédures dont il est responsable.
 *
 * Quand la procédure est rattachée à une organisation, le profil doit être actif dans cette
 * organisation ou dans l'une de ses organisations parentes. Sans rattachement, la
 * désignation suffit. Les rôles ADMIN et SUPER_ADMIN ne donnent aucun passe-droit ici.
 */
@Service
@Transactional(readOnly = true)
public class HabilitationService {

    private final UtilisateurRepository utilisateurRepository;
    private final AffectationRepository affectationRepository;
    private final OperationIntervenantRepository intervenantRepository;

    public HabilitationService(UtilisateurRepository utilisateurRepository,
                               AffectationRepository affectationRepository,
                               OperationIntervenantRepository intervenantRepository) {
        this.utilisateurRepository = utilisateurRepository;
        this.affectationRepository = affectationRepository;
        this.intervenantRepository = intervenantRepository;
    }

    /** L'agent doit être désigné sur l'opération, avec un profil INTERVENANT actif. */
    public void exigerIntervenant(Dossier dossier, Operation operation, String agentId) {
        if (!estIntervenant(dossier, operation, agentId)) {
            throw new HabilitationException(
                    "Vous n'êtes pas intervenant habilité sur cette étape du dossier.");
        }
    }

    /** L'agent doit être le responsable de la procédure, avec le profil correspondant actif. */
    public void exigerResponsable(Dossier dossier, String agentId) {
        Procedure procedure = procedure(dossier);
        if (procedure == null || procedure.getResponsable() == null) {
            throw new HabilitationException(
                    "Aucun responsable n'est désigné pour cette procédure : action impossible.");
        }
        if (!estResponsable(dossier, agentId)) {
            throw new HabilitationException(
                    "Cette action est réservée au responsable de la procédure.");
        }
    }

    /**
     * Écriture sur un dossier (champs, documents, observations) : l'usager propriétaire,
     * l'intervenant de l'étape en cours ou le responsable de la procédure.
     * Avant le dépôt, aucune étape n'est ouverte : seul l'accès au dossier est exigé (en amont).
     */
    public void exigerEcriture(Dossier dossier, String utilisateurId) {
        if (utilisateurId != null && utilisateurId.equals(dossier.getUsagerId())) return;
        Operation courante = dossier.getOperationCourante();
        if (courante == null) return;
        if (estIntervenant(dossier, courante, utilisateurId) || estResponsable(dossier, utilisateurId)) return;
        throw new HabilitationException("Vous n'êtes pas habilité à modifier ce dossier.");
    }

    /**
     * L'usager ne modifie sa demande qu'avant le dépôt ou quand un complément lui est demandé.
     * Le reste du temps, l'agent doit instruire un dossier qui ne change pas sous ses yeux.
     */
    public void exigerCorrectionOuverte(Dossier dossier, String utilisateurId) {
        if (agitCommeUsager(dossier, utilisateurId)
                && dossier.getStatut() != StatutDossier.BROUILLON
                && dossier.getStatut() != StatutDossier.EN_ATTENTE_COMPLEMENT) {
            throw new HabilitationException(
                    "Votre demande n'est plus modifiable, sauf si un complément vous est demandé.");
        }
    }

    /** L'usager ne remplit que l'étape de saisie : les autres champs appartiennent aux agents. */
    public void exigerChampsUsager(Dossier dossier, Operation operation, String utilisateurId) {
        if (agitCommeUsager(dossier, utilisateurId) && !"SAISIE".equals(operation.getTypeOperation())) {
            throw new HabilitationException("Ces informations sont remplies par l'administration.");
        }
    }

    private boolean agitCommeUsager(Dossier dossier, String utilisateurId) {
        return utilisateurId != null && utilisateurId.equals(dossier.getUsagerId())
                && !estIntervenant(dossier, dossier.getOperationCourante(), utilisateurId);
    }

    /** Ce que l'utilisateur peut faire sur le dossier, pour adapter l'écran. */
    public record Droits(boolean traiter, boolean delivrer, boolean documentPrevu, boolean modelePret) { }

    public Droits droits(Dossier dossier, String utilisateurId) {
        return new Droits(
                estIntervenant(dossier, dossier.getOperationCourante(), utilisateurId),
                estResponsable(dossier, utilisateurId),
                documentPrevu(dossier),
                modelePret(dossier));
    }

    public static boolean documentPrevu(Dossier dossier) {
        Procedure procedure = procedure(dossier);
        return procedure != null && !Boolean.FALSE.equals(procedure.getActeDelivre());
    }

    /** Un modèle Word est choisi, ou un texte est écrit : l'acte peut être rempli sans intervention. */
    public static boolean modelePret(Dossier dossier) {
        Procedure p = procedure(dossier);
        return p != null && (p.getModeleDocumentId() != null || (p.getActeTexte() != null && !p.getActeTexte().isBlank()));
    }

    /** Le manager de la procédure et les agents affectés à l'une de ses opérations, une fois le dossier déposé. */
    public boolean peutLire(Dossier dossier, String agentId) {
        if (dossier.getStatut() == StatutDossier.BROUILLON) return false;
        if (estResponsable(dossier, agentId)) return true;
        UUID id = actif(agentId);
        return id != null && dossier.getProcedureVersion() != null
                && intervenantRepository.existsByOperationProcedureVersionIdAndUtilisateurId(
                        dossier.getProcedureVersion().getId(), id)
                && aProfil(id, organisation(dossier), Profil.INTERVENANT);
    }

    public boolean possedeProfil(UUID utilisateurId, Organisation organisation, String codeProfil) {
        return aProfil(utilisateurId, organisation, codeProfil);
    }

    // ------------------------------------------------------------------

    private boolean estIntervenant(Dossier dossier, Operation operation, String agentId) {
        UUID id = actif(agentId);
        return id != null && operation != null
                && intervenantRepository.existsByOperationIdAndUtilisateurId(operation.getId(), id)
                && aProfil(id, organisation(dossier), Profil.INTERVENANT);
    }

    private boolean estResponsable(Dossier dossier, String agentId) {
        UUID id = actif(agentId);
        Procedure procedure = procedure(dossier);
        return id != null && procedure != null && procedure.getResponsable() != null
                && id.equals(procedure.getResponsable().getId())
                && aProfil(id, procedure.getOrganisation(), Profil.RESPONSABLE_PROCEDURE);
    }

    private boolean aProfil(UUID utilisateurId, Organisation organisation, String codeProfil) {
        if (organisation == null) return true;
        Set<UUID> perimetre = new HashSet<>();
        // L'ajout échoue si l'organisation a déjà été vue : protège d'un cycle de parents.
        for (Organisation o = organisation; o != null && perimetre.add(o.getId()); o = o.getParent()) { }
        List<Affectation> affectations =
                affectationRepository.findByUtilisateurIdAndActiveTrue(utilisateurId);
        return affectations.stream().anyMatch(a ->
                codeProfil.equals(a.getProfil().getCode())
                        && perimetre.contains(a.getOrganisation().getId()));
    }

    private UUID actif(String utilisateurId) {
        if (utilisateurId == null) return null;
        UUID id;
        try {
            id = UUID.fromString(utilisateurId);
        } catch (IllegalArgumentException e) {
            return null;
        }
        return utilisateurRepository.findById(id)
                .filter(u -> Boolean.TRUE.equals(u.getActif()))
                .map(Utilisateur::getId)
                .orElse(null);
    }

    private static Procedure procedure(Dossier dossier) {
        return dossier.getProcedureVersion() == null ? null : dossier.getProcedureVersion().getProcedure();
    }

    private static Organisation organisation(Dossier dossier) {
        Procedure procedure = procedure(dossier);
        return procedure == null ? null : procedure.getOrganisation();
    }
}
