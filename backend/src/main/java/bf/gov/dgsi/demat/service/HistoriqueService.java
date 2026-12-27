package bf.gov.dgsi.demat.service;

import bf.gov.dgsi.demat.dossier.Dossier;
import bf.gov.dgsi.demat.dossier.HistoriqueEtat;
import bf.gov.dgsi.demat.dossier.repo.HistoriqueEtatRepository;
import bf.gov.dgsi.demat.procedure.Operation;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Étape 6.5 : unique point d'écriture de l'historique des états d'un dossier.
 *
 * L'entité HistoriqueEtat est immuable (@Immutable) : ce service n'expose donc
 * ni modification ni suppression, uniquement l'ajout et la consultation.
 */
@Service
public class HistoriqueService {

    private static final int LONGUEUR_MAX_STATUT = 30;
    private static final int LONGUEUR_MAX_AUTEUR_ID = 100;
    private static final int LONGUEUR_MAX_AUTEUR_NOM = 255;
    private static final int LONGUEUR_MAX_AUTEUR_TYPE = 20;
    private static final int LONGUEUR_MAX_IP = 45;

    /** Qui a effectué la transition, et depuis où. */
    public record AuteurInfo(String id, String nom, String type, String ipAdresse, String userAgent) {
        public static AuteurInfo of(String id, String type) {
            return new AuteurInfo(id, null, type, null, null);
        }
    }

    private final HistoriqueEtatRepository historiqueEtatRepository;

    public HistoriqueService(HistoriqueEtatRepository historiqueEtatRepository) {
        this.historiqueEtatRepository = historiqueEtatRepository;
    }

    // ------------------------------------------------------------------
    // Écriture (ajout uniquement)
    // ------------------------------------------------------------------

    /**
     * Enregistre une transition d'état.
     *
     * @param operation       opération concernée (peut être null)
     * @param ancienStatut    statut avant la transition (null pour la toute première entrée)
     * @param nouveauStatut   statut après la transition
     * @param commentaire     commentaire libre (peut être null)
     * @param metadonneesJson JSON valide ou null
     */
    @Transactional
    public HistoriqueEtat enregistrerTransition(Dossier dossier, Operation operation,
                                                String ancienStatut, String nouveauStatut,
                                                String commentaire, AuteurInfo auteur,
                                                String metadonneesJson) {
        exiger(dossier != null, "Le dossier est obligatoire.");
        exiger(auteur != null && !estVide(auteur.id()), "L'identifiant de l'auteur est obligatoire.");
        exiger(!estVide(auteur.type()), "Le type d'auteur est obligatoire.");
        exiger(!estVide(nouveauStatut), "Le nouveau statut est obligatoire.");

        String ancien = estVide(ancienStatut) ? null : ancienStatut.trim();
        String nouveau = nouveauStatut.trim();

        exiger(nouveau.length() <= LONGUEUR_MAX_STATUT,
                "Le nouveau statut dépasse " + LONGUEUR_MAX_STATUT + " caractères.");
        exiger(ancien == null || ancien.length() <= LONGUEUR_MAX_STATUT,
                "L'ancien statut dépasse " + LONGUEUR_MAX_STATUT + " caractères.");
        exiger(ancien == null || !ancien.equals(nouveau),
                "Une transition doit changer le statut (" + nouveau + " -> " + nouveau + ").");
        exiger(auteur.id().length() <= LONGUEUR_MAX_AUTEUR_ID,
                "L'identifiant de l'auteur dépasse " + LONGUEUR_MAX_AUTEUR_ID + " caractères.");
        exiger(auteur.type().length() <= LONGUEUR_MAX_AUTEUR_TYPE,
                "Le type d'auteur dépasse " + LONGUEUR_MAX_AUTEUR_TYPE + " caractères.");
        exiger(auteur.nom() == null || auteur.nom().length() <= LONGUEUR_MAX_AUTEUR_NOM,
                "Le nom de l'auteur dépasse " + LONGUEUR_MAX_AUTEUR_NOM + " caractères.");
        exiger(auteur.ipAdresse() == null || auteur.ipAdresse().length() <= LONGUEUR_MAX_IP,
                "L'adresse IP dépasse " + LONGUEUR_MAX_IP + " caractères.");

        HistoriqueEtat h = new HistoriqueEtat();
        h.setDossier(dossier);
        h.setOperation(operation);
        h.setAncienStatut(ancien);
        h.setNouveauStatut(nouveau);
        h.setCommentaire(estVide(commentaire) ? null : commentaire.trim());
        h.setMetadonneesJson(estVide(metadonneesJson) ? null : metadonneesJson.trim());
        h.setAuteurId(auteur.id().trim());
        h.setAuteurNom(auteur.nom());
        h.setAuteurType(auteur.type().trim());
        h.setIpAdresse(auteur.ipAdresse());
        h.setUserAgent(auteur.userAgent());
        // dateTransition est fixée par @PrePersist dans l'entité
        return historiqueEtatRepository.save(h);
    }

    /** Version courte : sans opération ni métadonnées. */
    @Transactional
    public HistoriqueEtat enregistrerTransition(Dossier dossier, String ancienStatut, String nouveauStatut,
                                                String commentaire, AuteurInfo auteur) {
        return enregistrerTransition(dossier, null, ancienStatut, nouveauStatut, commentaire, auteur, null);
    }

    // ------------------------------------------------------------------
    // Lecture
    // ------------------------------------------------------------------

    /** Historique d'un dossier, du plus récent au plus ancien. */
    @Transactional(readOnly = true)
    public List<HistoriqueEtat> consulterParDossier(UUID dossierId) {
        return historiqueEtatRepository.findByDossierIdOrderByDateTransitionDesc(dossierId);
    }

    /** Historique d'un dossier en ordre chronologique (du plus ancien au plus récent), pour une frise. */
    @Transactional(readOnly = true)
    public List<HistoriqueEtat> consulterChronologique(UUID dossierId) {
        List<HistoriqueEtat> liste = new ArrayList<>(
                historiqueEtatRepository.findByDossierIdOrderByDateTransitionDesc(dossierId));
        Collections.reverse(liste);
        return liste;
    }

    /** Dernière transition connue d'un dossier. */
    @Transactional(readOnly = true)
    public Optional<HistoriqueEtat> dernierEtat(UUID dossierId) {
        return historiqueEtatRepository.findByDossierIdOrderByDateTransitionDesc(dossierId)
                .stream().findFirst();
    }

    @Transactional(readOnly = true)
    public List<HistoriqueEtat> consulterParAuteur(String auteurId) {
        return historiqueEtatRepository.findByAuteurId(auteurId);
    }

    @Transactional(readOnly = true)
    public List<HistoriqueEtat> consulterParStatut(String nouveauStatut) {
        return historiqueEtatRepository.findByNouveauStatut(nouveauStatut);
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
