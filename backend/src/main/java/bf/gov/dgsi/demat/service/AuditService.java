package bf.gov.dgsi.demat.service;

import bf.gov.dgsi.demat.audit.Audit;
import bf.gov.dgsi.demat.audit.repo.AuditRepository;
import bf.gov.dgsi.demat.service.HistoriqueService.AuteurInfo;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Étape 6.6 : unique point d'écriture de la table d'audit (INSERT ONLY).
 * Aucune méthode de modification ni de suppression n'est exposée.
 */
@Service
public class AuditService {

    private static final int MAX_ENTITE_TYPE = 50;
    private static final int MAX_ACTION = 30;
    private static final int MAX_AUTEUR_ID = 100;
    private static final int MAX_AUTEUR_NOM = 255;
    private static final int MAX_AUTEUR_TYPE = 20;
    private static final int MAX_IP = 45;
    private static final int MAX_SESSION = 100;
    private static final int MAX_CORRELATION = 100;

    /**
     * Événement d'audit complet.
     *
     * @param ancienneValeurJson JSON valide ou null (utiliser {@link #jsonObjet(Object...)})
     * @param nouvelleValeurJson JSON valide ou null
     */
    public record AuditEvent(String entiteType, UUID entiteId, String action,
                             String ancienneValeurJson, String nouvelleValeurJson,
                             AuteurInfo auteur, boolean succes, String messageErreur,
                             String sessionId, String correlationId) {
    }

    private final AuditRepository auditRepository;

    public AuditService(AuditRepository auditRepository) {
        this.auditRepository = auditRepository;
    }

    // ------------------------------------------------------------------
    // Écriture (ajout uniquement)
    // ------------------------------------------------------------------

    @Transactional
    public Audit enregistrer(AuditEvent e) {
        exiger(e != null, "L'événement d'audit est obligatoire.");
        exiger(!estVide(e.entiteType()), "Le type d'entité est obligatoire.");
        exiger(e.entiteType().trim().length() <= MAX_ENTITE_TYPE,
                "Le type d'entité dépasse " + MAX_ENTITE_TYPE + " caractères.");
        exiger(e.entiteId() != null, "L'identifiant de l'entité est obligatoire.");
        exiger(!estVide(e.action()), "L'action est obligatoire.");
        exiger(e.action().trim().length() <= MAX_ACTION,
                "L'action dépasse " + MAX_ACTION + " caractères.");

        AuteurInfo a = e.auteur();
        exiger(a != null && !estVide(a.id()), "L'identifiant de l'auteur est obligatoire.");
        exiger(!estVide(a.type()), "Le type d'auteur est obligatoire.");
        exiger(a.id().trim().length() <= MAX_AUTEUR_ID,
                "L'identifiant de l'auteur dépasse " + MAX_AUTEUR_ID + " caractères.");
        exiger(a.type().trim().length() <= MAX_AUTEUR_TYPE,
                "Le type d'auteur dépasse " + MAX_AUTEUR_TYPE + " caractères.");
        exiger(a.nom() == null || a.nom().length() <= MAX_AUTEUR_NOM,
                "Le nom de l'auteur dépasse " + MAX_AUTEUR_NOM + " caractères.");
        exiger(a.ipAdresse() == null || a.ipAdresse().length() <= MAX_IP,
                "L'adresse IP dépasse " + MAX_IP + " caractères.");
        exiger(e.sessionId() == null || e.sessionId().length() <= MAX_SESSION,
                "L'identifiant de session dépasse " + MAX_SESSION + " caractères.");
        exiger(e.correlationId() == null || e.correlationId().length() <= MAX_CORRELATION,
                "L'identifiant de corrélation dépasse " + MAX_CORRELATION + " caractères.");

        Audit audit = new Audit();
        audit.setEntiteType(e.entiteType().trim());
        audit.setEntiteId(e.entiteId());
        audit.setAction(e.action().trim());
        audit.setAncienneValeurJson(estVide(e.ancienneValeurJson()) ? null : e.ancienneValeurJson().trim());
        audit.setNouvelleValeurJson(estVide(e.nouvelleValeurJson()) ? null : e.nouvelleValeurJson().trim());
        audit.setAuteurId(a.id().trim());
        audit.setAuteurNom(a.nom());
        audit.setAuteurType(a.type().trim());
        audit.setIpAdresse(a.ipAdresse());
        audit.setUserAgent(a.userAgent());
        audit.setSessionId(e.sessionId());
        audit.setCorrelationId(e.correlationId());
        audit.setSucces(e.succes());
        audit.setMessageErreur(estVide(e.messageErreur()) ? null : e.messageErreur());
        // dateAction est fixée par @PrePersist dans l'entité
        return auditRepository.save(audit);
    }

