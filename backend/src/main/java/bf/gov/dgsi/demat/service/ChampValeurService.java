package bf.gov.dgsi.demat.service;

import bf.gov.dgsi.demat.dossier.ChampValeur;
import bf.gov.dgsi.demat.dossier.Dossier;
import bf.gov.dgsi.demat.dossier.repo.ChampValeurRepository;
import bf.gov.dgsi.demat.procedure.Champ;
import bf.gov.dgsi.demat.procedure.Validation;
import bf.gov.dgsi.demat.procedure.Champ.TypeChamp;
import bf.gov.dgsi.demat.procedure.Operation;
import bf.gov.dgsi.demat.procedure.repo.ChampRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;
import java.util.stream.Collectors;

/**
 * Étape 6.4 : sauvegarde et lecture des valeurs de champs d'un dossier,
 * avec validation selon la définition du champ (type, regex, options, obligatoire).
 */
@Service
public class ChampValeurService {

    private static final long TAILLE_MAX_FICHIER = 10L * 1024 * 1024; // aligné sur spring.servlet.multipart.max-file-size
    private static final Pattern EMAIL = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");
    private static final Pattern TELEPHONE = Pattern.compile("^\\+?[0-9 .\\-()]{8,20}$");
    private static final JsonMapper JSON = new JsonMapper();

    private final ChampValeurRepository champValeurRepository;
    private final ChampRepository champRepository;

    public ChampValeurService(ChampValeurRepository champValeurRepository,
                              ChampRepository champRepository) {
        this.champValeurRepository = champValeurRepository;
        this.champRepository = champRepository;
    }

    // ------------------------------------------------------------------
    // Écriture
    // ------------------------------------------------------------------

    /**
     * Sauvegarde la valeur d'un champ (création ou mise à jour).
     * Une valeur vide efface la valeur existante si le champ est facultatif.
     *
     * @return la valeur enregistrée, ou {@code null} si la valeur était vide (champ facultatif)
     */
    @Transactional
    public ChampValeur sauvegarderValeur(Dossier dossier, Champ champ, String valeurBrute, String auteur) {
        String erreur = valider(champ, valeurBrute);
        if (erreur != null) {
            throw new ChampValidationException(List.of(erreur));
        }
        return enregistrer(dossier, champ, valeurBrute, auteur);
    }

    /**
     * Sauvegarde plusieurs valeurs d'une opération, indexées par code de champ.
     * Tout est validé avant la moindre écriture : en cas d'erreur, rien n'est enregistré.
     *
     * @param verifierObligatoires false pour un enregistrement de brouillon (saisie partielle),
     *                             true au moment de valider l'opération
     */
    @Transactional
    public List<ChampValeur> sauvegarderValeurs(Dossier dossier, Operation operation,
                                                Map<String, String> valeursParCode,
                                                String auteur, boolean verifierObligatoires) {
        List<Champ> champs = champRepository.findByOperationOrderByOrdre(operation);
        Map<String, Champ> parCode = champs.stream()
                .collect(Collectors.toMap(Champ::getCode, c -> c, (a, b) -> a));

        List<String> erreurs = new ArrayList<>();
        for (String code : valeursParCode.keySet()) {
            if (!parCode.containsKey(code)) {
                erreurs.add("Champ inconnu pour cette opération : " + code);
            }
        }

        List<Champ> aEnregistrer = new ArrayList<>();
        for (Champ champ : champs) {
            if (!Boolean.TRUE.equals(champ.getActive())) {
                continue;
            }
            if (valeursParCode.containsKey(champ.getCode())) {
                String erreur = valider(champ, valeursParCode.get(champ.getCode()));
                if (erreur != null) {
                    erreurs.add(erreur);
                } else {
                    aEnregistrer.add(champ);
                }
            } else if (verifierObligatoires
                    && Boolean.TRUE.equals(champ.getEstObligatoire())
                    && champValeurRepository.findByDossierIdAndChampIdAndCouranteTrue(dossier.getId(), champ.getId()).isEmpty()) {
                erreurs.add("Le champ « " + champ.getLibelle() + " » est obligatoire.");
            }
        }

        if (!erreurs.isEmpty()) {
            throw new ChampValidationException(erreurs);
        }

        List<ChampValeur> resultat = new ArrayList<>();
        for (Champ champ : aEnregistrer) {
            ChampValeur cv = enregistrer(dossier, champ, valeursParCode.get(champ.getCode()), auteur);
            if (cv != null) {
                resultat.add(cv);
            }
        }
        return resultat;
    }

