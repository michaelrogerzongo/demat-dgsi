package bf.gov.dgsi.demat.service;

import bf.gov.dgsi.demat.dossier.repo.DossierVersionUsageRepository;
import bf.gov.dgsi.demat.dto.ContenuVersionAdminDto.*;
import bf.gov.dgsi.demat.exception.ConflitException;
import bf.gov.dgsi.demat.exception.RessourceIntrouvableException;
import bf.gov.dgsi.demat.procedure.Champ;
import bf.gov.dgsi.demat.procedure.Operation;
import bf.gov.dgsi.demat.procedure.OperationIntervenant;
import bf.gov.dgsi.demat.procedure.OperationDocumentExige;
import bf.gov.dgsi.demat.procedure.Procedure;
import bf.gov.dgsi.demat.procedure.ProcedureVersion;
import bf.gov.dgsi.demat.procedure.StatutVersion;
import bf.gov.dgsi.demat.procedure.TypeOperationReferentiel;
import bf.gov.dgsi.demat.procedure.Validation;
import bf.gov.dgsi.demat.procedure.repo.ChampRepository;
import bf.gov.dgsi.demat.procedure.repo.OperationRepository;
import bf.gov.dgsi.demat.procedure.repo.OperationIntervenantRepository;
import bf.gov.dgsi.demat.procedure.repo.OperationDocumentExigeRepository;
import bf.gov.dgsi.demat.procedure.repo.ProcedureRepository;
import bf.gov.dgsi.demat.procedure.repo.ProcedureVersionRepository;
import bf.gov.dgsi.demat.procedure.RegleEscalade;
import bf.gov.dgsi.demat.procedure.repo.RegleEscaladeRepository;
import bf.gov.dgsi.demat.procedure.repo.TypeOperationReferentielRepository;
import bf.gov.dgsi.demat.service.HistoriqueService.AuteurInfo;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;
import java.util.stream.Collectors;

/**
 * Éditeur de version : création, modification, ordre et suppression des opérations et des champs.
 *
 * Règle de verrouillage : seul le contenu d'une version en BROUILLON, utilisée par aucun dossier,
 * se modifie. Une version publiée est figée : on crée une nouvelle version pour la changer.
 *
 * Depuis la Phase 2a, le type d'opération est un code de référentiel (table types_operations)
 * et non plus une énumération figée. La validation se fait désormais par consultation du repository.
 */
@Service
public class ContenuVersionAdminService {

    private static final String CACHES_OPERATIONS = "operationsByVersion";
    private static final String CACHES_CHAMPS = "champsByOperation";

    private final ProcedureRepository procedureRepository;
    private final ProcedureVersionRepository versionRepository;
    private final OperationRepository operationRepository;
    private final ChampRepository champRepository;
    private final DossierVersionUsageRepository usageRepository;
    private final AuditService auditService;
    private final TypeOperationReferentielRepository typeOperationReferentielRepository;
    private final RegleEscaladeRepository regleEscaladeRepository;
    private final OperationIntervenantRepository intervenantRepository;
    private final OperationDocumentExigeRepository documentExigeRepository;

    public ContenuVersionAdminService(ProcedureRepository procedureRepository,
                                      ProcedureVersionRepository versionRepository,
                                      OperationRepository operationRepository,
                                      ChampRepository champRepository,
                                      DossierVersionUsageRepository usageRepository,
                                      AuditService auditService,
                                      TypeOperationReferentielRepository typeOperationReferentielRepository,
                                      RegleEscaladeRepository regleEscaladeRepository,
                                      OperationIntervenantRepository intervenantRepository,
                                      OperationDocumentExigeRepository documentExigeRepository) {
        this.procedureRepository = procedureRepository;
        this.versionRepository = versionRepository;
        this.operationRepository = operationRepository;
        this.champRepository = champRepository;
        this.usageRepository = usageRepository;
        this.auditService = auditService;
        this.typeOperationReferentielRepository = typeOperationReferentielRepository;
        this.regleEscaladeRepository = regleEscaladeRepository;
        this.intervenantRepository = intervenantRepository;
        this.documentExigeRepository = documentExigeRepository;
    }

