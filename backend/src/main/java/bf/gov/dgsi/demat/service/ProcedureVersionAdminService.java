package bf.gov.dgsi.demat.service;

import bf.gov.dgsi.demat.dossier.repo.DossierVersionUsageRepository;
import bf.gov.dgsi.demat.dto.ProcedureVersionAdminDto;
import bf.gov.dgsi.demat.exception.ConflitException;
import bf.gov.dgsi.demat.exception.RessourceIntrouvableException;
import bf.gov.dgsi.demat.procedure.Champ;
import bf.gov.dgsi.demat.procedure.Operation;
import bf.gov.dgsi.demat.procedure.Validation;
import bf.gov.dgsi.demat.procedure.Procedure;
import bf.gov.dgsi.demat.procedure.StatutProcedure;
import bf.gov.dgsi.demat.procedure.StatutVersion;
import bf.gov.dgsi.demat.procedure.ProcedureVersion;
import bf.gov.dgsi.demat.procedure.repo.ChampRepository;
import bf.gov.dgsi.demat.procedure.OperationDocumentExige;
import bf.gov.dgsi.demat.procedure.OperationIntervenant;
import bf.gov.dgsi.demat.procedure.repo.OperationDocumentExigeRepository;
import bf.gov.dgsi.demat.procedure.repo.OperationIntervenantRepository;
import bf.gov.dgsi.demat.procedure.repo.OperationRepository;
import bf.gov.dgsi.demat.procedure.repo.ProcedureRepository;
import bf.gov.dgsi.demat.procedure.repo.ProcedureVersionRepository;
import bf.gov.dgsi.demat.service.HistoriqueService.AuteurInfo;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Administration des versions d'une procédure.
 * Règles : une nouvelle version copie la précédente (opérations et champs) et naît inactive ;
 * une version utilisée par au moins un dossier n'est plus modifiable ; une seule version
 * active par procédure ; aucune suppression.
 */
@Service
public class ProcedureVersionAdminService {

    static final String ENTITE = "PROCEDURE_VERSION";

    private final ProcedureRepository procedureRepository;
    private final ProcedureVersionRepository versionRepository;
    private final OperationRepository operationRepository;
    private final ChampRepository champRepository;
    private final DossierVersionUsageRepository usageRepository;
    private final AuditService auditService;
    private final OperationIntervenantRepository intervenantRepository;
    private final OperationDocumentExigeRepository documentExigeRepository;
    private final ModeleActeService modelesActe;

    public ProcedureVersionAdminService(ProcedureRepository procedureRepository,
                                        ProcedureVersionRepository versionRepository,
                                        OperationRepository operationRepository,
                                        ChampRepository champRepository,
                                        DossierVersionUsageRepository usageRepository,
                                        AuditService auditService,
                                        OperationIntervenantRepository intervenantRepository,
                                        OperationDocumentExigeRepository documentExigeRepository,
                                        ModeleActeService modelesActe) {
        this.modelesActe = modelesActe;
        this.procedureRepository = procedureRepository;
        this.versionRepository = versionRepository;
        this.operationRepository = operationRepository;
        this.champRepository = champRepository;
        this.usageRepository = usageRepository;
        this.auditService = auditService;
        this.intervenantRepository = intervenantRepository;
        this.documentExigeRepository = documentExigeRepository;
    }

    // ------------------------------------------------------------------
    // Lecture
    // ------------------------------------------------------------------

    @Transactional(readOnly = true)
    public List<ProcedureVersionAdminDto.Vue> lister(String codeProcedure) {
        Procedure p = trouverProcedure(codeProcedure);
        List<ProcedureVersionAdminDto.Vue> vues = new ArrayList<>();
        for (ProcedureVersion v : versionRepository.findByProcedureOrderByVersionNumero(p)) {
            vues.add(vue(p, v, estUtilisee(v), compterOperations(v)));
        }
        return vues;
    }

    @Transactional(readOnly = true)
    public ProcedureVersionAdminDto.Vue consulter(String codeProcedure, int numero) {
        Procedure p = trouverProcedure(codeProcedure);
        ProcedureVersion v = trouverVersion(p, numero);
        return vue(p, v, estUtilisee(v), compterOperations(v));
    }

    // ------------------------------------------------------------------
    // Écriture
    // ------------------------------------------------------------------

