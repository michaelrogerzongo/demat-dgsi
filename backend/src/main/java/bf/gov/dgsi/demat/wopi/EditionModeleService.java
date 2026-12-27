package bf.gov.dgsi.demat.wopi;

import bf.gov.dgsi.demat.acte.ModeleDocument;
import bf.gov.dgsi.demat.acte.repo.ModeleDocumentRepository;
import bf.gov.dgsi.demat.exception.RessourceIntrouvableException;
import bf.gov.dgsi.demat.procedure.Procedure;
import bf.gov.dgsi.demat.procedure.repo.ProcedureRepository;
import bf.gov.dgsi.demat.service.AuditService;
import bf.gov.dgsi.demat.service.HistoriqueService.AuteurInfo;
import bf.gov.dgsi.demat.utilisateur.Utilisateur;
import bf.gov.dgsi.demat.utilisateur.repo.UtilisateurRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** Ouverture d'un modèle dans l'éditeur, et verrou d'édition. Les droits sont vérifiés par le contrôleur. */
@Service
@Transactional(readOnly = true)
public class EditionModeleService {

    /** Ce que le frontend transmet à l'iframe Collabora. */
    public record Session(String urlEditeur, String origineEditeur, String jeton, long expireA,
                          String mode, String raison) { }

    private final ModeleDocumentRepository modeles;
    private final ProcedureRepository procedures;
    private final UtilisateurRepository utilisateurs;
    private final JetonWopiService jetons;
    private final CollaboraService collabora;
    private final AuditService audit;

    public EditionModeleService(ModeleDocumentRepository modeles, ProcedureRepository procedures,
                                UtilisateurRepository utilisateurs, JetonWopiService jetons,
                                CollaboraService collabora, AuditService audit) {
        this.modeles = modeles;
        this.procedures = procedures;
        this.utilisateurs = utilisateurs;
        this.jetons = jetons;
        this.collabora = collabora;
        this.audit = audit;
    }

    /**
     * Le mode réel peut être plus restrictif que le mode demandé : lecture seule si l'utilisateur ne gère pas
     * les modèles, si l'édition est verrouillée ou si plusieurs procédures partagent le modèle.
     */
    public Session ouvrir(UUID id, String modeDemande, boolean peutModifier, String utilisateurId) {
        ModeleDocument m = trouver(id);
        ModeAcces mode = ModeAcces.depuis(modeDemande);
        String raison = null;
        if (mode == ModeAcces.EDITION) {
            raison = raisonLectureSeule(m, peutModifier);
            if (raison != null) mode = ModeAcces.LECTURE;
        }
        JetonWopiService.JetonEmis jeton = jetons.emettre(id, utilisateurId, mode);
        String url = collabora.urlEditeur(id, mode);
        return new Session(url, CollaboraService.origine(url), jeton.valeur(), jeton.expiration().toEpochMilli(),
                mode.code(), raison);
    }

    @Transactional
    public void verrouiller(UUID id, boolean verrouille, AuteurInfo auteur) {
        ModeleDocument m = trouver(id);
        if (m.isEditionVerrouillee() == verrouille) return;
        m.setEditionVerrouillee(verrouille);
        m.setVerrouillePar(verrouille ? nom(auteur) : null);
        m.setVerrouilleLe(verrouille ? Instant.now() : null);
        modeles.save(m);
        audit.enregistrerSucces("MODELE_DOCUMENT", id, verrouille ? "VERROUILLAGE_EDITION" : "DEVERROUILLAGE_EDITION",
                AuditService.jsonObjet("verrouille", !verrouille), AuditService.jsonObjet("verrouille", verrouille), auteur);
    }

    private String raisonLectureSeule(ModeleDocument m, boolean peutModifier) {
        if (!peutModifier) return "Votre profil permet seulement de consulter ce modèle.";
        if (m.isEditionVerrouillee()) return "L'édition de ce modèle est verrouillée. Déverrouillez-la pour le modifier.";
        // Un modèle propre à sa procédure se modifie ; un modèle partagé par plusieurs procédures reste figé.
        List<String> utilisePar = procedures.findByModeleDocumentId(m.getId()).stream().map(Procedure::getLibelle).toList();
        if (utilisePar.size() > 1) {
            return "Ce modèle est partagé par « " + String.join(" », « ", utilisePar)
                    + " ». Il s'ouvre en lecture seule pour ne pas changer les autres procédures. "
                    + "Pour le modifier, créez une copie depuis la procédure concernée.";
        }
        return null;
    }

    /** Le nom complet, plutôt que l'identifiant de connexion. */
    private String nom(AuteurInfo auteur) {
        try {
            return utilisateurs.findById(UUID.fromString(auteur.id())).map(Utilisateur::getNom).orElse(auteur.nom());
        } catch (IllegalArgumentException e) {
            return auteur.nom();
        }
    }

    private ModeleDocument trouver(UUID id) {
        return modeles.findById(id).orElseThrow(() -> new RessourceIntrouvableException("Modèle de document introuvable."));
    }
}