    // ------------------------------------------------------------------ lecture

    @Transactional(readOnly = true)
    public Contenu contenu(String codeProcedure, int numero) {
        Procedure p = procedure(codeProcedure);
        ProcedureVersion v = version(p, numero);
        String verrou = raisonVerrou(v);
        return new Contenu(p.getCode(), numero, v.getStatut().name(), verrou == null, verrou, operations(v));
    }

    /**
     * Types de champ (énumération figée) et types d'opération (référentiel en base).
     * Les types d'opération inactifs sont masqués de la palette.
     */
    @Transactional(readOnly = true)
    public Types types() {
        List<Type> champs = new ArrayList<>();
        for (Champ.TypeChamp t : Champ.TypeChamp.values()) {
            champs.add(new Type(t.name(), libelleChamp(t)));
        }
        List<Type> operations = new ArrayList<>();
        for (TypeOperationReferentiel t : typeOperationReferentielRepository.findByActifTrueOrderByNomAsc()) {
            operations.add(new Type(t.getCode(), t.getNom()));
        }
        return new Types(champs, operations);
    }

    // ------------------------------------------------------------------ opérations

    @Transactional
    @CacheEvict(cacheNames = {CACHES_OPERATIONS, CACHES_CHAMPS}, allEntries = true)
    public OperationVue creerOperation(String codeProcedure, int numero, OperationCreation d, AuteurInfo auteur) {
        ProcedureVersion v = versionModifiable(codeProcedure, numero);
        String code = normaliserCode(d.code());
        List<Operation> existantes = operationRepository.findByProcedureVersionOrderByOrdre(v);
        if (existantes.stream().anyMatch(o -> code.equals(o.getCode()))) {
            throw new ConflitException("Le code d'opération '" + code + "' existe déjà dans cette version.");
        }
        Operation op = new Operation();
        op.setProcedureVersion(v);
        op.setCode(code);
        op.setLibelle(exigerTexte(d.libelle(), "Le libellé est obligatoire."));
        op.setDescription(nettoyer(d.description()));
        op.setOrdre(existantes.stream().mapToInt(Operation::getOrdre).max().orElse(0) + 1);
        op.setTypeOperation(typeOperation(d.typeOperation(), "SAISIE"));
        op.setEstObligatoire(d.estObligatoire() == null || d.estObligatoire());
        op.setActive(true);
        op.setDelaiJours(d.delaiJours());
        op.setRegleEscaladeId(validerRegle(d.regleEscaladeId()));
        op.setCreePar(nomAuteur(auteur));
        op.setModifiePar(nomAuteur(auteur));
        Operation enregistree = operationRepository.save(op);
        auditService.enregistrerSucces("OPERATION", enregistree.getId(), "CREATION", null,
                AuditService.jsonObjet("version", String.valueOf(numero), "code", code,
                        "libelle", enregistree.getLibelle(), "type", enregistree.getTypeOperation()),
                auteur);
        return vueOperation(enregistree, List.of(), chargerRegle(enregistree.getRegleEscaladeId()),
                List.of(), List.of());
    }

