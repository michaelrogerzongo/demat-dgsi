package bf.gov.dgsi.demat.service;

import bf.gov.dgsi.demat.dossier.ChampValeur;
import bf.gov.dgsi.demat.dossier.Dossier;
import bf.gov.dgsi.demat.dossier.repo.ChampValeurRepository;
import bf.gov.dgsi.demat.dto.ModeleDocumentDto;
import bf.gov.dgsi.demat.exception.ConflitException;
import bf.gov.dgsi.demat.exception.RessourceIntrouvableException;
import bf.gov.dgsi.demat.procedure.Champ;
import bf.gov.dgsi.demat.procedure.Champ.TypeChamp;
import bf.gov.dgsi.demat.procedure.Operation;
import bf.gov.dgsi.demat.procedure.Procedure;
import bf.gov.dgsi.demat.procedure.ProcedureVersion;
import bf.gov.dgsi.demat.procedure.repo.ChampRepository;
import bf.gov.dgsi.demat.procedure.repo.OperationRepository;
import bf.gov.dgsi.demat.procedure.repo.ProcedureRepository;
import bf.gov.dgsi.demat.procedure.repo.ProcedureVersionRepository;
import bf.gov.dgsi.demat.service.HistoriqueService.AuteurInfo;
import bf.gov.dgsi.demat.utilisateur.Utilisateur;
import bf.gov.dgsi.demat.utilisateur.repo.UtilisateurRepository;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Le document délivré par une procédure : un titre et un texte, où {demandeur} ou {CODE_CHAMP}
 * sont remplacés par les données du dossier. Il appartient à la procédure et non à la version :
 * le corriger n'ouvre pas de nouvelle version. Les actes déjà délivrés gardent leur texte.
 */
@Service
@Transactional(readOnly = true)
public class ModeleActeService {

    public record Variable(String code, String libelle) { }

    public record Vue(String titre, String texte, String titreDefaut, String texteDefaut, List<Variable> variables,
                      boolean delivre, UUID modeleId, List<ModeleDocumentDto> modeles) { }

    public record Modification(String titre, String texte, Boolean delivre, UUID modeleId) { }

    /** Ce qui est imprimé, figé au moment de la délivrance. Le PDF est rempli s'il y a un modèle Word. */
    public record Contenu(String titre, String texte, String organisation, String agentNom, byte[] pdf) { }

    static final String TEXTE_DEFAUT = "Le présent document est délivré à {demandeur}, "
            + "suite à sa demande n° {dossier} pour la démarche « {procedure} ».";

    private static final Pattern VARIABLE = DocxModele.VARIABLE;
    private static final String VIDE = "(non renseigné)";
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final List<Variable> FIXES = List.of(
            new Variable("demandeur", "Nom du demandeur"),
            new Variable("email", "E-mail du demandeur"),
            new Variable("telephone", "Téléphone du demandeur"),
            new Variable("dossier", "Numéro du dossier"),
            new Variable("reference", "Référence du document"),
            new Variable("agent", "Nom de l'agent qui délivre"),
            new Variable("date", "Date de délivrance"),
            new Variable("organisation", "Organisation"),
            new Variable("procedure", "Nom de la procédure"));

    private final ProcedureRepository procedures;
    private final ProcedureVersionRepository versions;
    private final OperationRepository operations;
    private final ChampRepository champs;
    private final ChampValeurRepository valeurs;
    private final UtilisateurRepository utilisateurs;
    private final AuditService audit;
    private final ModeleDocumentService documents;

    public ModeleActeService(ProcedureRepository procedures, ProcedureVersionRepository versions,
                             OperationRepository operations, ChampRepository champs,
                             ChampValeurRepository valeurs, UtilisateurRepository utilisateurs, AuditService audit,
                             ModeleDocumentService documents) {
        this.documents = documents;
        this.procedures = procedures;
        this.versions = versions;
        this.operations = operations;
        this.champs = champs;
        this.valeurs = valeurs;
        this.utilisateurs = utilisateurs;
        this.audit = audit;
    }

    public Vue consulter(String code) {
        return vue(trouver(code));
    }