    /** Sauvegarde un fichier pour un champ de type FICHIER. */
    @Transactional
    public ChampValeur sauvegarderFichier(Dossier dossier, Champ champ, String nom,
                                          String type, byte[] donnees, String auteur) {
        List<String> erreurs = new ArrayList<>();
        if (champ.getTypeChamp() != TypeChamp.FICHIER) {
            erreurs.add("Le champ « " + champ.getLibelle() + " » n'est pas un champ fichier.");
        }
        if (nom == null || nom.isBlank()) {
            erreurs.add("Le nom du fichier est obligatoire.");
        }
        if (donnees == null || donnees.length == 0) {
            erreurs.add("Le fichier est vide.");
        } else if (donnees.length > TAILLE_MAX_FICHIER) {
            erreurs.add("Le fichier dépasse la taille maximale de 10 Mo.");
        }
        if (!erreurs.isEmpty()) {
            throw new ChampValidationException(erreurs);
        }

        // Bulk UPDATE : passe toutes les courantes existantes à courante=false.
        // Evite la violation de l'index unique partiel "uk_champ_valeurs_courante"
        // (l'INSERT de la nouvelle valeur pouvait partir avant l'UPDATE dans la meme
        // transaction Hibernate -- bug confirme session 20 E2E).
        champValeurRepository.historiser(dossier.getId(), champ.getId());

        // Nouvelle ligne courante=true
        ChampValeur cv = new ChampValeur();
        cv.setDossier(dossier);
        cv.setChamp(champ);
        cv.setOperation(champ.getOperation());
        cv.setCourante(true);
        cv.setFichierNom(nom.trim());
        cv.setFichierType(type);
        cv.setFichierTaille((long) donnees.length);
        cv.setFichierDonnees(donnees);
        cv.setModifiePar(auteur);
        return champValeurRepository.save(cv);
    }

    // ------------------------------------------------------------------
    // Lecture
    // ------------------------------------------------------------------

    @Transactional(readOnly = true)
    public List<ChampValeur> lireValeurs(Dossier dossier) {
        return champValeurRepository.findByDossierIdAndCouranteTrue(dossier.getId());
    }

    @Transactional(readOnly = true)
    public List<ChampValeur> lireValeursOperation(Dossier dossier, Operation operation) {
        return champValeurRepository.findByDossierIdAndCouranteTrue(dossier.getId()).stream()
                .filter(v -> v.getOperation().getId().equals(operation.getId()))
                .collect(Collectors.toList());
    }

    /**
     * Vérifie que tous les champs obligatoires et actifs de l'opération ont une valeur.
     * À appeler avant une transition d'état.
     */
    @Transactional(readOnly = true)
    public void validerCompletude(Dossier dossier, Operation operation) {
        List<Champ> champs = champRepository.findByOperationOrderByOrdre(operation);
        Set<UUID> remplis = champValeurRepository.findByDossierIdAndCouranteTrue(dossier.getId()).stream()
                .map(v -> v.getChamp().getId())
                .collect(Collectors.toSet());

        List<String> erreurs = new ArrayList<>();
        for (Champ champ : champs) {
            if (Boolean.TRUE.equals(champ.getActive())
                    && Boolean.TRUE.equals(champ.getEstObligatoire())
                    && !remplis.contains(champ.getId())) {
                erreurs.add("Le champ « " + champ.getLibelle() + " » est obligatoire.");
            }
        }
        if (!erreurs.isEmpty()) {
            throw new ChampValidationException(erreurs);
        }
    }

    // ------------------------------------------------------------------
    // Validation
    // ------------------------------------------------------------------