    @Transactional
    @CacheEvict(cacheNames = {CACHES_OPERATIONS, CACHES_CHAMPS}, allEntries = true)
    public OperationVue modifierOperation(String codeProcedure, int numero, UUID operationId,
                                          OperationModification d, AuteurInfo auteur) {
        ProcedureVersion v = versionModifiable(codeProcedure, numero);
        Operation op = operation(v, operationId);
        String ancien = AuditService.jsonObjet("libelle", op.getLibelle(), "type", op.getTypeOperation(),
                "delaiJours", op.getDelaiJours() == null ? null : String.valueOf(op.getDelaiJours()),
                "active", String.valueOf(op.getActive()));
        op.setLibelle(exigerTexte(d.libelle(), "Le libellé est obligatoire."));
        op.setDescription(nettoyer(d.description()));
        op.setTypeOperation(typeOperation(d.typeOperation(), op.getTypeOperation()));
        if (d.estObligatoire() != null) op.setEstObligatoire(d.estObligatoire());
        if (d.active() != null) op.setActive(d.active());
        op.setDelaiJours(d.delaiJours());
        op.setRegleEscaladeId(validerRegle(d.regleEscaladeId()));
        op.setDateModification(Instant.now());
        op.setModifiePar(nomAuteur(auteur));
        Operation enregistree = operationRepository.save(op);
        auditService.enregistrerSucces("OPERATION", enregistree.getId(), "MODIFICATION", ancien,
                AuditService.jsonObjet("libelle", enregistree.getLibelle(), "type", enregistree.getTypeOperation(),
                        "delaiJours", enregistree.getDelaiJours() == null ? null : String.valueOf(enregistree.getDelaiJours()),
                        "active", String.valueOf(enregistree.getActive())),
                auteur);
        return vueOperation(enregistree, champRepository.findByOperationOrderByOrdre(enregistree),
                chargerRegle(enregistree.getRegleEscaladeId()),
                versIntervenantVues(intervenantRepository.findByOperationId(enregistree.getId())),
                versDocumentExigeVues(documentExigeRepository.findByOperationId(enregistree.getId())));
    }

    @Transactional
    @CacheEvict(cacheNames = {CACHES_OPERATIONS, CACHES_CHAMPS}, allEntries = true)
    public List<OperationVue> reordonnerOperations(String codeProcedure, int numero, NouvelOrdre demande,
                                                   AuteurInfo auteur) {
        ProcedureVersion v = versionModifiable(codeProcedure, numero);
        List<Operation> existantes = operationRepository.findByProcedureVersionOrderByOrdre(v);
        List<Operation> ordonnees = ordonner(existantes, demande.ids(), Operation::getId, "opérations");
        int rang = 1;
        for (Operation op : ordonnees) {
            op.setOrdre(rang++);
            op.setDateModification(Instant.now());
            op.setModifiePar(nomAuteur(auteur));
            operationRepository.save(op);
        }
        auditService.enregistrerSucces("PROCEDURE_VERSION", v.getId(), "ORDRE_OPERATIONS", null,
                AuditService.jsonObjet("codes", String.join(",", ordonnees.stream().map(Operation::getCode).toList())),
                auteur);
        return operations(v);
    }

    /** Supprime une opération (et ses champs) d'une version en brouillon jamais utilisée. */
    @Transactional
    @CacheEvict(cacheNames = {CACHES_OPERATIONS, CACHES_CHAMPS}, allEntries = true)
    public void supprimerOperation(String codeProcedure, int numero, UUID operationId, AuteurInfo auteur) {
        ProcedureVersion v = versionModifiable(codeProcedure, numero);
        Operation op = operation(v, operationId);
        List<Champ> champs = champRepository.findByOperationOrderByOrdre(op);
        if (!champs.isEmpty()) {
            champRepository.deleteAll(champs);
        }
        operationRepository.delete(op);
        auditService.enregistrerSucces("OPERATION", op.getId(), "SUPPRESSION",
                AuditService.jsonObjet("version", String.valueOf(numero), "code", op.getCode(),
                        "libelle", op.getLibelle(), "champsSupprimes", String.valueOf(champs.size())),
                null, auteur);
        renumeroter(operationRepository.findByProcedureVersionOrderByOrdre(v).stream()
                .filter(x -> !operationId.equals(x.getId())).toList(), auteur);
    }

    // ------------------------------------------------------------------ champs

