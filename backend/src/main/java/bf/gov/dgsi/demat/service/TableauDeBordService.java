package bf.gov.dgsi.demat.service;

import bf.gov.dgsi.demat.dossier.HistoriqueOperation;
import bf.gov.dgsi.demat.dossier.StatutDossier;
import bf.gov.dgsi.demat.dossier.repo.DossierRepository;
import bf.gov.dgsi.demat.dossier.repo.HistoriqueOperationRepository;
import bf.gov.dgsi.demat.dto.TableauDeBordDto;
import bf.gov.dgsi.demat.dto.TableauDeBordDto.Compteurs;
import bf.gov.dgsi.demat.dto.TableauDeBordDto.Jour;
import bf.gov.dgsi.demat.dto.TableauDeBordDto.LigneAgent;
import bf.gov.dgsi.demat.dto.TableauDeBordDto.LigneEtape;
import bf.gov.dgsi.demat.dto.TableauDeBordDto.LigneProcedure;
import bf.gov.dgsi.demat.dto.TableauDeBordDto.Pilotage;
import bf.gov.dgsi.demat.dto.TableauDeBordDto.Plateforme;
import bf.gov.dgsi.demat.dto.TableauDeBordDto.ProcedureRef;
import bf.gov.dgsi.demat.organisation.repo.OrganisationRepository;
import bf.gov.dgsi.demat.procedure.Operation;
import bf.gov.dgsi.demat.procedure.Procedure;
import bf.gov.dgsi.demat.procedure.StatutProcedure;
import bf.gov.dgsi.demat.procedure.repo.OperationIntervenantRepository;
import bf.gov.dgsi.demat.procedure.repo.ProcedureRepository;
import bf.gov.dgsi.demat.security.DroitsAdministration;
import bf.gov.dgsi.demat.utilisateur.Utilisateur;
import bf.gov.dgsi.demat.utilisateur.repo.UtilisateurRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Tableau de bord. Le périmètre vient de {@link DroitsAdministration} : l'administrateur voit les procédures
 * de ses organisations, le manager les siennes, le super administrateur les totaux de la plateforme.
 */
@Service
@Transactional(readOnly = true)
public class TableauDeBordService {

    /** Longueur des graphiques, aujourd'hui compris. */
    static final int JOURS = 30;

    private final DroitsAdministration droits;
    private final ProcedureRepository procedures;
    private final DossierRepository dossiers;
    private final HistoriqueOperationRepository historiques;
    private final OperationIntervenantRepository intervenants;
    private final OrganisationRepository organisations;
    private final UtilisateurRepository utilisateurs;

    public TableauDeBordService(DroitsAdministration droits, ProcedureRepository procedures,
                                DossierRepository dossiers, HistoriqueOperationRepository historiques,
                                OperationIntervenantRepository intervenants, OrganisationRepository organisations,
                                UtilisateurRepository utilisateurs) {
        this.droits = droits;
        this.procedures = procedures;
        this.dossiers = dossiers;
        this.historiques = historiques;
        this.intervenants = intervenants;
        this.organisations = organisations;
        this.utilisateurs = utilisateurs;
    }

    public TableauDeBordDto lire(String utilisateurId) {
        List<Procedure> toutes = procedures.findAll();
        Instant debutDuMois = LocalDate.now(ZoneOffset.UTC).withDayOfMonth(1).atStartOfDay(ZoneOffset.UTC).toInstant();
        return new TableauDeBordDto(
                droits.superAdmin() ? plateforme(toutes, utilisateurId) : null,
                pilotage(toutes),
                historiques.compterDossiersTraites(utilisateurId, debutDuMois),
                parJour(historiques.findDossiersTraites(utilisateurId, debutDesJours()).stream()
                        .map(t -> new Passage(jour(t.getDateDecision()), t.getDossierId())).distinct()
                        .map(Passage::jour).toList()));
    }

    // ------------------------------------------------------------ super administrateur