    /**
     * Point d'entrée de toute modification du circuit : rend le brouillon en cours, ou en ouvre un,
     * numéroté automatiquement et copié de la dernière version. Celle-ci reste en vigueur
     * jusqu'à la publication du brouillon, qui l'archive.
     */
    @Transactional
    @CacheEvict(cacheNames = {"procedures", "procedureVersions", "operationsByVersion", "champsByOperation"}, allEntries = true)
    public ProcedureVersionAdminDto.Vue ouvrirBrouillon(String codeProcedure, AuteurInfo auteur) {
        Procedure p = trouverProcedure(codeProcedure);
        List<ProcedureVersion> versions = versionRepository.findByProcedureOrderByVersionNumero(p);
        for (ProcedureVersion v : versions) {
            if (v.getStatut() == StatutVersion.BROUILLON) {
                return vue(p, v, estUtilisee(v), compterOperations(v));
            }
        }
        int numero = versions.isEmpty() ? 0 : versions.get(versions.size() - 1).getVersionNumero() + 1;
        return creer(codeProcedure, new ProcedureVersionAdminDto.Creation(
                "Version " + numero, null, LocalDate.now(), null), auteur);
    }

    /** Crée la version suivante en copiant la dernière version (opérations et champs inclus). */
    @Transactional
    @CacheEvict(cacheNames = {"procedures", "procedureVersions", "operationsByVersion", "champsByOperation"}, allEntries = true)
    public ProcedureVersionAdminDto.Vue creer(String codeProcedure,
                                              ProcedureVersionAdminDto.Creation demande,
                                              AuteurInfo auteur) {
        if (demande == null) {
            throw new IllegalArgumentException("La demande est obligatoire.");
        }
        Procedure p = trouverProcedure(codeProcedure);
        String libelle = exigerTexte(demande.libelle(), "Le libellé est obligatoire.");
        LocalDate debut = demande.dateDebutValidite();
        if (debut == null) {
            throw new IllegalArgumentException("La date de début de validité est obligatoire.");
        }
        verifierDates(debut, demande.dateFinValidite());

        List<ProcedureVersion> existantes = versionRepository.findByProcedureOrderByVersionNumero(p);
        ProcedureVersion precedente = existantes.isEmpty() ? null : existantes.get(existantes.size() - 1);
        if (existantes.stream().anyMatch(v -> v.getStatut() == StatutVersion.BROUILLON)) {
            throw new ConflitException("Une version en brouillon existe déjà : modifiez-la ou publiez-la d'abord.");
        }
        int numero = precedente == null ? 0 : precedente.getVersionNumero() + 1;

        ProcedureVersion v = new ProcedureVersion();
        v.setProcedure(p);
        v.setVersionNumero(numero);
        v.setLibelle(libelle);
        v.setDescription(nettoyer(demande.description()));
        v.setDateDebutValidite(debut);
        v.setDateFinValidite(demande.dateFinValidite());
        v.setStatut(StatutVersion.BROUILLON);
        v.setModeleDocumentFinal(precedente == null ? null : precedente.getModeleDocumentFinal());
        v.setCreePar(nomAuteur(auteur));
        v.setModifiePar(nomAuteur(auteur));
        versionRepository.save(v);

        int operationsCopiees = precedente == null ? 0 : copierContenu(precedente, v, nomAuteur(auteur));

        auditService.enregistrerSucces(ENTITE, v.getId(), "CREATION", null,
                AuditService.jsonObjet("procedure", p.getCode(),
                        "numero", String.valueOf(numero),
                        "libelle", libelle,
                        "copieDeLaVersion", precedente == null ? null : String.valueOf(precedente.getVersionNumero()),
                        "operationsCopiees", String.valueOf(operationsCopiees)),
                auteur);
        return vue(p, v, false, operationsCopiees);
    }

    /** Modifie une version qui n'est utilisée par aucun dossier. */
    @Transactional
    @CacheEvict(cacheNames = {"procedures", "procedureVersions", "operationsByVersion", "champsByOperation"}, allEntries = true)
    public ProcedureVersionAdminDto.Vue modifier(String codeProcedure, int numero,
                                                 ProcedureVersionAdminDto.Modification demande,
                                                 AuteurInfo auteur) {
        if (demande == null) {
            throw new IllegalArgumentException("La demande est obligatoire.");
        }
        Procedure p = trouverProcedure(codeProcedure);
        ProcedureVersion v = trouverVersion(p, numero);
        if (v.getStatut() == StatutVersion.REMPLACEE) {
            throw new ConflitException("La version " + numero + " est REMPLACEE : elle est figée et ne peut plus être modifiée.");
        }
        if (estUtilisee(v)) {
            throw new ConflitException("La version " + numero + " est utilisée par au moins un dossier : "
                    + "elle n'est plus modifiable. Créez une nouvelle version.");
        }
        String libelle = exigerTexte(demande.libelle(), "Le libellé est obligatoire.");
        LocalDate debut = demande.dateDebutValidite();
        if (debut == null) {
            throw new IllegalArgumentException("La date de début de validité est obligatoire.");
        }
        verifierDates(debut, demande.dateFinValidite());

        String ancien = AuditService.jsonObjet("libelle", v.getLibelle(),
                "description", v.getDescription(),
                "dateDebutValidite", texte(v.getDateDebutValidite()),
                "dateFinValidite", texte(v.getDateFinValidite()));
        v.setLibelle(libelle);
        v.setDescription(nettoyer(demande.description()));
        v.setDateDebutValidite(debut);
        v.setDateFinValidite(demande.dateFinValidite());
        v.setDateModification(Instant.now());
        v.setModifiePar(nomAuteur(auteur));
        versionRepository.save(v);

        auditService.enregistrerSucces(ENTITE, v.getId(), "MODIFICATION", ancien,
                AuditService.jsonObjet("libelle", v.getLibelle(),
                        "description", v.getDescription(),
                        "dateDebutValidite", texte(v.getDateDebutValidite()),
                        "dateFinValidite", texte(v.getDateFinValidite())),
                auteur);
        return vue(p, v, false, compterOperations(v));
    }