    @Transactional
    @CacheEvict(cacheNames = CACHES_CHAMPS, allEntries = true)
    public ChampVue creerChamp(String codeProcedure, int numero, UUID operationId, ChampCreation d,
                               AuteurInfo auteur) {
        ProcedureVersion v = versionModifiable(codeProcedure, numero);
        Operation op = operation(v, operationId);
        String code = normaliserCode(d.code());
        List<Champ> existants = champRepository.findByOperationOrderByOrdre(op);
        if (existants.stream().anyMatch(c -> code.equals(c.getCode()))) {
            throw new ConflitException("Le code de champ '" + code + "' existe déjà dans cette opération.");
        }
        Champ c = new Champ();
        c.setOperation(op);
        c.setCode(code);
        c.setActive(true);
        c.setOrdre(existants.stream().mapToInt(Champ::getOrdre).max().orElse(0) + 1);
        c.setCreePar(nomAuteur(auteur));
        appliquer(c, d.libelle(), d.description(), d.typeChamp(), d.options(), d.validations(),
                d.estObligatoire(), d.estVisible(), d.estEnLigne(),
                d.valeurDefaut(), d.aideContextuelle(), auteur);
        Champ enregistre = champRepository.save(c);
        auditService.enregistrerSucces("CHAMP", enregistre.getId(), "CREATION", null,
                AuditService.jsonObjet("operation", op.getCode(), "code", code,
                        "type", enregistre.getTypeChamp().name()),
                auteur);
        return vueChamp(enregistre);
    }

    @Transactional
    @CacheEvict(cacheNames = CACHES_CHAMPS, allEntries = true)
    public ChampVue modifierChamp(String codeProcedure, int numero, UUID champId, ChampModification d,
                                  AuteurInfo auteur) {
        ProcedureVersion v = versionModifiable(codeProcedure, numero);
        Champ c = champ(v, champId);
        String ancien = AuditService.jsonObjet("libelle", c.getLibelle(), "type", c.getTypeChamp().name(),
                "obligatoire", String.valueOf(c.getEstObligatoire()), "active", String.valueOf(c.getActive()));
        appliquer(c, d.libelle(), d.description(), d.typeChamp(), d.options(), d.validations(),
                d.estObligatoire(), d.estVisible(), d.estEnLigne(),
                d.valeurDefaut(), d.aideContextuelle(), auteur);
        if (d.active() != null) c.setActive(d.active());
        Champ enregistre = champRepository.save(c);
        auditService.enregistrerSucces("CHAMP", enregistre.getId(), "MODIFICATION", ancien,
                AuditService.jsonObjet("libelle", enregistre.getLibelle(), "type", enregistre.getTypeChamp().name(),
                        "obligatoire", String.valueOf(enregistre.getEstObligatoire()),
                        "active", String.valueOf(enregistre.getActive())),
                auteur);
        return vueChamp(enregistre);
    }

    @Transactional
    @CacheEvict(cacheNames = CACHES_CHAMPS, allEntries = true)
    public List<ChampVue> reordonnerChamps(String codeProcedure, int numero, UUID operationId,
                                           NouvelOrdre demande, AuteurInfo auteur) {
        ProcedureVersion v = versionModifiable(codeProcedure, numero);
        Operation op = operation(v, operationId);
        List<Champ> ordonnes = ordonner(champRepository.findByOperationOrderByOrdre(op), demande.ids(),
                Champ::getId, "champs");
        renumeroterChamps(ordonnes, auteur);
        auditService.enregistrerSucces("OPERATION", op.getId(), "ORDRE_CHAMPS", null,
                AuditService.jsonObjet("codes", String.join(",", ordonnes.stream().map(Champ::getCode).toList())),
                auteur);
        return ordonnes.stream().map(ContenuVersionAdminService::vueChamp).toList();
    }

    /** Déplace un champ vers une position d'une opération de la même version (glisser-déposer). */
    @Transactional
    @CacheEvict(cacheNames = CACHES_CHAMPS, allEntries = true)
    public Contenu deplacerChamp(String codeProcedure, int numero, UUID champId, Deplacement d,
                                 AuteurInfo auteur) {
        ProcedureVersion v = versionModifiable(codeProcedure, numero);
        Champ c = champ(v, champId);
        Operation source = c.getOperation();
        Operation cible = operation(v, d.operationCibleId());

        List<Champ> destination = new ArrayList<>(champRepository.findByOperationOrderByOrdre(cible));
        destination.removeIf(x -> champId.equals(x.getId()));
        boolean autreOperation = !source.getId().equals(cible.getId());
        if (autreOperation && destination.stream().anyMatch(x -> c.getCode().equals(x.getCode()))) {
            throw new ConflitException("L'opération cible contient déjà un champ de code '" + c.getCode() + "'.");
        }
        int position = Math.min(d.position(), destination.size());
        destination.add(position, c);
        c.setOperation(cible);
        renumeroterChamps(destination, auteur);
        if (autreOperation) {
            renumeroterChamps(new ArrayList<>(champRepository.findByOperationOrderByOrdre(source).stream()
                    .filter(x -> !champId.equals(x.getId())).toList()), auteur);
        }
        auditService.enregistrerSucces("CHAMP", c.getId(), "DEPLACEMENT",
                AuditService.jsonObjet("operation", source.getCode()),
                AuditService.jsonObjet("operation", cible.getCode(), "position", String.valueOf(position)),
                auteur);
        return contenu(codeProcedure, numero);
    }

