package bf.gov.dgsi.demat.service;

import bf.gov.dgsi.demat.dossier.HistoriqueOperation;
import bf.gov.dgsi.demat.dossier.repo.HistoriqueOperationRepository;
import bf.gov.dgsi.demat.dto.LigneFileAttenteDto;
import bf.gov.dgsi.demat.procedure.Operation;
import bf.gov.dgsi.demat.procedure.ProcedureVersion;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * File d'attente des agents (cas complet 2.1).
 *
 * Règle : une ligne est visible pour un agent s'il est intervenant de l'opération
 * (ou déjà en charge), et tant que personne d'autre ne l'a prise en charge.
 */
@Service
@Transactional(readOnly = true)
public class FileAttenteService {

    private final HistoriqueOperationRepository historiqueRepository;

    public FileAttenteService(HistoriqueOperationRepository historiqueRepository) {
        this.historiqueRepository = historiqueRepository;
    }

    public List<LigneFileAttenteDto> listerEnAttente(String agentId) {
        UUID agentUuid = parseUuid(agentId);
        List<HistoriqueOperation> lignes = historiqueRepository
                .findEnAttentePourAgent(agentId, agentUuid);
        Instant maintenant = Instant.now();
        List<LigneFileAttenteDto> resultat = new ArrayList<>();
        for (HistoriqueOperation h : lignes) {
            resultat.add(versDto(h, maintenant));
        }
        return resultat;
    }

    // ------------------------------------------------------------------

    private static LigneFileAttenteDto versDto(HistoriqueOperation h, Instant maintenant) {
        Operation op = h.getOperation();
        ProcedureVersion version = op != null ? op.getProcedureVersion() : null;
        String procedureCode = version != null && version.getProcedure() != null
                ? version.getProcedure().getCode() : null;

        Long delaiRestant = null;
        if (h.getEcheance() != null) {
            delaiRestant = ChronoUnit.DAYS.between(maintenant, h.getEcheance());
        }

        return new LigneFileAttenteDto(
                h.getId(),
                h.getDossier() != null ? h.getDossier().getId() : null,
                h.getDossier() != null ? h.getDossier().getReference() : null,
                h.getDossier() != null ? h.getDossier().getUsagerNom() : null,
                version != null ? version.getId() : null,
                procedureCode,
                op != null ? op.getId() : null,
                op != null ? op.getCode() : null,
                op != null ? op.getLibelle() : null,
                op != null ? op.getOrdre() : null,
                h.getArrivee(),
                h.getEcheance(),
                delaiRestant,
                h.getPrisEnChargeParId(),
                h.getPrisEnChargeParNom());
    }

    private static UUID parseUuid(String s) {
        if (s == null || s.isBlank()) {
            return null;
        }
        try {
            return UUID.fromString(s);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
