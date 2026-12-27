package bf.gov.dgsi.demat.organisation;

import bf.gov.dgsi.demat.exception.ConflitException;
import bf.gov.dgsi.demat.exception.RessourceIntrouvableException;
import bf.gov.dgsi.demat.organisation.repo.OrganisationRepository;
import bf.gov.dgsi.demat.service.AuditService;
import bf.gov.dgsi.demat.service.HistoriqueService.AuteurInfo;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

@Service
@Transactional
public class OrganisationService {

    static final String ENTITE = "ORGANISATION";

    private final OrganisationRepository repository;
    private final AuditService auditService;

    public OrganisationService(OrganisationRepository repository, AuditService auditService) {
        this.repository = repository;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public List<OrganisationDto.Vue> listerArborescence() {
        List<Organisation> racines = repository.findByParentIsNull();
        Set<UUID> vues = new HashSet<>();
        List<OrganisationDto.Vue> resultat = new ArrayList<>();
        for (Organisation r : racines) {
            resultat.add(vueRecursive(r, vues));
        }
        return resultat;
    }

    @Transactional(readOnly = true)
    public OrganisationDto.Vue consulter(UUID id) {
        return vueSimple(trouver(id));
    }

    public OrganisationDto.Vue creer(OrganisationDto.Creation demande, AuteurInfo auteur) {
        String nom = exigerTexte(demande.nom(), "Le nom de l'organisation est obligatoire.");
        Organisation parent = demande.parentId() == null ? null : trouver(demande.parentId());

        Organisation o = new Organisation();
        o.setNom(nom);
        o.setParent(parent);
        o.setActive(true);
        Organisation saved = repository.save(o);

        auditService.enregistrerSucces(ENTITE, saved.getId(), "CREATION", null,
                AuditService.jsonObjet("nom", nom, "parentId", parent == null ? null : parent.getId().toString()),
                auteur);
        return vueSimple(saved);
    }

    public OrganisationDto.Vue modifier(UUID id, OrganisationDto.Modification demande, AuteurInfo auteur) {
        Organisation o = trouver(id);
        String nom = exigerTexte(demande.nom(), "Le nom de l'organisation est obligatoire.");

        Organisation nouveauParent = null;
        if (demande.parentId() != null) {
            if (demande.parentId().equals(id)) {
                throw new IllegalArgumentException("Une organisation ne peut pas être son propre parent.");
            }
            nouveauParent = trouver(demande.parentId());
            verifierPasDeCycle(o, nouveauParent);
        }

        String ancien = AuditService.jsonObjet("nom", o.getNom(),
                "parentId", o.getParent() == null ? null : o.getParent().getId().toString());
        o.setNom(nom);
        o.setParent(nouveauParent);
        o.setDateModification(Instant.now());
        Organisation saved = repository.save(o);

        auditService.enregistrerSucces(ENTITE, saved.getId(), "MODIFICATION", ancien,
                AuditService.jsonObjet("nom", nom,
                        "parentId", nouveauParent == null ? null : nouveauParent.getId().toString()),
                auteur);
        return vueSimple(saved);
    }

    public OrganisationDto.Vue changerActivation(UUID id, boolean active, AuteurInfo auteur) {
        Organisation o = trouver(id);
        boolean avant = Boolean.TRUE.equals(o.getActive());
        if (avant == active) {
            return vueSimple(o);
        }
        o.setActive(active);
        o.setDateModification(Instant.now());
        Organisation saved = repository.save(o);

        auditService.enregistrerSucces(ENTITE, saved.getId(),
                active ? "ACTIVATION" : "DESACTIVATION",
                AuditService.jsonObjet("active", avant),
                AuditService.jsonObjet("active", active), auteur);
        return vueSimple(saved);
    }

    private void verifierPasDeCycle(Organisation o, Organisation nouveauParent) {
        Set<UUID> vus = new HashSet<>();
        Organisation courant = nouveauParent;
        while (courant != null) {
            if (courant.getId().equals(o.getId())) {
                throw new ConflitException("Cycle détecté : cette organisation ne peut pas devenir fille d'elle-même.");
            }
            if (!vus.add(courant.getId())) {
                throw new ConflitException("Cycle détecté dans la hiérarchie des organisations.");
            }
            courant = courant.getParent();
        }
    }

    private Organisation trouver(UUID id) {
        if (id == null) {
            throw new IllegalArgumentException("L'identifiant de l'organisation est obligatoire.");
        }
        return repository.findById(id)
                .orElseThrow(() -> new RessourceIntrouvableException("Organisation introuvable : " + id));
    }

    private OrganisationDto.Vue vueSimple(Organisation o) {
        return new OrganisationDto.Vue(o.getId(), o.getNom(),
                o.getParent() == null ? null : o.getParent().getId(),
                o.getParent() == null ? null : o.getParent().getNom(),
                Boolean.TRUE.equals(o.getActive()), o.getDateCreation(), List.of());
    }

    private OrganisationDto.Vue vueRecursive(Organisation o, Set<UUID> vus) {
        if (!vus.add(o.getId())) {
            return vueSimple(o);
        }
        List<OrganisationDto.Vue> enfants = new ArrayList<>();
        List<Organisation> filles = repository.findByParentId(o.getId());
        for (Organisation f : filles) {
            enfants.add(vueRecursive(f, vus));
        }
        return new OrganisationDto.Vue(o.getId(), o.getNom(),
                o.getParent() == null ? null : o.getParent().getId(),
                o.getParent() == null ? null : o.getParent().getNom(),
                Boolean.TRUE.equals(o.getActive()), o.getDateCreation(), enfants);
    }

    private static String exigerTexte(String valeur, String message) {
        if (valeur == null || valeur.isBlank()) {
            throw new IllegalArgumentException(message);
        }
        String propre = valeur.trim();
        if (propre.length() > 255) {
            throw new IllegalArgumentException("Le nom dépasse 255 caractères.");
        }
        return propre;
    }
}
