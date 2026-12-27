package bf.gov.dgsi.demat.dossier.repo;

import java.util.UUID;
import java.util.List;
import bf.gov.dgsi.demat.dossier.ChampValeur;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

@Repository
public interface ChampValeurRepository extends JpaRepository<ChampValeur, UUID> {

    List<ChampValeur> findByDossierId(UUID dossierId);

    List<ChampValeur> findByChampId(UUID champId);

    List<ChampValeur> findByOperationId(UUID operationId);

    List<ChampValeur> findByDossierIdAndChampId(UUID dossierId, UUID champId);

    /** Valeur courante d'un champ pour un dossier (une seule grâce à l'index partiel V10). */
    List<ChampValeur> findByDossierIdAndChampIdAndCouranteTrue(UUID dossierId, UUID champId);

    /** Toutes les valeurs courantes d'un dossier (par défaut pour l'affichage). */
    List<ChampValeur> findByDossierIdAndCouranteTrue(UUID dossierId);

    /** Historique complet d'un champ pour un dossier (ancienne + courante). */
    List<ChampValeur> findByDossierIdAndChampIdOrderByDateCreationAsc(UUID dossierId, UUID champId);

    /**
     * Passe toutes les valeurs courantes d'un champ (pour un dossier) à courante=false.
     * Bulk UPDATE (1 requête SQL) qui évite la violation de l'index unique partiel
     * "uk_champ_valeurs_courante" lors d'une mise à jour : avec le flux
     * SELECT + setCourante(false) + save + INSERT, Hibernate peut émettre l'INSERT
     * avant l'UPDATE dans la même transaction (bug confirmé session 20 E2E).
     *
     * flushAutomatically = true : flush les changements en cours AVANT le bulk UPDATE,
     * pour que l'INSERT d'une éventuelle valeur précédente (dans une boucle bulk) soit
     * bien émis avant le bulk UPDATE de la valeur suivante.
     */
    @Modifying(flushAutomatically = true)
    @Query("UPDATE ChampValeur cv SET cv.courante = false " +
           "WHERE cv.dossier.id = :dossierId AND cv.champ.id = :champId " +
           "AND cv.courante = true")
    int historiser(@Param("dossierId") UUID dossierId, @Param("champId") UUID champId);
}
