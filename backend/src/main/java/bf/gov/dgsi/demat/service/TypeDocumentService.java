package bf.gov.dgsi.demat.service;

import bf.gov.dgsi.demat.document.TypeDocument;
import bf.gov.dgsi.demat.document.repo.TypeDocumentRepository;
import bf.gov.dgsi.demat.dto.ReferentielAdminDto.TypeDocumentCreation;
import bf.gov.dgsi.demat.dto.ReferentielAdminDto.TypeDocumentModification;
import bf.gov.dgsi.demat.dto.ReferentielAdminDto.TypeDocumentVue;
import bf.gov.dgsi.demat.exception.ConflitException;
import bf.gov.dgsi.demat.exception.RessourceIntrouvableException;
import bf.gov.dgsi.demat.procedure.repo.OperationDocumentExigeRepository;
import bf.gov.dgsi.demat.service.HistoriqueService.AuteurInfo;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

/**
 * Référentiel des types de documents (cas complet 0.2).
 * Formats autorisés stockés en base sous forme « pdf,jpg,png » ; exposés en List<String>.
 */
@Service
public class TypeDocumentService {

    static final String ENTITE = "TYPE_DOCUMENT";

    private final TypeDocumentRepository repository;
    private final AuditService auditService;
    private final OperationDocumentExigeRepository documentExigeRepository;

    public TypeDocumentService(TypeDocumentRepository repository, AuditService auditService,
                               OperationDocumentExigeRepository documentExigeRepository) {
        this.repository = repository;
        this.auditService = auditService;
        this.documentExigeRepository = documentExigeRepository;
    }

    // ------------------------------------------------------------------ lecture

    @Transactional(readOnly = true)
    public List<TypeDocumentVue> lister() {
        List<TypeDocumentVue> vues = new ArrayList<>();
        for (TypeDocument t : repository.findAllByOrderByNomAsc()) {
            vues.add(vue(t));
        }
        return vues;
    }

    @Transactional(readOnly = true)
    public TypeDocumentVue consulter(UUID id) {
        return vue(trouver(id));
    }

    // ------------------------------------------------------------------ écriture

    @Transactional
    public TypeDocumentVue creer(TypeDocumentCreation demande, AuteurInfo auteur) {
        if (demande == null) {
            throw new IllegalArgumentException("La demande est obligatoire.");
        }
        String nom = exigerTexte(demande.nom(), "Le nom est obligatoire.");
        if (repository.existsByNomIgnoreCase(nom)) {
            throw new ConflitException("Un type de document s'appelle déjà '" + nom + "'.");
        }
        String formats = joindreFormats(demande.formats());
        int taille = verifierTaille(demande.tailleMaxMo());

        TypeDocument t = new TypeDocument();
        t.setNom(nom);
        t.setFormatsAutorises(formats);
        t.setTailleMaxMo(taille);
        TypeDocument enr = repository.save(t);
        auditService.enregistrerSucces(ENTITE, enr.getId(), "CREATION", null,
                AuditService.jsonObjet("nom", nom, "formats", formats,
                        "tailleMaxMo", String.valueOf(taille)),
                auteur);
        return vue(enr);
    }

    @Transactional
    public TypeDocumentVue modifier(UUID id, TypeDocumentModification demande, AuteurInfo auteur) {
        if (demande == null) {
            throw new IllegalArgumentException("La demande est obligatoire.");
        }
        TypeDocument t = trouver(id);
        String ancienNom = t.getNom();
        String ancienFormats = t.getFormatsAutorises();
        Integer ancienneTaille = t.getTailleMaxMo();

        String nom = exigerTexte(demande.nom(), "Le nom est obligatoire.");
        TypeDocument autre = repository.findByNomIgnoreCase(nom).orElse(null);
        if (autre != null && !autre.getId().equals(t.getId())) {
            throw new ConflitException("Un type de document s'appelle déjà '" + nom + "'.");
        }
        String formats = joindreFormats(demande.formats());
        int taille = verifierTaille(demande.tailleMaxMo());

        t.setNom(nom);
        t.setFormatsAutorises(formats);
        t.setTailleMaxMo(taille);
        TypeDocument enr = repository.save(t);
        auditService.enregistrerSucces(ENTITE, enr.getId(), "MODIFICATION",
                AuditService.jsonObjet("nom", ancienNom, "formats", ancienFormats,
                        "tailleMaxMo", ancienneTaille == null ? null : String.valueOf(ancienneTaille)),
                AuditService.jsonObjet("nom", enr.getNom(), "formats", enr.getFormatsAutorises(),
                        "tailleMaxMo", String.valueOf(enr.getTailleMaxMo())),
                auteur);
        return vue(enr);
    }

    @Transactional
    public void supprimer(UUID id, AuteurInfo auteur) {
        TypeDocument t = trouver(id);
        if (documentExigeRepository.existsByTypeDocumentId(id)) {
            throw new ConflitException(
                    "Ce type de document est exigé par au moins une opération : "
                            + "retirez-le des opérations avant de le supprimer.");
        }
        repository.delete(t);
        auditService.enregistrerSucces(ENTITE, t.getId(), "SUPPRESSION",
                AuditService.jsonObjet("nom", t.getNom(), "formats", t.getFormatsAutorises(),
                        "tailleMaxMo", String.valueOf(t.getTailleMaxMo())),
                null, auteur);
    }

    // ------------------------------------------------------------------ outils

    private TypeDocument trouver(UUID id) {
        TypeDocument t = repository.findById(id).orElse(null);
        if (t == null) {
            throw new RessourceIntrouvableException("Type de document introuvable.");
        }
        return t;
    }

    private static TypeDocumentVue vue(TypeDocument t) {
        return new TypeDocumentVue(t.getId(), t.getNom(), splitFormats(t.getFormatsAutorises()),
                t.getTailleMaxMo() == null ? 0 : t.getTailleMaxMo());
    }

    private static String joindreFormats(List<String> formats) {
        if (formats == null || formats.isEmpty()) {
            throw new IllegalArgumentException("Au moins un format est obligatoire.");
        }
        List<String> propres = new ArrayList<>();
        for (String f : formats) {
            if (f == null || f.isBlank()) {
                continue;
            }
            String n = f.trim().toLowerCase(java.util.Locale.ROOT);
            if (!propres.contains(n)) {
                propres.add(n);
            }
        }
        if (propres.isEmpty()) {
            throw new IllegalArgumentException("Au moins un format non vide est obligatoire.");
        }
        return String.join(",", propres);
    }

    private static List<String> splitFormats(String valeur) {
        if (valeur == null || valeur.isBlank()) {
            return List.of();
        }
        return Arrays.stream(valeur.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .toList();
    }

    private static int verifierTaille(Integer taille) {
        if (taille == null || taille < 1 || taille > 100) {
            throw new IllegalArgumentException("La taille maximale doit être comprise entre 1 et 100 Mo.");
        }
        return taille;
    }

    private static String exigerTexte(String valeur, String message) {
        if (valeur == null || valeur.isBlank()) {
            throw new IllegalArgumentException(message);
        }
        return valeur.trim();
    }
}
