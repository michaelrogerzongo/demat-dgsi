package bf.gov.dgsi.demat.service;

import bf.gov.dgsi.demat.dto.ReferentielAdminDto.RegleEscaladeCreation;
import bf.gov.dgsi.demat.dto.ReferentielAdminDto.RegleEscaladeModification;
import bf.gov.dgsi.demat.dto.ReferentielAdminDto.RegleEscaladeVue;
import bf.gov.dgsi.demat.exception.ConflitException;
import bf.gov.dgsi.demat.exception.RessourceIntrouvableException;
import bf.gov.dgsi.demat.procedure.RegleEscalade;
import bf.gov.dgsi.demat.procedure.RegleEscalade.ActionEscalade;
import bf.gov.dgsi.demat.procedure.RegleEscalade.DestinataireEscalade;
import bf.gov.dgsi.demat.procedure.repo.OperationRepository;
import bf.gov.dgsi.demat.procedure.repo.RegleEscaladeRepository;
import bf.gov.dgsi.demat.service.HistoriqueService.AuteurInfo;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/**
 * Référentiel des règles d'escalade (cas complet 0.2).
 * Une règle référencée par au moins une opération (operations.regle_escalade_id)
 * ne peut pas être supprimée — la contrainte FK l'empêcherait de toute façon,
 * mais on renvoie 409 avec un message clair plutôt qu'une erreur SQL.
 */
@Service
public class RegleEscaladeService {

    static final String ENTITE = "REGLE_ESCALADE";

    private final RegleEscaladeRepository repository;
    private final OperationRepository operationRepository;
    private final AuditService auditService;

    public RegleEscaladeService(RegleEscaladeRepository repository,
                                OperationRepository operationRepository,
                                AuditService auditService) {
        this.repository = repository;
        this.operationRepository = operationRepository;
        this.auditService = auditService;
    }

    // ------------------------------------------------------------------ lecture

    @Transactional(readOnly = true)
    public List<RegleEscaladeVue> lister() {
        List<RegleEscaladeVue> vues = new ArrayList<>();
        for (RegleEscalade r : repository.findAllByOrderByNomAsc()) {
            vues.add(vue(r));
        }
        return vues;
    }

    @Transactional(readOnly = true)
    public RegleEscaladeVue consulter(UUID id) {
        return vue(trouver(id));
    }

    // ------------------------------------------------------------------ écriture

    @Transactional
    public RegleEscaladeVue creer(RegleEscaladeCreation demande, AuteurInfo auteur) {
        if (demande == null) {
            throw new IllegalArgumentException("La demande est obligatoire.");
        }
        String nom = exigerTexte(demande.nom(), "Le nom est obligatoire.");
        if (repository.existsByNomIgnoreCase(nom)) {
            throw new ConflitException("Une règle d'escalade s'appelle déjà '" + nom + "'.");
        }
        ActionEscalade action = parserAction(demande.action());
        DestinataireEscalade dest = parserDestinataire(demande.destinataire());
        int delai = verifierDelai(demande.delaiDeclenchementJours());

        RegleEscalade r = new RegleEscalade();
        r.setNom(nom);
        r.setDelaiDeclenchementJours(delai);
        r.setAction(action);
        r.setDestinataire(dest);
        r.setActive(true);
        RegleEscalade enr = repository.save(r);
        auditService.enregistrerSucces(ENTITE, enr.getId(), "CREATION", null,
                AuditService.jsonObjet("nom", nom, "delaiJours", String.valueOf(delai),
                        "action", action.name(), "destinataire", dest.name()),
                auteur);
        return vue(enr);
    }

