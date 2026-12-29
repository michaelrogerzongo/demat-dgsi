package bf.gov.dgsi.demat.dossier.repo;

import bf.gov.dgsi.demat.procedure.ProcedureVersion;
import java.util.UUID;
import java.util.List;
import bf.gov.dgsi.demat.dossier.Dossier;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

@Repository
public interface DossierRepository extends JpaRepository<Dossier, UUID> {

    Dossier findByReference(String reference);

    List<Dossier> findByProcedureVersion(ProcedureVersion procedureVersion);

    List<Dossier> findByUsagerId(String usagerId);

    List<Dossier> findByStatut(String statut);

    /** Dossiers acceptés des procédures de ce manager, sans acte valide. Les plus anciens d'abord. */
    @Query("SELECT d FROM Dossier d JOIN FETCH d.procedureVersion v JOIN FETCH v.procedure p "
            + "WHERE p.responsable.id = :managerId AND p.acteDelivre = true "
            + "AND d.statut = bf.gov.dgsi.demat.dossier.StatutDossier.ACCEPTE "
            + "AND NOT EXISTS (SELECT a.id FROM ActeDelivre a WHERE a.dossier = d "
            + "AND a.statut = bf.gov.dgsi.demat.acte.StatutActe.VALIDE) "
            + "ORDER BY COALESCE(d.dateCloture, d.dateDerniereModification)")
    List<Dossier> findActesADelivrer(@Param("managerId") UUID managerId);

    long countByStatutNot(bf.gov.dgsi.demat.dossier.StatutDossier statut);

    interface NombreParStatut {
        UUID getProcedureId();
        bf.gov.dgsi.demat.dossier.StatutDossier getStatut();
        Long getNombre();
    }

    /** Pour le tableau de bord : un seul comptage pour toutes les procédures données. */
    @Query("""
        SELECT p.id AS procedureId, d.statut AS statut, count(d) AS nombre
          FROM Dossier d JOIN d.procedureVersion v JOIN v.procedure p
         WHERE p.id IN :procedureIds
         GROUP BY p.id, d.statut
        """)
    List<NombreParStatut> compterParProcedureEtStatut(@Param("procedureIds") java.util.Collection<UUID> procedureIds);

    /** Dates de dépôt récentes, pour le graphique du tableau de bord. */
    @Query("""
        SELECT d.dateDepot FROM Dossier d JOIN d.procedureVersion v JOIN v.procedure p
         WHERE p.id IN :procedureIds AND d.dateDepot >= :depuis
        """)
    List<java.time.Instant> findDatesDepot(@Param("procedureIds") java.util.Collection<UUID> procedureIds,
                                           @Param("depuis") java.time.Instant depuis);
}