    /** Supprime un champ d'une version en brouillon jamais utilisée. */
    @Transactional
    @CacheEvict(cacheNames = CACHES_CHAMPS, allEntries = true)
    public void supprimerChamp(String codeProcedure, int numero, UUID champId, AuteurInfo auteur) {
        ProcedureVersion v = versionModifiable(codeProcedure, numero);
        Champ c = champ(v, champId);
        Operation op = c.getOperation();
        champRepository.delete(c);
        auditService.enregistrerSucces("CHAMP", c.getId(), "SUPPRESSION",
                AuditService.jsonObjet("operation", op.getCode(), "code", c.getCode(), "libelle", c.getLibelle()),
                null, auteur);
        renumeroterChamps(new ArrayList<>(champRepository.findByOperationOrderByOrdre(op).stream()
                .filter(x -> !champId.equals(x.getId())).toList()), auteur);
    }

    // ------------------------------------------------------------------ outils

    private void appliquer(Champ c, String libelle, String description, String type, List<String> options,
                           List<ValidationRule> validations, Boolean obligatoire, Boolean visible,
                           Boolean enLigne, String valeurDefaut, String aide, AuteurInfo auteur) {
        Champ.TypeChamp typeChamp = typeChamp(type);
        Champ.TypeChamp ancienType = c.getTypeChamp();
        if (typeChamp.aDesOptions()) {
            c.setOptionsJson(jsonListe(options));
        } else if (ancienType != typeChamp) {
            c.setOptionsJson(null); // changement de type : les anciennes options n'ont plus de sens
        }
        appliquerValidations(c, validations);
        c.setLibelle(exigerTexte(libelle, "Le libellé est obligatoire."));
        c.setDescription(nettoyer(description));
        c.setTypeChamp(typeChamp);
        if (obligatoire != null) c.setEstObligatoire(obligatoire);
        if (visible != null) c.setEstVisible(visible);
        if (enLigne != null) c.setEstEnLigne(enLigne);
        c.setValeurDefaut(nettoyer(valeurDefaut));
        c.setAideContextuelle(nettoyer(aide));
        c.setDateModification(Instant.now());
        c.setModifiePar(nomAuteur(auteur));
    }

    /** Remplace les validations existantes par celles fournies. */
    private void appliquerValidations(Champ c, List<ValidationRule> rules) {
        c.getValidations().clear();
        if (rules == null || rules.isEmpty()) {
            return;
        }
        int ordre = 1;
        for (ValidationRule r : rules) {
            if (r == null) continue;
            validerRegle(r);
            Validation v = new Validation();
            v.setChamp(c);
            v.setType(Validation.TypeValidation.valueOf(r.type().trim().toUpperCase(Locale.ROOT)));
            v.setParametre(nettoyer(r.parametre()));
            v.setMessage(nettoyer(r.message()));
            v.setOrdre(ordre++);
            c.getValidations().add(v);
        }
    }