    private Plateforme plateforme(List<Procedure> toutes, String moi) {
        List<ProcedureRef> sansOrganisation = new ArrayList<>();
        List<ProcedureRef> sansManager = new ArrayList<>();
        long publiees = 0;
        for (Procedure p : toutes) {
            if (p.getStatut() == StatutProcedure.PUBLIEE && Boolean.TRUE.equals(p.getActive())) publiees++;
            if (p.getStatut() == StatutProcedure.ARCHIVEE) continue;
            // Sans organisation, le manager ne peut pas encore être nommé : une seule alerte par procédure.
            if (p.getOrganisation() == null) sansOrganisation.add(reference(p));
            else if (p.getResponsable() == null) sansManager.add(reference(p));
        }
        List<UUID> ids = toutes.stream().map(Procedure::getId).toList();
        Instant maintenant = Instant.now();
        Map<StatutDossier, Long> etats = new EnumMap<>(StatutDossier.class);
        if (!ids.isEmpty()) {
            for (DossierRepository.NombreParStatut n : dossiers.compterParProcedureEtStatut(ids)) {
                etats.merge(n.getStatut(), n.getNombre(), Long::sum);
            }
        }
        long retard = ids.isEmpty() ? 0
                : historiques.findOuvertes(ids).stream().filter(h -> enRetard(h, maintenant)).count();
        return new Plateforme(organisations.countByActiveTrue(), utilisateurs.countByActifTrue(), publiees,
                dossiers.countByStatutNot(StatutDossier.BROUILLON),
                utilisateurs.compterAgentsSansRole(UUID.fromString(moi)), sansOrganisation, sansManager,
                compteurs(etats, retard), depots(ids));
    }

    private static ProcedureRef reference(Procedure p) {
        return new ProcedureRef(p.getCode(), p.getLibelle());
    }

    // ------------------------------------------------------------ administrateur d'organisation et manager

    private Pilotage pilotage(List<Procedure> toutes) {
        Set<UUID> pilotees = toutes.stream().filter(droits::configure).map(Procedure::getId).collect(Collectors.toSet());
        List<Procedure> visibles = toutes.stream()
                .filter(p -> pilotees.contains(p.getId()) || (p.getOrganisation() != null && droits.administre(p)))
                .sorted(Comparator.comparing(Procedure::getLibelle, String.CASE_INSENSITIVE_ORDER))
                .toList();
        if (visibles.isEmpty()) return null;

        List<UUID> ids = visibles.stream().map(Procedure::getId).toList();
        Map<UUID, Map<StatutDossier, Long>> parStatut = new HashMap<>();
        for (DossierRepository.NombreParStatut n : dossiers.compterParProcedureEtStatut(ids)) {
            parStatut.computeIfAbsent(n.getProcedureId(), k -> new EnumMap<>(StatutDossier.class))
                    .put(n.getStatut(), n.getNombre());
        }

        Instant maintenant = Instant.now();
        List<HistoriqueOperation> ouvertes = historiques.findOuvertes(ids);
        Map<UUID, Long> retards = ouvertes.stream().filter(h -> enRetard(h, maintenant))
                .collect(Collectors.groupingBy(TableauDeBordService::procedureId, Collectors.counting()));

        List<LigneProcedure> lignes = visibles.stream().map(p -> new LigneProcedure(p.getCode(), p.getLibelle(),
                compteurs(parStatut.getOrDefault(p.getId(), Map.of()), retards.getOrDefault(p.getId(), 0L)))).toList();
        Compteurs total = new Compteurs(
                lignes.stream().mapToLong(l -> l.dossiers().enCours()).sum(),
                lignes.stream().mapToLong(l -> l.dossiers().enRetard()).sum(),
                lignes.stream().mapToLong(l -> l.dossiers().acceptes()).sum(),
                lignes.stream().mapToLong(l -> l.dossiers().refuses()).sum());

        List<HistoriqueOperation> aSuivre = ouvertes.stream().filter(h -> pilotees.contains(procedureId(h))).toList();
        return new Pilotage(total, lignes, etapes(aSuivre, maintenant),
                pilotees.isEmpty() ? List.of() : agents(pilotees, aSuivre, maintenant), depots(ids));
    }

    private static Compteurs compteurs(Map<StatutDossier, Long> n, long retard) {
        long enCours = n.getOrDefault(StatutDossier.SOUMIS, 0L) + n.getOrDefault(StatutDossier.EN_COURS, 0L)
                + n.getOrDefault(StatutDossier.EN_ATTENTE_COMPLEMENT, 0L);
        return new Compteurs(enCours, retard, n.getOrDefault(StatutDossier.ACCEPTE, 0L),
                n.getOrDefault(StatutDossier.REFUSE, 0L));
    }