    /**
     * Active ou désactive une version. Activer une version désactive les autres versions
     * de la même procédure. Autorisé même si la version est utilisée (son contenu ne change pas).
     */
    @Transactional
    @CacheEvict(cacheNames = {"procedures", "procedureVersions", "operationsByVersion", "champsByOperation"}, allEntries = true)
    public ProcedureVersionAdminDto.Vue changerActivation(String codeProcedure, int numero,
                                                          boolean active, AuteurInfo auteur) {
        Procedure p = trouverProcedure(codeProcedure);
        ProcedureVersion v = trouverVersion(p, numero);
        StatutVersion avant = v.getStatut();
        StatutVersion cible = active ? StatutVersion.EN_VIGUEUR : StatutVersion.REMPLACEE;

        if (avant == cible) {
            return vue(p, v, estUtilisee(v), compterOperations(v)); // no-op
        }
        if (!active && avant != StatutVersion.EN_VIGUEUR) {
            throw new IllegalStateException(
                    "Seule une version EN_VIGUEUR peut être désactivée (statut actuel : " + avant + ").");
        }

        if (active) {
            modelesActe.exigerModelePret(p);
            for (ProcedureVersion autre : versionRepository.findByProcedureOrderByVersionNumero(p)) {
                if (!autre.getVersionNumero().equals(v.getVersionNumero())
                        && autre.getStatut() == StatutVersion.EN_VIGUEUR) {
                    autre.setStatut(StatutVersion.REMPLACEE);
                    autre.setDateModification(Instant.now());
                    autre.setModifiePar(nomAuteur(auteur));
                    versionRepository.save(autre);
                    auditService.enregistrerSucces(ENTITE, autre.getId(), "REMPLACEMENT",
                            AuditService.jsonObjet("statut", StatutVersion.EN_VIGUEUR.name()),
                            AuditService.jsonObjet("statut", StatutVersion.REMPLACEE.name(),
                                    "raison", "Activation de la version " + v.getVersionNumero()),
                            auteur);
                }
            }
        }

        v.setStatut(cible);
        // Dépublier retire la procédure du public ; la remettre en vigueur la republie.
        p.setStatut(active ? StatutProcedure.PUBLIEE : StatutProcedure.ARCHIVEE);
        if (active) {
            p.setActive(true);
            v.setDateFinValidite(null);
        } else {
            v.setDateFinValidite(LocalDate.now());
        }
        procedureRepository.save(p);
        v.setDateModification(Instant.now());
        v.setModifiePar(nomAuteur(auteur));
        versionRepository.save(v);
        auditService.enregistrerSucces(ENTITE, v.getId(), active ? "ACTIVATION" : "DESACTIVATION",
                AuditService.jsonObjet("statut", avant.name()), AuditService.jsonObjet("statut", cible.name()), auteur);
        return vue(p, v, estUtilisee(v), compterOperations(v));
    }

    // ------------------------------------------------------------------
    // Copie
    // ------------------------------------------------------------------

