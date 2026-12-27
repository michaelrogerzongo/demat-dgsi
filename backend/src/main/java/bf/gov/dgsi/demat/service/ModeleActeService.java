package bf.gov.dgsi.demat.service;

import bf.gov.dgsi.demat.dossier.ChampValeur;
import bf.gov.dgsi.demat.dossier.Dossier;
import bf.gov.dgsi.demat.dossier.repo.ChampValeurRepository;
import bf.gov.dgsi.demat.dto.ModeleDocumentDto;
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
        if (demande.modeleId() != null && !demande.modeleId().equals(p.getModeleDocumentId())) {
            if (documents.utilisables(p.getOrganisation()).stream().noneMatch(d -> d.id().equals(demande.modeleId()))) {
                throw new IllegalArgumentException("Ce modèle n'appartient pas à l'organisation de la procédure.");
            }
            Set<String> codes = documents.variables(demande.modeleId());
            if (codes.isEmpty()) {
                throw new IllegalArgumentException("Ce modèle ne contient aucun code à remplir, par exemple {demandeur}. "
                        + "Ajoutez les codes dans Word, puis chargez-le à nouveau.");
            }
            exigerConnues(p, codes);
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