    /** @return un message d'erreur, ou null si la valeur est acceptable. */
    private String valider(Champ champ, String valeurBrute) {
        String v = valeurBrute == null ? "" : valeurBrute.trim();
        String libelle = champ.getLibelle();

        if (v.isEmpty()) {
            return Boolean.TRUE.equals(champ.getEstObligatoire())
                    ? "Le champ « " + libelle + " » est obligatoire."
                    : null;
        }

        if (champ.getTypeChamp() == TypeChamp.FICHIER) {
            return "Le champ « " + libelle + " » est un fichier : utiliser sauvegarderFichier.";
        }

        if (champ.getTypeChamp() == TypeChamp.CASES) {
            List<String> choix = lireTableau(v);
            if (choix == null) {
                return "Le champ « " + libelle + " » attend une liste de valeurs.";
            }
            if (choix.isEmpty()) {
                return Boolean.TRUE.equals(champ.getEstObligatoire())
                        ? "Cochez au moins une valeur pour « " + libelle + " »." : null;
            }
            return extraireOptions(champ.getOptionsJson()).containsAll(choix)
                    ? null : "Une valeur cochée pour « " + libelle + " » n'est pas proposée.";
        }

        for (Validation validation : champ.getValidations()) {
            String erreur = appliquerValidation(champ, validation, v);
            if (erreur != null) {
                return erreur;
            }
        }

        return switch (champ.getTypeChamp()) {
            case TEXTE, FICHIER, CASES -> null;
            case NOMBRE -> parseNombre(v) == null
                    ? "Le champ « " + libelle + " » doit être un nombre." : null;
            case MONTANT -> {
                BigDecimal montant = parseNombre(v);
                if (montant == null) {
                    yield "Le champ « " + libelle + " » doit être un montant valide.";
                }
                yield montant.signum() < 0
                        ? "Le champ « " + libelle + " » ne peut pas être négatif." : null;
            }
            case DATE -> parseDate(v) == null
                    ? "Le champ « " + libelle + " » doit être une date au format AAAA-MM-JJ." : null;
            case BOOLEAN -> (v.equalsIgnoreCase("true") || v.equalsIgnoreCase("false"))
                    ? null : "Le champ « " + libelle + " » doit valoir true ou false.";
            case LISTE -> extraireOptions(champ.getOptionsJson()).contains(v)
                    ? null : "La valeur du champ « " + libelle + " » n'est pas dans la liste autorisée.";
            case EMAIL -> EMAIL.matcher(v).matches()
                    ? null : "Le champ « " + libelle + " » doit être une adresse e-mail valide.";
            case TELEPHONE -> TELEPHONE.matcher(v).matches()
                    ? null : "Le champ « " + libelle + " » doit être un numéro de téléphone valide.";
        };
    }

    /** Applique une règle typée. @return message d'erreur, ou null si la valeur passe. */
    private String appliquerValidation(Champ champ, Validation validation, String v) {
        String message = validation.getMessage();
        boolean hasMessage = message != null && !message.isBlank();
        String libelle = champ.getLibelle();
        Validation.TypeValidation type = validation.getType();
        String p = validation.getParametre();

        switch (type) {
            case REGEX -> {
                try {
                    if (!Pattern.matches(p, v)) {
                        return hasMessage ? message
                                : "La valeur du champ « " + libelle + " » a un format invalide.";
                    }
                } catch (PatternSyntaxException e) {
                    throw new IllegalStateException(
                            "Expression régulière invalide dans le catalogue pour le champ "
                                    + champ.getCode(), e);
                }
                return null;
            }
            case LONGUEUR_MIN -> {
                int min = Integer.parseInt(p);
                if (v.length() < min) {
                    return hasMessage ? message
                            : "Le champ « " + libelle + " » doit comporter au moins "
                                    + min + " caractères.";
                }
                return null;
            }
            case LONGUEUR_MAX -> {
                int max = Integer.parseInt(p);
                if (v.length() > max) {
                    return hasMessage ? message
                            : "Le champ « " + libelle + " » ne peut pas dépasser "
                                    + max + " caractères.";
                }
                return null;
            }
            case DATE_MIN -> {
                LocalDate min = parseDateParam(p);
                LocalDate value = parseDate(v);
                if (value == null) return null;
                if (value.isBefore(min)) {
                    return hasMessage ? message
                            : "La date du champ « " + libelle
                                    + " » est antérieure à la date minimale.";
                }
                return null;
            }
            case DATE_MAX -> {
                LocalDate max = parseDateParam(p);
                LocalDate value = parseDate(v);
                if (value == null) return null;
                if (value.isAfter(max)) {
                    return hasMessage ? message
                            : "La date du champ « " + libelle
                                    + " » est postérieure à la date maximale.";
                }
                return null;
            }
            case VALEUR_MIN -> {
                BigDecimal min = new BigDecimal(p);
                BigDecimal value = parseNombre(v);
                if (value == null) return null;
                if (value.compareTo(min) < 0) {
                    return hasMessage ? message
                            : "La valeur du champ « " + libelle + " » est inférieure au minimum.";
                }
                return null;
            }
            case VALEUR_MAX -> {
                BigDecimal max = new BigDecimal(p);
                BigDecimal value = parseNombre(v);
                if (value == null) return null;
                if (value.compareTo(max) > 0) {
                    return hasMessage ? message
                            : "La valeur du champ « " + libelle + " » est supérieure au maximum.";
                }
                return null;
            }
            default -> throw new IllegalStateException("Type de validation non géré : " + type);
        }
    }