    @Transactional
    @CacheEvict(cacheNames = "procedures", allEntries = true)
    public Vue enregistrer(String code, Modification demande, AuteurInfo auteur) {
        Procedure p = trouver(code);
        String titre = nettoyer(demande.titre());
        String texte = nettoyer(demande.texte());
        if (titre != null && titre.length() > 255) throw new IllegalArgumentException("Le titre dépasse 255 caractères.");
        if (texte != null && texte.length() > 5000) throw new IllegalArgumentException("Le texte dépasse 5000 caractères.");
        exigerConnues(p, VARIABLE.matcher((titre == null ? "" : titre) + " " + (texte == null ? "" : texte))
                .results().map(r -> r.group(1)).toList());
        // Les codes du modèle sont contrôlés à l'activation de la procédure : un modèle vierge peut être lié.
        if (demande.modeleId() != null && !demande.modeleId().equals(p.getModeleDocumentId())
                && documents.utilisables(p.getOrganisation()).stream().noneMatch(d -> d.id().equals(demande.modeleId()))) {
            throw new IllegalArgumentException("Ce modèle n'appartient pas à l'organisation de la procédure.");
        }
        String avant = AuditService.jsonObjet("titre", p.getActeTitre(), "texte", p.getActeTexte(), "delivre", p.getActeDelivre(),
                "modele", p.getModeleDocumentId() == null ? null : p.getModeleDocumentId().toString());
        p.setActeTitre(titre);
        p.setActeTexte(texte);
        p.setModeleDocumentId(demande.modeleId());
        if (demande.delivre() != null) p.setActeDelivre(demande.delivre());
        p.setDateModification(Instant.now());
        procedures.save(p);
        audit.enregistrerSucces("PROCEDURE", p.getId(), "MODELE_ACTE", avant,
                AuditService.jsonObjet("titre", titre, "texte", texte, "delivre", p.getActeDelivre(),
                        "modele", demande.modeleId() == null ? null : demande.modeleId().toString()), auteur);
        return vue(p);
    }

    /** Remplit le modèle avec les données du dossier. */
    public Contenu composer(Dossier dossier, AuteurInfo auteur, String reference) {
        Procedure p = dossier.getProcedureVersion().getProcedure();
        String organisation = p.getOrganisation() == null ? null : p.getOrganisation().getNom();
        Map<String, String> donnees = new HashMap<>();
        for (ChampValeur v : valeurs.findByDossierIdAndCouranteTrue(dossier.getId())) {
            donnees.putIfAbsent(cle(v.getChamp().getCode()), texte(v));
        }
        // Après les réponses : un champ ne peut pas prendre la place d'une information officielle.
        donnees.put("demandeur", dossier.getUsagerNom());
        donnees.put("email", dossier.getUsagerEmail());
        donnees.put("telephone", dossier.getUsagerTelephone());
        donnees.put("dossier", dossier.getReference());
        donnees.put("reference", reference);
        donnees.put("agent", nomAgent(auteur));
        donnees.put("date", DATE.format(LocalDate.now(ZoneOffset.UTC)));
        donnees.put("organisation", organisation);
        donnees.put("procedure", p.getLibelle());
        String titre = remplir(p.getActeTitre() == null ? p.getLibelle() : p.getActeTitre(), donnees);
        return new Contenu(titre.length() > 255 ? titre.substring(0, 255) : titre,
                remplir(p.getActeTexte() == null ? TEXTE_DEFAUT : p.getActeTexte(), donnees),
                organisation, nomAgent(auteur),
                p.getModeleDocumentId() == null ? null
                        : documents.produire(p.getModeleDocumentId(), code -> valeur(donnees, code), reference));
    }

    // ------------------------------------------------------------------ atelier des modèles

    /** Une catégorie du panneau des variables. */
    public record Groupe(String categorie, List<Variable> variables) { }

    /** Les codes trouvés dans un modèle : connus (avec leur libellé) ou inconnus (ils ne seront pas remplis). */
    public record Analyse(List<Variable> connues, List<String> inconnues) { }

