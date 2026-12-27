package bf.gov.dgsi.demat.service;

import bf.gov.dgsi.demat.organisation.Profil;
import bf.gov.dgsi.demat.utilisateur.AffectationService;
import bf.gov.dgsi.demat.dto.ProcedureOrganisationAdminDto.*;
import bf.gov.dgsi.demat.exception.RessourceIntrouvableException;
import bf.gov.dgsi.demat.organisation.Organisation;
import bf.gov.dgsi.demat.organisation.repo.OrganisationRepository;
import bf.gov.dgsi.demat.procedure.Procedure;
import bf.gov.dgsi.demat.procedure.repo.ProcedureRepository;
import bf.gov.dgsi.demat.service.HistoriqueService.AuteurInfo;
import bf.gov.dgsi.demat.utilisateur.Utilisateur;
import bf.gov.dgsi.demat.utilisateur.repo.UtilisateurRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Locale;

/**
 * Organisation et responsable d'une procédure (cas complet 0.3).
 * Endpoint isolé car ces champs ne concernent pas les versions : ils vivent sur la procédure.
 */
@Service
public class ProcedureOrganisationService {

    static final String ENTITE = "PROCEDURE";

    private final ProcedureRepository procedureRepository;
    private final OrganisationRepository organisationRepository;
    private final UtilisateurRepository utilisateurRepository;
    private final AuditService auditService;

    private final AffectationService affectations;

    public ProcedureOrganisationService(ProcedureRepository procedureRepository,
                                        OrganisationRepository organisationRepository,
                                        UtilisateurRepository utilisateurRepository,
                                        AuditService auditService,
            AffectationService affectations) {
        this.affectations = affectations;
        this.procedureRepository = procedureRepository;
        this.organisationRepository = organisationRepository;
        this.utilisateurRepository = utilisateurRepository;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public Vue consulter(String code) {
        return vue(trouver(code));
    }

    /** Remplace l'organisation et le responsable (les deux nullables : « non assigné »). */
    @Transactional
    public Vue remplacer(String code, Remplacement demande, AuteurInfo auteur) {
        if (demande == null) {
            throw new IllegalArgumentException("La demande est obligatoire.");
        }
        Procedure p = trouver(code);

        Organisation org = null;
        if (demande.organisationId() != null) {
            org = organisationRepository.findById(demande.organisationId()).orElse(null);
            if (org == null) {
                throw new RessourceIntrouvableException("Organisation introuvable.");
            }
        }
        Utilisateur resp = null;
        if (demande.responsableId() != null) {
            resp = utilisateurRepository.findById(demande.responsableId()).orElse(null);
            if (resp == null) {
                throw new RessourceIntrouvableException("Utilisateur introuvable.");
            }
            affectations.donnerSiAbsent(resp, org, Profil.RESPONSABLE_PROCEDURE, auteur);
        }

        // L'ancien manager garde son rôle : il se donne et se retire à part, même sans procédure.
        String ancien = AuditService.jsonObjet(
                "organisationId", p.getOrganisation() == null ? null : p.getOrganisation().getId().toString(),
                "responsableId", p.getResponsable() == null ? null : p.getResponsable().getId().toString());

        p.setOrganisation(org);
        p.setResponsable(resp);
        p.setDateModification(Instant.now());
        p.setModifiePar(auteur == null ? null : (auteur.nom() != null ? auteur.nom() : auteur.id()));
        Procedure enr = procedureRepository.save(p);

        String nouveau = AuditService.jsonObjet(
                "organisationId", org == null ? null : org.getId().toString(),
                "responsableId", resp == null ? null : resp.getId().toString());

        auditService.enregistrerSucces(ENTITE, enr.getId(), "ORGANISATION_RESPONSABLE", ancien, nouveau, auteur);
        return vue(enr);
    }

    // ------------------------------------------------------------------

    private Procedure trouver(String code) {
        String c = exigerTexte(code, "Le code de la procédure est obligatoire.").toUpperCase(Locale.ROOT);
        Procedure p = procedureRepository.findByCode(c);
        if (p == null) {
            throw new RessourceIntrouvableException("Procédure '" + c + "' introuvable.");
        }
        return p;
    }

    private static Vue vue(Procedure p) {
        Organisation o = p.getOrganisation();
        Utilisateur u = p.getResponsable();
        return new Vue(
                o == null ? null : o.getId(), o == null ? null : o.getNom(),
                u == null ? null : u.getId(), u == null ? null : u.getNom());
    }

    private static String exigerTexte(String valeur, String message) {
        if (valeur == null || valeur.isBlank()) {
            throw new IllegalArgumentException(message);
        }
        return valeur.trim();
    }
}
