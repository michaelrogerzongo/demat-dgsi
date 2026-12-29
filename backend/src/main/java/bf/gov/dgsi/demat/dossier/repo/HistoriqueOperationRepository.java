package bf.gov.dgsi.demat.dossier.repo;

import bf.gov.dgsi.demat.dossier.HistoriqueOperation;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface HistoriqueOperationRepository extends JpaRepository<HistoriqueOperation, UUID> {

    List<HistoriqueOperation> findByDossierIdOrderByArriveeAsc(UUID dossierId);

    Optional<HistoriqueOperation> findFirstByDossierIdAndCouranteTrue(UUID dossierId);

    /** Dossiers en cours de traitement par l'un de ces agents, sur l'une de ces opérations. */
    List<HistoriqueOperation> findByOperationIdInAndPrisEnChargeParIdInAndCouranteTrueAndDecisionIsNull(
            java.util.Collection<UUID> operationIds, java.util.Collection<String> agentIds);

    @Query("""
        SELECT h FROM HistoriqueOperation h
         WHERE h.decision IS NULL
           AND h.echeance IS NOT NULL
           AND h.echeance < :maintenant
           AND h.escaladeEnvoyeeLe IS NULL
         ORDER BY h.echeance ASC
        """)
    List<HistoriqueOperation> findEnRetardNonEscaladees(@Param("maintenant") java.time.Instant maintenant);

    @Query("""
        SELECT h FROM HistoriqueOperation h
         WHERE h.dossier.id = :dossierId
           AND h.operation.id = :operationId
         ORDER BY h.arrivee DESC
        """)
    List<HistoriqueOperation> findByDossierAndOperation(@Param("dossierId") UUID dossierId,
                                                        @Param("operationId") UUID operationId);

    @Query("""
        SELECT h FROM HistoriqueOperation h
         WHERE h.courante = true
           AND h.decision IS NULL
           AND (:agentId IS NULL OR h.prisEnChargeParId IS NULL OR h.prisEnChargeParId = :agentId)
        """)
    List<HistoriqueOperation> findEnAttente(@Param("agentId") String agentId);

    /**
     * File d'attente d'un agent (cas complet 2.1) : lignes en attente (décision nulle,
     * courantes) pour lesquelles l'agent est soit déjà en charge, soit intervenant de
     * l'opération — et que personne d'autre n'a prises en charge.
     *
     * Règle :
     *   - décision IS NULL
     *   - courante = true
     *   - (prisEnChargeParId IS NULL OR = agentId)
     *   - ET l'agent est intervenant de l'opération (operation_intervenants)
     *     OU il a déjà pris en charge cette ligne
     *
     * @param agentId   identifiant (sub Keycloak) tel qu'écrit dans prisEnChargeParId
     * @param agentUuid UUID de l'Utilisateur correspondant (peut être null si le sub
     *                  n'est pas un UUID — dans ce cas on ne voit que les lignes déjà
     *                  prises en charge par l'agent)
     */
    @Query("""
        SELECT h FROM HistoriqueOperation h
         WHERE h.decision IS NULL
           AND h.courante = true
           AND (h.prisEnChargeParId IS NULL OR h.prisEnChargeParId = :agentId)
           AND (
               h.prisEnChargeParId = :agentId
               OR EXISTS (
                   SELECT 1 FROM OperationIntervenant oi
                    WHERE oi.operation = h.operation
                      AND oi.utilisateur.id = :agentUuid
               )
           )
         ORDER BY h.echeance ASC, h.arrivee ASC
        """)
    List<HistoriqueOperation> findEnAttentePourAgent(@Param("agentId") String agentId,
                                                     @Param("agentUuid") UUID agentUuid);

    /** Étapes en attente d'une décision d'agent, pour les procédures données. */
    @Query("""
        SELECT h FROM HistoriqueOperation h
          JOIN FETCH h.operation o JOIN FETCH o.procedureVersion v JOIN FETCH v.procedure p
         WHERE h.courante = true AND h.decision IS NULL AND p.id IN :procedureIds
           AND h.dossier.statut IN (bf.gov.dgsi.demat.dossier.StatutDossier.SOUMIS,
                                    bf.gov.dgsi.demat.dossier.StatutDossier.EN_COURS)
        """)
    List<HistoriqueOperation> findOuvertes(@Param("procedureIds") java.util.Collection<UUID> procedureIds);

    /** Nombre de dossiers sur lesquels cette personne a pris une décision depuis la date donnée. */
    @Query("""
        SELECT count(DISTINCT h.dossier.id) FROM HistoriqueOperation h
         WHERE h.prisEnChargeParId = :agentId AND h.decision IS NOT NULL AND h.dateDecision >= :depuis
        """)
    long compterDossiersTraites(@Param("agentId") String agentId, @Param("depuis") java.time.Instant depuis);

    interface DossierTraite {
        UUID getDossierId();
        java.time.Instant getDateDecision();
    }

    /** Décisions récentes de cette personne, pour le graphique du tableau de bord. */
    @Query("""
        SELECT h.dossier.id AS dossierId, h.dateDecision AS dateDecision FROM HistoriqueOperation h
         WHERE h.prisEnChargeParId = :agentId AND h.decision IS NOT NULL AND h.dateDecision >= :depuis
        """)
    List<DossierTraite> findDossiersTraites(@Param("agentId") String agentId, @Param("depuis") java.time.Instant depuis);
}
