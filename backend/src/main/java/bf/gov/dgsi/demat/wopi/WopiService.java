package bf.gov.dgsi.demat.wopi;

import bf.gov.dgsi.demat.acte.ModeleDocument;
import bf.gov.dgsi.demat.acte.repo.ModeleDocumentRepository;
import bf.gov.dgsi.demat.procedure.repo.ProcedureRepository;
import bf.gov.dgsi.demat.service.AuditService;
import bf.gov.dgsi.demat.service.HistoriqueService.AuteurInfo;
import bf.gov.dgsi.demat.utilisateur.Utilisateur;
import bf.gov.dgsi.demat.utilisateur.repo.UtilisateurRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/**
 * L'hôte WOPI : ce que Collabora appelle pour lire et enregistrer un modèle.
 * Toutes les décisions de droits sont prises ici, jamais dans l'éditeur ni dans l'écran.
 */
@Service
@Transactional(readOnly = true)
public class WopiService {

    public record Contenu(String nomFichier, byte[] octets, int version) { }

    private static final String ENTITE = "MODELE_DOCUMENT";
    /** Code de Collabora : « le document a changé depuis son ouverture », il propose alors de choisir. */
    static final int CONFLIT_COLLABORA = 1010;

    private final ModeleDocumentRepository modeles;
    private final ProcedureRepository procedures;
    private final UtilisateurRepository utilisateurs;
    private final JetonWopiService jetons;
    private final AuditService audit;
    private final String originePostMessage;
    private final Clock horloge;

    @Autowired
    public WopiService(ModeleDocumentRepository modeles, ProcedureRepository procedures, UtilisateurRepository utilisateurs,
                       JetonWopiService jetons, AuditService audit,
                       @Value("${demat.wopi.origine-postmessage:http://localhost:4200}") String originePostMessage) {
        this(modeles, procedures, utilisateurs, jetons, audit, originePostMessage, Clock.systemUTC());
    }

    WopiService(ModeleDocumentRepository modeles, ProcedureRepository procedures, UtilisateurRepository utilisateurs,
                JetonWopiService jetons, AuditService audit, String originePostMessage, Clock horloge) {
        this.modeles = modeles;
        this.procedures = procedures;
        this.utilisateurs = utilisateurs;
        this.jetons = jetons;
        this.audit = audit;
        this.originePostMessage = originePostMessage;
        this.horloge = horloge;
    }

    /** CheckFileInfo : métadonnées du fichier et droits de la session. */
    public Map<String, Object> informations(UUID id, String valeurJeton) {
        JetonWopiService.Jeton jeton = verifier(valeurJeton, id);
        Utilisateur u = utilisateur(jeton);
        ModeleDocument m = trouver(id);
        boolean ecriture = peutEcrire(jeton, m);
        Map<String, Object> info = new LinkedHashMap<>();
        info.put("BaseFileName", m.getFichierNom());
        info.put("Size", m.getFichierDonnees().length);
        info.put("Version", Integer.toString(m.getNumeroVersion()));
        info.put("LastModifiedTime", m.getDateModification().toString());
        info.put("OwnerId", m.getOrganisation().getId().toString());
        info.put("UserId", u.getId().toString());
        info.put("UserFriendlyName", u.getNom());
        info.put("UserCanWrite", ecriture);
        info.put("ReadOnly", !ecriture);
        info.put("UserCanNotWriteRelative", true); // pas d'« Enregistrer sous » vers le serveur
        info.put("UserCanRename", false);
        info.put("SupportsUpdate", true);
        info.put("SupportsLocks", false);
        info.put("SupportsRename", false);
        info.put("PostMessageOrigin", originePostMessage);
        info.put("DisableExport", !ecriture); // en lecture seule, pas d'export du modèle
        return info;
    }

    /** GetFile : le fichier actuel. */
    public Contenu lire(UUID id, String valeurJeton) {
        utilisateur(verifier(valeurJeton, id));
        ModeleDocument m = trouver(id);
        return new Contenu(m.getFichierNom(), m.getFichierDonnees(), m.getNumeroVersion());
    }

