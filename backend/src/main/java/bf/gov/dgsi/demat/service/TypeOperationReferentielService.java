package bf.gov.dgsi.demat.service;

import bf.gov.dgsi.demat.dto.ReferentielAdminDto.TypeOperationCreation;
import bf.gov.dgsi.demat.dto.ReferentielAdminDto.TypeOperationModification;
import bf.gov.dgsi.demat.dto.ReferentielAdminDto.TypeOperationVue;
import bf.gov.dgsi.demat.exception.ConflitException;
import bf.gov.dgsi.demat.exception.RessourceIntrouvableException;
import bf.gov.dgsi.demat.procedure.TypeOperationReferentiel;
import bf.gov.dgsi.demat.procedure.repo.TypeOperationReferentielRepository;
import bf.gov.dgsi.demat.service.HistoriqueService.AuteurInfo;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/**
 * Référentiel des types d'opérations (cas complet 0.2).
 * Le code est la clé primaire (naturelle, immuable après création).
 * Pas de suppression : on désactive un type via le champ active.
 */
@Service
public class TypeOperationReferentielService {

    static final String ENTITE = "TYPE_OPERATION";

    private final TypeOperationReferentielRepository repository;
    private final AuditService auditService;

    public TypeOperationReferentielService(TypeOperationReferentielRepository repository,
                                           AuditService auditService) {
        this.repository = repository;
        this.auditService = auditService;
    }

    // ------------------------------------------------------------------ lecture

    @Transactional(readOnly = true)
    public List<TypeOperationVue> lister() {
        List<TypeOperationVue> vues = new ArrayList<>();
        for (TypeOperationReferentiel t : repository.findAllByOrderByNomAsc()) {
            vues.add(vue(t));
        }
        return vues;
    }

    @Transactional(readOnly = true)
    public TypeOperationVue consulter(String code) {
        return vue(trouver(code));
    }

    // ------------------------------------------------------------------ écriture

    @Transactional
    public TypeOperationVue creer(TypeOperationCreation demande, AuteurInfo auteur) {
        if (demande == null) {
            throw new IllegalArgumentException("La demande est obligatoire.");
        }
        String code = normaliser(demande.code());
        if (repository.existsById(code)) {
            throw new ConflitException("Un type d'opération avec le code '" + code + "' existe déjà.");
        }
        String nom = exigerTexte(demande.nom(), "Le nom est obligatoire.");
        if (repository.existsByNomIgnoreCase(nom)) {
            throw new ConflitException("Un type d'opération s'appelle déjà '" + nom + "'.");
        }
        TypeOperationReferentiel t = new TypeOperationReferentiel(code, nom);
        t.setActif(true);
        TypeOperationReferentiel enr = repository.save(t);
        auditService.enregistrerSucces(ENTITE, idAudit(code), "CREATION", null,
                AuditService.jsonObjet("code", code, "nom", nom, "actif", "true"),
                auteur);
        return vue(enr);
    }

    @Transactional
    public TypeOperationVue modifier(String code, TypeOperationModification demande, AuteurInfo auteur) {
        if (demande == null) {
            throw new IllegalArgumentException("La demande est obligatoire.");
        }
        TypeOperationReferentiel t = trouver(code);
        String ancienNom = t.getNom();
        Boolean ancienActif = t.getActif();
        String nom = exigerTexte(demande.nom(), "Le nom est obligatoire.");

        TypeOperationReferentiel autre = repository.findByNomIgnoreCase(nom).orElse(null);
        if (autre != null && !autre.getCode().equals(t.getCode())) {
            throw new ConflitException("Un type d'opération s'appelle déjà '" + nom + "'.");
        }
        t.setNom(nom);
        if (demande.active() != null) {
            t.setActif(demande.active());
        }
        TypeOperationReferentiel enr = repository.save(t);
        auditService.enregistrerSucces(ENTITE, idAudit(t.getCode()), "MODIFICATION",
                AuditService.jsonObjet("nom", ancienNom, "actif", String.valueOf(ancienActif)),
                AuditService.jsonObjet("nom", enr.getNom(), "actif", String.valueOf(enr.getActif())),
                auteur);
        return vue(enr);
    }

    // ------------------------------------------------------------------ outils

    private TypeOperationReferentiel trouver(String code) {
        String c = normaliser(code);
        TypeOperationReferentiel t = repository.findById(c).orElse(null);
        if (t == null) {
            throw new RessourceIntrouvableException("Type d'opération '" + c + "' introuvable.");
        }
        return t;
    }

    private static TypeOperationVue vue(TypeOperationReferentiel t) {
        return new TypeOperationVue(t.getCode(), t.getNom(), !Boolean.FALSE.equals(t.getActif()));
    }

    private static String normaliser(String code) {
        return exigerTexte(code, "Le code est obligatoire.").toUpperCase(Locale.ROOT);
    }

    private static String exigerTexte(String valeur, String message) {
        if (valeur == null || valeur.isBlank()) {
            throw new IllegalArgumentException(message);
        }
        return valeur.trim();
    }

    /** L'entité a une clé String (code) ; on dérive un UUID déterministe pour l'audit. */
    private static UUID idAudit(String code) {
        return UUID.nameUUIDFromBytes((ENTITE + ":" + code).getBytes(StandardCharsets.UTF_8));
    }
}
