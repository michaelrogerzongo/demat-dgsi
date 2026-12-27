package bf.gov.dgsi.demat.service;

import bf.gov.dgsi.demat.dto.ProcedureAdminDto;
import bf.gov.dgsi.demat.exception.ConflitException;
import bf.gov.dgsi.demat.exception.RessourceIntrouvableException;
import bf.gov.dgsi.demat.organisation.repo.OrganisationRepository;
import bf.gov.dgsi.demat.procedure.Procedure;
import bf.gov.dgsi.demat.procedure.ProcedureVersion;
import bf.gov.dgsi.demat.procedure.repo.ProcedureVersionRepository;
import bf.gov.dgsi.demat.procedure.repo.ProcedureRepository;
import bf.gov.dgsi.demat.service.HistoriqueService.AuteurInfo;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * Administration des procédures : création, modification du libellé et de la description,
 * activation / désactivation. Le code est immuable et une procédure n'est jamais supprimée.
 */
@Service
public class ProcedureAdminService {

    static final String ENTITE = "PROCEDURE";

    private final ProcedureRepository procedureRepository;
    private final AuditService auditService;
    private final ProcedureVersionRepository versionRepository;
    private final OrganisationRepository organisationRepository;
    private final ModeleActeService modelesActe;

    public ProcedureAdminService(ProcedureRepository procedureRepository, AuditService auditService,
                                 ProcedureVersionRepository versionRepository,
                                 OrganisationRepository organisationRepository, ModeleActeService modelesActe) {
        this.modelesActe = modelesActe;
        this.versionRepository = versionRepository;
        this.organisationRepository = organisationRepository;
        this.procedureRepository = procedureRepository;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public List<Procedure> lister() {
        return procedureRepository.findAll().stream()
                .sorted(Comparator.comparing(Procedure::getCode))
                .toList();
    }

    @Transactional(readOnly = true)
    public Procedure consulter(String code) {
        return trouver(code);
    }

    @Transactional
    @CacheEvict(cacheNames = "procedures", allEntries = true)
    public Procedure creer(ProcedureAdminDto.Creation demande, AuteurInfo auteur) {
        if (demande == null) {
            throw new IllegalArgumentException("La demande est obligatoire.");
        }
        String code = normaliserCode(demande.code());
        String libelle = exigerTexte(demande.libelle(), "Le libellé est obligatoire.");
        if (procedureRepository.existsByCode(code)) {
            throw new ConflitException("Le code '" + code + "' est déjà utilisé.");
        }
        Procedure p = new Procedure();
        p.setCode(code);
        p.setLibelle(libelle);
        p.setDescription(nettoyer(demande.description()));
        p.setActive(demande.active() == null || demande.active());
        if (demande.organisationId() != null) {
            p.setOrganisation(organisationRepository.findById(demande.organisationId())
                    .orElseThrow(() -> new RessourceIntrouvableException("Organisation introuvable.")));
        }
        p.setCreePar(nomAuteur(auteur));
        p.setModifiePar(nomAuteur(auteur));
        Procedure enregistree = procedureRepository.save(p);
        creerVersionInitiale(enregistree, nomAuteur(auteur));
        auditService.enregistrerSucces(ENTITE, enregistree.getId(), "CREATION", null,
                AuditService.jsonObjet("code", code, "libelle", libelle, "active", enregistree.getActive()),
                auteur);
        return enregistree;
    }

    @Transactional
    @CacheEvict(cacheNames = "procedures", allEntries = true)
    public Procedure modifier(String code, ProcedureAdminDto.Modification demande, AuteurInfo auteur) {
        if (demande == null) {
            throw new IllegalArgumentException("La demande est obligatoire.");
        }
        Procedure p = trouver(code);
        String libelle = exigerTexte(demande.libelle(), "Le libellé est obligatoire.");
        String ancien = AuditService.jsonObjet("libelle", p.getLibelle(), "description", p.getDescription());
        p.setLibelle(libelle);
        p.setDescription(nettoyer(demande.description()));
        p.setDateModification(Instant.now());
        p.setModifiePar(nomAuteur(auteur));
        Procedure enregistree = procedureRepository.save(p);
        auditService.enregistrerSucces(ENTITE, enregistree.getId(), "MODIFICATION", ancien,
                AuditService.jsonObjet("libelle", enregistree.getLibelle(),
                        "description", enregistree.getDescription()),
                auteur);
        return enregistree;
    }

    @Transactional
    @CacheEvict(cacheNames = "procedures", allEntries = true)
    public Procedure changerActivation(String code, boolean active, AuteurInfo auteur) {
        Procedure p = trouver(code);
        boolean avant = Boolean.TRUE.equals(p.getActive());
        if (avant == active) {
            return p; // rien à faire, rien à tracer
        }
        if (active) modelesActe.exigerModelePret(p);
        p.setActive(active);
        p.setDateModification(Instant.now());
        p.setModifiePar(nomAuteur(auteur));
        Procedure enregistree = procedureRepository.save(p);
        auditService.enregistrerSucces(ENTITE, enregistree.getId(),
                active ? "ACTIVATION" : "DESACTIVATION",
                AuditService.jsonObjet("active", avant), AuditService.jsonObjet("active", active), auteur);
        return enregistree;
    }

    // ------------------------------------------------------------------

    /** Une procédure naît avec sa version 0, en brouillon : invisible du public jusqu'à sa publication. */
    private void creerVersionInitiale(Procedure p, String auteur) {
        ProcedureVersion v = new ProcedureVersion();
        v.setProcedure(p);
        v.setVersionNumero(0);
        v.setLibelle("Version 0");
        v.setDateDebutValidite(LocalDate.now());
        v.setCreePar(auteur);
        v.setModifiePar(auteur);
        versionRepository.save(v);
    }

    private Procedure trouver(String code) {
        String c = normaliserCode(code);
        Procedure p = procedureRepository.findByCode(c);
        if (p == null) {
            throw new RessourceIntrouvableException("Procédure '" + c + "' introuvable.");
        }
        return p;
    }

    private static String normaliserCode(String code) {
        String c = exigerTexte(code, "Le code est obligatoire.");
        return c.toUpperCase(Locale.ROOT);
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
        if (auteur == null) {
            return null;
        }
        String nom = auteur.nom() != null ? auteur.nom() : auteur.id();
        return nom != null && nom.length() > 100 ? nom.substring(0, 100) : nom;
    }
}