    private LocalDate parseDateParam(String p) {
        if ("aujourd'hui".equalsIgnoreCase(p)) return LocalDate.now();
        return LocalDate.parse(p);
    }

    private BigDecimal parseNombre(String v) {
        try {
            return new BigDecimal(v.replace(',', '.'));
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private LocalDate parseDate(String v) {
        try {
            return LocalDate.parse(v);
        } catch (DateTimeParseException e) {
            return null;
        }
    }

    private List<String> extraireOptions(String optionsJson) {
        List<String> options = new ArrayList<>();
        List<String> lues = optionsJson == null ? null : lireTableau(optionsJson);
        if (lues != null) {
            options.addAll(lues);
        }
        return options;
    }

    /** Lit un tableau JSON de chaînes. @return null si le texte n'en est pas un. */
    private static List<String> lireTableau(String json) {
        try {
            return List.of(JSON.readValue(json, String[].class));
        } catch (JacksonException | NullPointerException e) {
            return null;
        }
    }

    // ------------------------------------------------------------------
    // Persistance (suppose la valeur déjà validée)
    // ------------------------------------------------------------------

    private ChampValeur enregistrer(Dossier dossier, Champ champ, String valeurBrute, String auteur) {
        String v = valeurBrute == null ? "" : valeurBrute.trim();

        // Bulk UPDATE : passe toutes les courantes existantes à courante=false.
        // Evite la violation de l'index unique partiel "uk_champ_valeurs_courante"
        // (bug confirme session 20 E2E).
        champValeurRepository.historiser(dossier.getId(), champ.getId());

        List<String> choix = List.of();
        if (champ.getTypeChamp() == TypeChamp.CASES && !v.isEmpty()) {
            Set<String> coches = Set.copyOf(lireTableau(v));
            // Ordre du catalogue, sans doublon
            choix = extraireOptions(champ.getOptionsJson()).stream().filter(coches::contains).toList();
            v = String.join(", ", choix);
        }

        if (v.isEmpty()) {
            // Vidage : rien de nouveau, mais l'historique est conservé (aucune courante)
            return null;
        }

        // Nouvelle ligne courante=true
        ChampValeur cv = new ChampValeur();
        cv.setDossier(dossier);
        cv.setChamp(champ);
        cv.setOperation(champ.getOperation());
        cv.setCourante(true);

        switch (champ.getTypeChamp()) {
            case NOMBRE, MONTANT -> cv.setValeurNombre(parseNombre(v));
            case DATE -> cv.setValeurDate(parseDate(v));
            case BOOLEAN -> cv.setValeurBoolean(Boolean.parseBoolean(v));
            case CASES -> {
                cv.setValeurText(v); // lisible tel quel à l'écran
                cv.setValeurJson(ContenuVersionAdminService.jsonListe(choix));
            }
            default -> cv.setValeurText(v);
        }

        cv.setModifiePar(auteur);
        return champValeurRepository.save(cv);
    }

}