    private int copierContenu(ProcedureVersion source, ProcedureVersion cible, String auteur) {
        List<Operation> operations = operationRepository.findByProcedureVersionOrderByOrdre(source);
        for (Operation o : operations) {
            Operation copie = new Operation();
            copie.setProcedureVersion(cible);
            copie.setCode(o.getCode());
            copie.setLibelle(o.getLibelle());
            copie.setDescription(o.getDescription());
            copie.setOrdre(o.getOrdre());
            copie.setTypeOperation(o.getTypeOperation());
            copie.setEstObligatoire(o.getEstObligatoire());
            copie.setDelaiJours(o.getDelaiJours());
            copie.setRegleEscaladeId(o.getRegleEscaladeId());
            copie.setActive(o.getActive());
            copie.setCreePar(auteur);
            copie.setModifiePar(auteur);
            operationRepository.save(copie);

            for (Champ c : champRepository.findByOperationOrderByOrdre(o)) {
                Champ cc = new Champ();
                cc.setOperation(copie);
                cc.setCode(c.getCode());
                cc.setLibelle(c.getLibelle());
                cc.setDescription(c.getDescription());
                cc.setTypeChamp(c.getTypeChamp());
                cc.setOptionsJson(c.getOptionsJson());
                for (Validation v : c.getValidations()) {
                    Validation cv = new Validation();
                    cv.setChamp(cc);
                    cv.setType(v.getType());
                    cv.setParametre(v.getParametre());
                    cv.setMessage(v.getMessage());
                    cv.setOrdre(v.getOrdre());
                    cc.getValidations().add(cv);
                }
                cc.setOrdre(c.getOrdre());
                cc.setEstObligatoire(c.getEstObligatoire());
                cc.setEstVisible(c.getEstVisible());
                cc.setEstEnLigne(c.getEstEnLigne());
                cc.setValeurDefaut(c.getValeurDefaut());
                cc.setAideContextuelle(c.getAideContextuelle());
                cc.setActive(c.getActive());
                cc.setCreePar(auteur);
                cc.setModifiePar(auteur);
                champRepository.save(cc);
            }

            // Copie des intervenants de l'operation (session 21 : oubli historique -> v3+
            // nees sans intervenant -> injouables car aucun agent ne peut prendre en charge).
            for (OperationIntervenant oi : intervenantRepository.findByOperationId(o.getId())) {
                OperationIntervenant copieOi = new OperationIntervenant();
                copieOi.setOperation(copie);
                copieOi.setUtilisateur(oi.getUtilisateur());
                intervenantRepository.save(copieOi);
            }

            // Copie des documents exiges par l'operation (meme oubli, meme consequence :
            // SoumissionService.demarrer ne verifie plus les documents -> dossier accepte a tort).
            for (OperationDocumentExige ode : documentExigeRepository.findByOperationId(o.getId())) {
                OperationDocumentExige copieOde = new OperationDocumentExige();
                copieOde.setOperation(copie);
                copieOde.setTypeDocument(ode.getTypeDocument());
                documentExigeRepository.save(copieOde);
            }
        }
        return operations.size();
    }

    // ------------------------------------------------------------------
    // Utilitaires
    // ------------------------------------------------------------------

    private Procedure trouverProcedure(String code) {
        String c = exigerTexte(code, "Le code de la procédure est obligatoire.").toUpperCase(Locale.ROOT);
        Procedure p = procedureRepository.findByCode(c);
        if (p == null) {
            throw new RessourceIntrouvableException("Procédure '" + c + "' introuvable.");
        }
        return p;
    }

    private ProcedureVersion trouverVersion(Procedure p, int numero) {
        ProcedureVersion v = versionRepository.findByProcedureAndVersionNumero(p, numero);
        if (v == null) {
            throw new RessourceIntrouvableException(
                    "Version " + numero + " introuvable pour la procédure '" + p.getCode() + "'.");
        }
        return v;
    }

    private boolean estUtilisee(ProcedureVersion v) {
        return v.getId() != null && usageRepository.existsByProcedureVersionId(v.getId());
    }

    private int compterOperations(ProcedureVersion v) {
        return operationRepository.findByProcedureVersionOrderByOrdre(v).size();
    }

    private static ProcedureVersionAdminDto.Vue vue(Procedure p, ProcedureVersion v,
                                                    boolean utilisee, int nombreOperations) {
        return new ProcedureVersionAdminDto.Vue(v.getId(), p.getCode(), v.getVersionNumero(),
                v.getLibelle(), v.getDescription(), v.getDateDebutValidite(), v.getDateFinValidite(),
                v.getStatut(), utilisee, nombreOperations,
                v.getDatePublication(), v.getModeleDocumentFinal());
    }

    private static void verifierDates(LocalDate debut, LocalDate fin) {
        if (fin != null && fin.isBefore(debut)) {
            throw new IllegalArgumentException(
                    "La date de fin de validité ne peut pas précéder la date de début.");
        }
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

    private static String texte(Object valeur) {
        return valeur == null ? null : valeur.toString();
    }

    private static String nomAuteur(AuteurInfo auteur) {
        if (auteur == null) {
            return null;
        }
        String nom = auteur.nom() != null ? auteur.nom() : auteur.id();
        return nom != null && nom.length() > 100 ? nom.substring(0, 100) : nom;
    }
}