    /** Le panneau des variables : les champs de la procédure, regroupés par opération. Rien sans procédure. */
    public List<Groupe> groupes(String code) {
        if (code == null || code.isBlank()) return List.of();
        Set<String> vus = new HashSet<>();
        Map<String, List<Variable>> parOperation = new LinkedHashMap<>();
        List<ProcedureVersion> toutes = new ArrayList<>(versions.findByProcedureOrderByVersionNumero(trouver(code)));
        Collections.reverse(toutes); // libellés de la version la plus récente d'abord
        for (ProcedureVersion version : toutes) {
            for (Operation o : operations.findByProcedureVersionOrderByOrdre(version)) {
                for (Champ c : champs.findByOperationOrderByOrdre(o)) {
                    if (c.getTypeChamp() != TypeChamp.FICHIER && vus.add(cle(c.getCode()))) {
                        parOperation.computeIfAbsent(o.getLibelle(), k -> new ArrayList<>())
                                .add(new Variable(c.getCode(), c.getLibelle()));
                    }
                }
            }
        }
        List<Groupe> resultat = new ArrayList<>();
        parOperation.forEach((operation, liste) -> resultat.add(new Groupe(operation, List.copyOf(liste))));
        return resultat;
    }

    /**
     * « Créer le modèle » depuis la procédure : page vide, copie d'un modèle de la bibliothèque ou fichier importé.
     * Le nouveau fichier est propre à la procédure (une copie ne change pas l'original) et lui est lié aussitôt.
     * L'ancien modèle reste dans la bibliothèque.
     */
    @Transactional
    @CacheEvict(cacheNames = "procedures", allEntries = true)
    public Vue creerModele(String code, ModeleDocumentService.Source source, UUID modeleSourceId, String nom,
                           String fichier, byte[] docx, AuteurInfo auteur) {
        Procedure p = trouver(code);
        if (p.getOrganisation() == null) {
            throw new IllegalArgumentException("Rattachez d'abord la procédure à une organisation.");
        }
        UUID organisationId = p.getOrganisation().getId();
        String titre = nom == null || nom.isBlank() ? null : nom.trim();
        if (titre == null) {
            // Un fichier importé garde son nom ; sinon le nom de la procédure. Toujours un nom libre dans l'organisation.
            String base = "Modèle - " + p.getLibelle();
            String nomFichier = fichier == null ? "" : fichier.replaceAll(".*[/\\\\]", "").trim();
            if (source == ModeleDocumentService.Source.IMPORT && nomFichier.toLowerCase(Locale.ROOT).endsWith(".docx")
                    && nomFichier.length() > 5) {
                base = nomFichier.substring(0, nomFichier.length() - 5).trim();
            }
            titre = documents.nomLibre(organisationId, base);
        }
        ModeleDocumentDto cree = documents.creer(organisationId, titre, source, modeleSourceId, fichier, docx, auteur);
        UUID avant = p.getModeleDocumentId();
        p.setModeleDocumentId(cree.id());
        p.setDateModification(Instant.now());
        procedures.save(p);
        audit.enregistrerSucces("PROCEDURE", p.getId(), "MODELE_ACTE",
                AuditService.jsonObjet("modele", avant == null ? null : avant.toString()),
                AuditService.jsonObjet("modele", cree.id().toString(), "creation", source.name()), auteur);
        return vue(p);
    }

    /**
     * Avant d'activer ou de publier la procédure : si elle délivre un document à partir d'un modèle Word,
     * ce modèle contient au moins un code, et tous ses codes correspondent à une information de la procédure.
     */
    public void exigerModelePret(Procedure p) {
        if (p.getModeleDocumentId() == null || Boolean.FALSE.equals(p.getActeDelivre())) return;
        Set<String> codes = documents.variables(p.getModeleDocumentId());
        if (codes.isEmpty()) {
            throw new ConflitException("Le modèle du document délivré ne contient aucun champ de la procédure. "
                    + "Ouvrez-le dans l'atelier des modèles depuis la procédure pour insérer ses champs, puis activez-la.");
        }
        try {
            exigerConnues(p, codes);
        } catch (IllegalArgumentException e) {
            throw new ConflitException("Modèle du document délivré : " + e.getMessage()
                    + " Corrigez-le dans l'atelier des modèles avant d'activer la procédure.");
        }
    }