    /** PutFile : remplace le fichier, si la session peut écrire et si personne ne l'a changé entre-temps. */
    @Transactional
    public Map<String, Object> ecrire(UUID id, String valeurJeton, byte[] octets, String horodatage,
                                      String ip, String navigateur) {
        JetonWopiService.Jeton jeton = verifier(valeurJeton, id);
        Utilisateur u = utilisateur(jeton);
        ModeleDocument m = modeles.trouverPourEcriture(id)
                .orElseThrow(() -> new WopiException(404, "Modèle introuvable."));
        if (!peutEcrire(jeton, m)) throw new WopiException(403, raisonRefus(jeton, m));
        if (horodatage != null && !horodatage.isBlank() && !horodatage.equals(m.getDateModification().toString())) {
            throw new WopiException(409, "Le modèle a changé depuis son ouverture.", Map.of("COOLStatusCode", CONFLIT_COLLABORA));
        }
        // On enregistre l'archive reconstruite par le contrôle, jamais le fichier reçu tel quel.
        byte[] propre = ValidateurDocx.valider(octets);

        int avant = m.getNumeroVersion();
        // Au milliseconde près, et toujours après la précédente : la date sert à détecter les conflits.
        Instant maintenant = horloge.instant().truncatedTo(ChronoUnit.MILLIS);
        Instant precedente = m.getDateModification();
        m.setDateModification(maintenant.isAfter(precedente) ? maintenant : precedente.truncatedTo(ChronoUnit.MILLIS).plusMillis(1));
        m.setFichierDonnees(propre);
        m.setNumeroVersion(avant + 1);
        m.setModifiePar(u.getNom());
        modeles.save(m);
        audit.enregistrerSucces(ENTITE, id, "MODIFICATION_EDITEUR",
                AuditService.jsonObjet("version", avant),
                AuditService.jsonObjet("version", m.getNumeroVersion(), "taille", propre.length),
                new AuteurInfo(u.getId().toString(), u.getNom(), "AGENT", ip, navigateur));
        return Map.of("LastModifiedTime", m.getDateModification().toString());
    }

    // ------------------------------------------------------------------

    private boolean peutEcrire(JetonWopiService.Jeton jeton, ModeleDocument m) {
        return jeton.mode() == ModeAcces.EDITION && !m.isEditionVerrouillee() && !partage(m.getId());
    }

    private String raisonRefus(JetonWopiService.Jeton jeton, ModeleDocument m) {
        if (m.isEditionVerrouillee()) return "Modèle verrouillé : enregistrement refusé.";
        if (jeton.mode() != ModeAcces.EDITION) return "Session en lecture seule : enregistrement refusé.";
        return "Modèle partagé par plusieurs procédures : enregistrement refusé.";
    }

    /** Un modèle partagé par plusieurs procédures ne se modifie pas : on en crée une copie par procédure. */
    private boolean partage(UUID id) {
        return procedures.findByModeleDocumentId(id).size() > 1;
    }

    private JetonWopiService.Jeton verifier(String valeur, UUID id) {
        return jetons.verifier(valeur, id).orElseThrow(() -> new WopiException(401, "Jeton invalide ou expiré."));
    }

    /** Un compte désactivé depuis l'ouverture de l'éditeur perd l'accès. */
    private Utilisateur utilisateur(JetonWopiService.Jeton jeton) {
        try {
            return utilisateurs.findById(UUID.fromString(jeton.utilisateurId()))
                    .filter(u -> Boolean.TRUE.equals(u.getActif()))
                    .orElseThrow(() -> new WopiException(401, "Compte inconnu ou désactivé."));
        } catch (IllegalArgumentException e) {
            throw new WopiException(401, "Compte inconnu.");
        }
    }

    private ModeleDocument trouver(UUID id) {
        return modeles.findById(id).orElseThrow(() -> new WopiException(404, "Modèle introuvable."));
    }
}