    /** Valide une règle avant de l'ajouter (type connu + paramètre exploitable). */
    private static void validerRegle(ValidationRule rule) {
        String type = rule.type() == null ? "" : rule.type().trim().toUpperCase(Locale.ROOT);
        Validation.TypeValidation tv;
        try {
            tv = Validation.TypeValidation.valueOf(type);
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("Type de validation inconnu : " + rule.type() + ".");
        }
        String p = rule.parametre() == null ? "" : rule.parametre().trim();
        switch (tv) {
            case REGEX -> {
                if (p.isEmpty()) {
                    throw new IllegalArgumentException("Une validation REGEX demande un motif.");
                }
                try {
                    Pattern.compile(p);
                } catch (PatternSyntaxException e) {
                    throw new IllegalArgumentException("Motif d'expression régulière invalide.");
                }
            }
            case LONGUEUR_MIN, LONGUEUR_MAX -> {
                try {
                    int n = Integer.parseInt(p);
                    if (n < 0) {
                        throw new IllegalArgumentException("La longueur doit être positive.");
                    }
                } catch (NumberFormatException e) {
                    throw new IllegalArgumentException("La longueur doit être un entier.");
                }
            }
            case DATE_MIN, DATE_MAX -> {
                if (!"aujourd'hui".equalsIgnoreCase(p)) {
                    try {
                        LocalDate.parse(p);
                    } catch (Exception e) {
                        throw new IllegalArgumentException("La date doit être « aujourd'hui » ou YYYY-MM-DD.");
                    }
                }
            }
            case VALEUR_MIN, VALEUR_MAX -> {
                try {
                    new BigDecimal(p);
                } catch (NumberFormatException e) {
                    throw new IllegalArgumentException("La valeur doit être un décimal.");
                }
            }
        }
    }

    /** Construit le JSON des options d'une liste : ["Oui","Non"]. Échappe les caractères spéciaux. */
    static String jsonListe(List<String> options) {
        List<String> propres = new ArrayList<>();
        if (options != null) {
            for (String o : options) {
                if (o != null && !o.isBlank()) {
                    propres.add(o.trim());
                }
            }
        }
        if (propres.isEmpty()) {
            throw new IllegalArgumentException("Ajoutez au moins une valeur à proposer.");
        }
        if (new HashSet<>(propres).size() != propres.size()) {
            throw new IllegalArgumentException("Les valeurs proposées doivent être différentes les unes des autres.");
        }
        StringBuilder sb = new StringBuilder("[");
        for (int i = 0; i < propres.size(); i++) {
            if (i > 0) sb.append(',');
            sb.append('"');
            for (char ch : propres.get(i).toCharArray()) {
                switch (ch) {
                    case '"' -> sb.append("\\\"");
                    case '\\' -> sb.append("\\\\");
                    case '\n' -> sb.append("\\n");
                    case '\r' -> sb.append("\\r");
                    case '\t' -> sb.append("\\t");
                    default -> {
                        if (ch < 0x20) sb.append(String.format("\\u%04x", (int) ch));
                        else sb.append(ch);
                    }
                }
            }
            sb.append('"');
        }
        return sb.append(']').toString();
    }

    private <T> List<T> ordonner(List<T> existants, List<UUID> ids, java.util.function.Function<T, UUID> idDe,
                                 String nom) {
        Set<UUID> attendus = new HashSet<>();
        for (T t : existants) attendus.add(idDe.apply(t));
        if (ids == null || ids.size() != attendus.size() || !attendus.equals(new HashSet<>(ids))) {
            throw new IllegalArgumentException("La liste doit contenir exactement les " + attendus.size()
                    + " " + nom + " de la version, chacun une seule fois.");
        }
        List<T> resultat = new ArrayList<>();
        for (UUID id : ids) {
            for (T t : existants) {
                if (idDe.apply(t).equals(id)) {
                    resultat.add(t);
                    break;
                }
            }
        }
        return resultat;
    }

    private void renumeroter(List<Operation> operations, AuteurInfo auteur) {
        int rang = 1;
        for (Operation op : operations) {
            if (op.getOrdre() == null || op.getOrdre() != rang) {
                op.setOrdre(rang);
                op.setDateModification(Instant.now());
                op.setModifiePar(nomAuteur(auteur));
                operationRepository.save(op);
            }
            rang++;
        }
    }

    private void renumeroterChamps(List<Champ> champs, AuteurInfo auteur) {
        int rang = 1;
        for (Champ c : champs) {
            c.setOrdre(rang++);
            c.setDateModification(Instant.now());
            c.setModifiePar(nomAuteur(auteur));
            champRepository.save(c);
        }
    }