    @Transactional
    public RegleEscaladeVue modifier(UUID id, RegleEscaladeModification demande, AuteurInfo auteur) {
        if (demande == null) {
            throw new IllegalArgumentException("La demande est obligatoire.");
        }
        RegleEscalade r = trouver(id);
        String ancienNom = r.getNom();
        Integer ancienDelai = r.getDelaiDeclenchementJours();
        ActionEscalade ancienneAction = r.getAction();
        DestinataireEscalade ancienDest = r.getDestinataire();
        Boolean ancienActive = r.getActive();

        String nom = exigerTexte(demande.nom(), "Le nom est obligatoire.");
        RegleEscalade autre = repository.findByNomIgnoreCase(nom).orElse(null);
        if (autre != null && !autre.getId().equals(r.getId())) {
            throw new ConflitException("Une règle d'escalade s'appelle déjà '" + nom + "'.");
        }
        ActionEscalade action = parserAction(demande.action());
        DestinataireEscalade dest = parserDestinataire(demande.destinataire());
        int delai = verifierDelai(demande.delaiDeclenchementJours());

        r.setNom(nom);
        r.setDelaiDeclenchementJours(delai);
        r.setAction(action);
        r.setDestinataire(dest);
        if (demande.active() != null) {
            r.setActive(demande.active());
        }
        RegleEscalade enr = repository.save(r);
        auditService.enregistrerSucces(ENTITE, enr.getId(), "MODIFICATION",
                AuditService.jsonObjet("nom", ancienNom, "delaiJours",
                        ancienDelai == null ? null : String.valueOf(ancienDelai),
                        "action", ancienneAction == null ? null : ancienneAction.name(),
                        "destinataire", ancienDest == null ? null : ancienDest.name(),
                        "active", String.valueOf(ancienActive)),
                AuditService.jsonObjet("nom", enr.getNom(), "delaiJours",
                        String.valueOf(enr.getDelaiDeclenchementJours()),
                        "action", enr.getAction().name(),
                        "destinataire", enr.getDestinataire().name(),
                        "active", String.valueOf(enr.getActive())),
                auteur);
        return vue(enr);
    }

    @Transactional
    public void supprimer(UUID id, AuteurInfo auteur) {
        RegleEscalade r = trouver(id);
        if (operationRepository.existsByRegleEscaladeId(id)) {
            throw new ConflitException(
                    "Cette règle est utilisée par au moins une opération : désactivez-la plutôt que de la supprimer.");
        }
        repository.delete(r);
        auditService.enregistrerSucces(ENTITE, r.getId(), "SUPPRESSION",
                AuditService.jsonObjet("nom", r.getNom(),
                        "delaiJours", String.valueOf(r.getDelaiDeclenchementJours()),
                        "action", r.getAction().name(),
                        "destinataire", r.getDestinataire().name()),
                null, auteur);
    }

    // ------------------------------------------------------------------ outils

    private RegleEscalade trouver(UUID id) {
        RegleEscalade r = repository.findById(id).orElse(null);
        if (r == null) {
            throw new RessourceIntrouvableException("Règle d'escalade introuvable.");
        }
        return r;
    }

    private static RegleEscaladeVue vue(RegleEscalade r) {
        return new RegleEscaladeVue(r.getId(), r.getNom(), r.getDelaiDeclenchementJours(),
                r.getAction() == null ? null : r.getAction().name(),
                r.getDestinataire() == null ? null : r.getDestinataire().name(),
                !Boolean.FALSE.equals(r.getActive()));
    }

    private static ActionEscalade parserAction(String valeur) {
        String v = exigerTexte(valeur, "L'action est obligatoire.").toUpperCase(Locale.ROOT);
        try {
            return ActionEscalade.valueOf(v);
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("Action inconnue : " + valeur + ".");
        }
    }

    private static DestinataireEscalade parserDestinataire(String valeur) {
        String v = exigerTexte(valeur, "Le destinataire est obligatoire.").toUpperCase(Locale.ROOT);
        try {
            return DestinataireEscalade.valueOf(v);
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("Destinataire inconnu : " + valeur + ".");
        }
    }

    private static int verifierDelai(Integer delai) {
        if (delai == null || delai < 1 || delai > 365) {
            throw new IllegalArgumentException("Le délai doit être compris entre 1 et 365 jours.");
        }
        return delai;
    }

    private static String exigerTexte(String valeur, String message) {
        if (valeur == null || valeur.isBlank()) {
            throw new IllegalArgumentException(message);
        }
        return valeur.trim();
    }
}