    /** Raccourci : action réussie. */
    @Transactional
    public Audit enregistrerSucces(String entiteType, UUID entiteId, String action,
                                   String ancienneValeurJson, String nouvelleValeurJson,
                                   AuteurInfo auteur) {
        return enregistrer(new AuditEvent(entiteType, entiteId, action,
                ancienneValeurJson, nouvelleValeurJson, auteur, true, null, null, null));
    }

    /**
     * Raccourci : action échouée.
     * S'exécute dans sa propre transaction : l'échec reste tracé même si la transaction
     * métier appelante est annulée (rollback).
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public Audit enregistrerEchec(String entiteType, UUID entiteId, String action,
                                  String messageErreur, AuteurInfo auteur) {
        return enregistrer(new AuditEvent(entiteType, entiteId, action,
                null, null, auteur, false, messageErreur, null, null));
    }

    // ------------------------------------------------------------------
    // Lecture (du plus récent au plus ancien)
    // ------------------------------------------------------------------

    @Transactional(readOnly = true)
    public List<Audit> consulterParEntite(String entiteType, UUID entiteId) {
        return auditRepository.findByEntiteTypeAndEntiteIdOrderByDateActionDesc(entiteType, entiteId);
    }

    @Transactional(readOnly = true)
    public List<Audit> consulterParAuteur(String auteurId) {
        return auditRepository.findByAuteurIdOrderByDateActionDesc(auteurId);
    }

    @Transactional(readOnly = true)
    public List<Audit> consulterParAction(String action) {
        return auditRepository.findByActionOrderByDateActionDesc(action);
    }

    /** Entrées dont la date d'action est comprise entre debut et fin (bornes incluses). */
    @Transactional(readOnly = true)
    public List<Audit> consulterParPeriode(Instant debut, Instant fin) {
        exiger(debut != null && fin != null, "Les dates de début et de fin sont obligatoires.");
        exiger(!debut.isAfter(fin), "La date de début doit précéder la date de fin.");
        return auditRepository.findByDateActionBetweenOrderByDateActionDesc(debut, fin);
    }

    // ------------------------------------------------------------------
    // Construction JSON sûre (sans dépendance externe)
    // ------------------------------------------------------------------

    /**
     * Construit un objet JSON à partir de paires clé/valeur :
     * {@code jsonObjet("statut", "EN_COURS", "commentaire", null)}
     * donne {@code {"statut":"EN_COURS","commentaire":null}}.
     * Les chaînes sont échappées ; nombres et booléens sont écrits tels quels.
     */
    public static String jsonObjet(Object... clesValeurs) {
        exiger(clesValeurs.length % 2 == 0, "jsonObjet attend des paires clé/valeur.");
        StringBuilder sb = new StringBuilder("{");
        for (int i = 0; i < clesValeurs.length; i += 2) {
            if (i > 0) {
                sb.append(',');
            }
            sb.append(jsonString(String.valueOf(clesValeurs[i])))
                    .append(':')
                    .append(jsonValeur(clesValeurs[i + 1]));
        }
        return sb.append('}').toString();
    }

    /** Encode une chaîne en littéral JSON (guillemets, antislash, caractères de contrôle échappés). */
    public static String jsonString(String s) {
        StringBuilder sb = new StringBuilder("\"");
        for (char c : s.toCharArray()) {
            switch (c) {
                case '"' -> sb.append("\\\"");
                case '\\' -> sb.append("\\\\");
                case '\n' -> sb.append("\\n");
                case '\r' -> sb.append("\\r");
                case '\t' -> sb.append("\\t");
                default -> {
                    if (c < 0x20) {
                        sb.append(String.format("\\u%04x", (int) c));
                    } else {
                        sb.append(c);
                    }
                }
            }
        }
        return sb.append('"').toString();
    }

    private static String jsonValeur(Object v) {
        if (v == null) {
            return "null";
        }
        if ((v instanceof Double || v instanceof Float) && !Double.isFinite(((Number) v).doubleValue())) {
            return "null"; // NaN et Infinity n'existent pas en JSON
        }
        if (v instanceof Number || v instanceof Boolean) {
            return v.toString();
        }
        return jsonString(v.toString());
    }

    // ------------------------------------------------------------------

    private static boolean estVide(String s) {
        return s == null || s.isBlank();
    }

    private static void exiger(boolean condition, String message) {
        if (!condition) {
            throw new IllegalArgumentException(message);
        }
    }
}