    private List<OperationVue> operations(ProcedureVersion v) {
        List<Operation> ops = operationRepository.findByProcedureVersionOrderByOrdre(v);
        if (ops.isEmpty()) {
            return List.of();
        }
        List<UUID> opIds = ops.stream().map(Operation::getId).toList();
        Map<UUID, List<OperationIntervenant>> parIntervenant = intervenantRepository
                .findByOperationIdIn(opIds).stream()
                .collect(Collectors.groupingBy(i -> i.getOperation().getId()));
        Map<UUID, List<OperationDocumentExige>> parDoc = documentExigeRepository
                .findByOperationIdIn(opIds).stream()
                .collect(Collectors.groupingBy(d -> d.getOperation().getId()));
        List<OperationVue> vues = new ArrayList<>();
        for (Operation op : ops) {
            vues.add(vueOperation(op, champRepository.findByOperationOrderByOrdre(op),
                    chargerRegle(op.getRegleEscaladeId()),
                    versIntervenantVues(parIntervenant.getOrDefault(op.getId(), List.of())),
                    versDocumentExigeVues(parDoc.getOrDefault(op.getId(), List.of()))));
        }
        return vues;
    }

    private static List<IntervenantVue> versIntervenantVues(List<OperationIntervenant> list) {
        return list.stream().map(i -> {
            var u = i.getUtilisateur();
            return new IntervenantVue(i.getId(),
                    u == null ? null : u.getId(),
                    u == null ? null : u.getNom());
        }).toList();
    }

    private static List<DocumentExigeVue> versDocumentExigeVues(List<OperationDocumentExige> list) {
        return list.stream().map(d -> {
            var t = d.getTypeDocument();
            return new DocumentExigeVue(d.getId(),
                    t == null ? null : t.getId(),
                    t == null ? null : t.getNom());
        }).toList();
    }

    private RegleEscalade chargerRegle(UUID regleId) {
        if (regleId == null) return null;
        return regleEscaladeRepository.findById(regleId).orElse(null);
    }

    /** Valide la règle si fournie (null autorisé) — lève IllegalArgumentException si inconnue. */
    private UUID validerRegle(UUID regleId) {
        if (regleId == null) return null;
        if (!regleEscaladeRepository.existsById(regleId)) {
            throw new IllegalArgumentException("Règle d'escalade inconnue.");
        }
        return regleId;
    }

    private static OperationVue vueOperation(Operation o, List<Champ> champs, RegleEscalade regle,
                                             List<IntervenantVue> intervenants,
                                             List<DocumentExigeVue> documentsExiges) {
        return new OperationVue(o.getId(), o.getCode(), o.getLibelle(), o.getDescription(),
                o.getOrdre() == null ? 0 : o.getOrdre(), o.getTypeOperation(),
                !Boolean.FALSE.equals(o.getEstObligatoire()), !Boolean.FALSE.equals(o.getActive()),
                o.getDelaiJours(), o.getRegleEscaladeId(), regle == null ? null : regle.getNom(),
                intervenants, documentsExiges,
                champs.stream().map(ContenuVersionAdminService::vueChamp).toList());
    }

    private static ChampVue vueChamp(Champ c) {
        List<ValidationVue> validations = c.getValidations().stream()
                .map(v -> new ValidationVue(v.getId(), v.getType().name(), v.getParametre(),
                        v.getMessage(), v.getOrdre()))
                .toList();
        return new ChampVue(c.getId(), c.getCode(), c.getLibelle(), c.getDescription(), c.getTypeChamp().name(),
                c.getOptionsJson(), validations,
                c.getOrdre() == null ? 0 : c.getOrdre(), Boolean.TRUE.equals(c.getEstObligatoire()),
                !Boolean.FALSE.equals(c.getEstVisible()), !Boolean.FALSE.equals(c.getEstEnLigne()),
                c.getValeurDefaut(), c.getAideContextuelle(), !Boolean.FALSE.equals(c.getActive()));
    }

    private Procedure procedure(String code) {
        String c = normaliserCode(code);
        Procedure p = procedureRepository.findByCode(c);
        if (p == null) {
            throw new RessourceIntrouvableException("Procédure '" + c + "' introuvable.");
        }
        return p;
    }