    /** Les étapes où des dossiers attendent, les plus chargées de retard d'abord. */
    private static List<LigneEtape> etapes(List<HistoriqueOperation> ouvertes, Instant maintenant) {
        Map<UUID, List<HistoriqueOperation>> parEtape = ouvertes.stream()
                .collect(Collectors.groupingBy(h -> h.getOperation().getId()));
        return parEtape.values().stream().map(l -> {
            Operation op = l.get(0).getOperation();
            long plusAncien = l.stream().mapToLong(h -> ChronoUnit.DAYS.between(h.getArrivee(), maintenant)).max().orElse(0);
            return new LigneEtape(op.getProcedureVersion().getProcedure().getLibelle(), op.getLibelle(), l.size(),
                    l.stream().filter(h -> enRetard(h, maintenant)).count(), Math.max(0, plusAncien));
        }).sorted(Comparator.comparingLong(LigneEtape::enRetard).thenComparingLong(LigneEtape::enAttente)
                .thenComparingLong(LigneEtape::joursPlusAncien).reversed()).toList();
    }

    /** Les agents désignés, même sans dossier, et ceux qui ont encore un dossier en charge. */
    private List<LigneAgent> agents(Set<UUID> pilotees, List<HistoriqueOperation> ouvertes, Instant maintenant) {
        Map<String, String> noms = new LinkedHashMap<>();
        for (Utilisateur u : intervenants.findAgentsDesProcedures(pilotees)) noms.put(u.getId().toString(), u.getNom());
        Map<String, List<HistoriqueOperation>> parAgent = ouvertes.stream()
                .filter(h -> h.getPrisEnChargeParId() != null)
                .collect(Collectors.groupingBy(HistoriqueOperation::getPrisEnChargeParId));
        parAgent.forEach((id, l) -> noms.putIfAbsent(id, l.get(0).getPrisEnChargeParNom()));
        return noms.entrySet().stream().map(e -> {
            List<HistoriqueOperation> l = parAgent.getOrDefault(e.getKey(), List.of());
            return new LigneAgent(e.getValue(), l.size(), l.stream().filter(h -> enRetard(h, maintenant)).count());
        }).sorted(Comparator.comparingLong(LigneAgent::enCharge).reversed()
                .thenComparing(LigneAgent::nom, Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER))).toList();
    }

    // ------------------------------------------------------------ graphiques

    private record Passage(LocalDate jour, UUID dossierId) { }

    private List<Jour> depots(List<UUID> procedureIds) {
        if (procedureIds.isEmpty()) return parJour(List.of());
        return parJour(dossiers.findDatesDepot(procedureIds, debutDesJours()).stream()
                .map(TableauDeBordService::jour).toList());
    }

    private static LocalDate jour(Instant date) {
        return date.atZone(ZoneOffset.UTC).toLocalDate();
    }

    private static Instant debutDesJours() {
        return LocalDate.now(ZoneOffset.UTC).minusDays(JOURS - 1L).atStartOfDay(ZoneOffset.UTC).toInstant();
    }

    private static List<Jour> parJour(List<LocalDate> dates) {
        Map<LocalDate, Long> nombre = dates.stream().collect(Collectors.groupingBy(d -> d, Collectors.counting()));
        LocalDate aujourdhui = LocalDate.now(ZoneOffset.UTC);
        return aujourdhui.minusDays(JOURS - 1L).datesUntil(aujourdhui.plusDays(1))
                .map(d -> new Jour(d, nombre.getOrDefault(d, 0L))).toList();
    }

    /** Même règle que la file d'attente : en retard à partir d'un jour entier après l'échéance. */
    private static boolean enRetard(HistoriqueOperation h, Instant maintenant) {
        return h.getEcheance() != null && ChronoUnit.DAYS.between(maintenant, h.getEcheance()) < 0;
    }

    private static UUID procedureId(HistoriqueOperation h) {
        return h.getOperation().getProcedureVersion().getProcedure().getId();
    }
}