    /**
     * Les codes écrits dans le modèle. Connus : les variables fixes et les champs de la procédure donnée,
     * ou, sans procédure, ceux des procédures qui utilisent déjà ce modèle.
     */
    public Analyse analyser(UUID modeleId, String code) {
        Map<String, Variable> connues = new LinkedHashMap<>();
        List<Procedure> concernees = code == null || code.isBlank()
                ? procedures.findByModeleDocumentId(modeleId) : List.of(trouver(code));
        FIXES.forEach(v -> connues.put(cle(v.code()), v));
        concernees.forEach(p -> variables(p).forEach(v -> connues.putIfAbsent(cle(v.code()), v)));
        List<Variable> presentes = new ArrayList<>();
        List<String> inconnues = new ArrayList<>();
        Set<String> vus = new HashSet<>();
        for (String c : documents.variables(modeleId)) {
            if (!vus.add(cle(c))) continue;
            Variable v = connues.get(cle(c));
            if (v != null) presentes.add(v);
            else inconnues.add(c);
        }
        return new Analyse(presentes, inconnues);
    }

    // ------------------------------------------------------------------

    /** Un seul passage : une réponse du citoyen contenant « {…} » n'est jamais interprétée. */
    static String remplir(String modele, Map<String, String> donnees) {
        return VARIABLE.matcher(modele).replaceAll(m -> Matcher.quoteReplacement(valeur(donnees, m.group(1))));
    }

    private static String valeur(Map<String, String> donnees, String code) {
        String valeur = donnees.get(cle(code));
        return valeur == null || valeur.isBlank() ? VIDE : valeur;
    }

    private void exigerConnues(Procedure p, Collection<String> codes) {
        Set<String> connues = variables(p).stream().map(v -> cle(v.code())).collect(Collectors.toSet());
        List<String> inconnues = codes.stream().filter(c -> !connues.contains(cle(c))).distinct().map(c -> "{" + c + "}").toList();
        if (!inconnues.isEmpty()) {
            throw new IllegalArgumentException("« " + String.join(", ", inconnues)
                    + " » ne correspond à aucune information de la procédure.");
        }
    }

    private static String texte(ChampValeur v) {
        return switch (v.getChamp().getTypeChamp()) {
            case DATE -> v.getValeurDate() == null ? null : DATE.format(v.getValeurDate());
            case BOOLEAN -> v.getValeurBoolean() == null ? null : v.getValeurBoolean() ? "Oui" : "Non";
            case NOMBRE, MONTANT -> v.getValeurNombre() == null ? null
                    : v.getValeurNombre().stripTrailingZeros().toPlainString();
            case FICHIER -> null;
            default -> v.getValeurText();
        };
    }

    private Vue vue(Procedure p) {
        return new Vue(p.getActeTitre(), p.getActeTexte(), p.getLibelle(), TEXTE_DEFAUT, variables(p),
                !Boolean.FALSE.equals(p.getActeDelivre()), p.getModeleDocumentId(), documents.utilisables(p.getOrganisation()));
    }

    private List<Variable> variables(Procedure p) {
        Map<String, Variable> resultat = new LinkedHashMap<>();
        FIXES.forEach(v -> resultat.put(v.code(), v));
        List<ProcedureVersion> toutes = new ArrayList<>(versions.findByProcedureOrderByVersionNumero(p));
        Collections.reverse(toutes); // libellés de la version la plus récente d'abord
        for (ProcedureVersion version : toutes) {
            for (Operation o : operations.findByProcedureVersionOrderByOrdre(version)) {
                for (Champ c : champs.findByOperationOrderByOrdre(o)) {
                    if (c.getTypeChamp() != TypeChamp.FICHIER) {
                        resultat.putIfAbsent(cle(c.getCode()), new Variable(c.getCode(), c.getLibelle()));
                    }
                }
            }
        }
        return List.copyOf(resultat.values());
    }

    /** Le nom complet de l'agent, plutôt que son identifiant de connexion. */
    private String nomAgent(AuteurInfo auteur) {
        try {
            return utilisateurs.findById(UUID.fromString(auteur.id())).map(Utilisateur::getNom).orElse(auteur.nom());
        } catch (IllegalArgumentException e) {
            return auteur.nom();
        }
    }

    private Procedure trouver(String code) {
        Procedure p = procedures.findByCode(code.trim().toUpperCase(Locale.ROOT));
        if (p == null) throw new RessourceIntrouvableException("Procédure '" + code + "' introuvable.");
        return p;
    }

    private static String cle(String code) {
        return code.toLowerCase(Locale.ROOT);
    }

    private static String nettoyer(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }
}