    private ProcedureVersion version(Procedure p, int numero) {
        ProcedureVersion v = versionRepository.findByProcedureAndVersionNumero(p, numero);
        if (v == null) {
            throw new RessourceIntrouvableException(
                    "Version " + numero + " introuvable pour la procédure '" + p.getCode() + "'.");
        }
        return v;
    }

    private ProcedureVersion versionModifiable(String codeProcedure, int numero) {
        ProcedureVersion v = version(procedure(codeProcedure), numero);
        String raison = raisonVerrou(v);
        if (raison != null) {
            throw new ConflitException(raison);
        }
        return v;
    }

    /** null si la version est modifiable, sinon la raison en français. */
    private String raisonVerrou(ProcedureVersion v) {
        if (v.getStatut() != StatutVersion.BROUILLON) {
            return "La version " + v.getVersionNumero() + " est " + v.getStatut()
                    + " : elle est figée. Créez une nouvelle version pour la modifier.";
        }
        if (v.getId() != null && usageRepository.existsByProcedureVersionId(v.getId())) {
            return "La version " + v.getVersionNumero()
                    + " est utilisée par des dossiers : elle n'est plus modifiable. Créez une nouvelle version.";
        }
        return null;
    }

    private Operation operation(ProcedureVersion v, UUID id) {
        Operation op = operationRepository.findById(id).orElse(null);
        if (op == null || op.getProcedureVersion() == null || !v.getId().equals(op.getProcedureVersion().getId())) {
            throw new RessourceIntrouvableException("Opération introuvable dans cette version.");
        }
        return op;
    }

    private Champ champ(ProcedureVersion v, UUID id) {
        Champ c = champRepository.findById(id).orElse(null);
        if (c == null || c.getOperation() == null || c.getOperation().getProcedureVersion() == null
                || !v.getId().equals(c.getOperation().getProcedureVersion().getId())) {
            throw new RessourceIntrouvableException("Champ introuvable dans cette version.");
        }
        return c;
    }

    /** Valide un type d'opération contre le référentiel types_operations (Phase 2a). */
    private String typeOperation(String valeur, String parDefaut) {
        if (valeur == null || valeur.isBlank()) {
            return parDefaut;
        }
        String code = valeur.trim().toUpperCase(Locale.ROOT);
        if (!typeOperationReferentielRepository.existsById(code)) {
            throw new IllegalArgumentException("Type d'opération inconnu : " + valeur + ".");
        }
        return code;
    }

    private static Champ.TypeChamp typeChamp(String valeur) {
        String v = exigerTexte(valeur, "Le type du champ est obligatoire.");
        try {
            return Champ.TypeChamp.valueOf(v.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("Type de champ inconnu : " + v + ".");
        }
    }

    private static String libelleChamp(Champ.TypeChamp t) {
        return switch (t) {
            case TEXTE -> "Texte";
            case NOMBRE -> "Nombre";
            case DATE -> "Date";
            case BOOLEAN -> "Oui / Non (une seule case)";
            case LISTE -> "Liste déroulante";
            case CASES -> "Cases à cocher (plusieurs choix)";
            case FICHIER -> "Pièce jointe";
            case MONTANT -> "Montant";
            case EMAIL -> "Adresse e-mail";
            case TELEPHONE -> "Téléphone";
        };
    }

    private static String normaliserCode(String code) {
        return exigerTexte(code, "Le code est obligatoire.").toUpperCase(Locale.ROOT);
    }

    private static String exigerTexte(String valeur, String message) {
        if (valeur == null || valeur.isBlank()) {
            throw new IllegalArgumentException(message);
        }
        return valeur.trim();
    }

    private static String nettoyer(String valeur) {
        return valeur == null || valeur.isBlank() ? null : valeur.trim();
    }

    private static String nomAuteur(AuteurInfo auteur) {
        if (auteur == null) return null;
        String nom = auteur.nom() != null ? auteur.nom() : auteur.id();
        return nom != null && nom.length() > 100 ? nom.substring(0, 100) : nom;
    }
}
