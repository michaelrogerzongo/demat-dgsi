package bf.gov.dgsi.demat.service;

import bf.gov.dgsi.demat.dossier.ChampValeur;
import bf.gov.dgsi.demat.dossier.Dossier;
import bf.gov.dgsi.demat.dossier.repo.ChampValeurRepository;
import bf.gov.dgsi.demat.procedure.Champ;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * Test d'integration (vraie base) du bug "duplicate key uk_champ_valeurs_courante".
 *
 * Le bug : ChampValeurService.sauvegarderValeur faisait un SELECT + save (UPDATE
 * in-memory) + save (INSERT). Dans la meme transaction Hibernate, l'INSERT pouvait
 * partir AVANT l'UPDATE -> violation de l'index unique partiel "courante=true".
 *
 * Le fix : bulk UPDATE via ChampValeurRepository.historiser() AVANT l'INSERT.
 */
@SpringBootTest
@ActiveProfiles("test")
@Transactional
class ChampValeurServiceIntegrationTest {

    @Autowired private ChampValeurService service;
    @Autowired private ChampValeurRepository repo;
    @Autowired private EntityManager em;

    @Test
    void sauvegarderDeuxFoisLeMemeChampNeViolationnePasLaContrainte() {
        // Dossier existant (cree en session 18/20). Skip si absent.
        Dossier dossier = em.createQuery(
                "SELECT d FROM Dossier d WHERE d.reference = :ref", Dossier.class)
                .setParameter("ref", "D-0044")
                .getResultStream().findFirst().orElse(null);
        assumeTrue(dossier != null, "D-0044 absent — recreer le dossier avant ce test");
        assumeTrue(dossier.getProcedureVersion() != null, "D-0044 sans procedureVersion");

        Champ champ = em.createQuery(
                "SELECT c FROM Champ c WHERE c.code = 'PIECES_COMPLETES' " +
                "AND c.operation.procedureVersion.id = :pvId", Champ.class)
                .setParameter("pvId", dossier.getProcedureVersion().getId())
                .getSingleResult();

        // Clean state (le test est @Transactional, tout est rollback a la fin)
        List<ChampValeur> existantes = repo.findByDossierIdAndChampId(dossier.getId(), champ.getId());
        if (!existantes.isEmpty()) {
            repo.deleteAll(existantes);
            repo.flush();
        }

        // 1er save : INSERT (pas de courante existante)
        service.sauvegarderValeur(dossier, champ, "true", "test");

        // 2e save : UPDATE (courante existante -> doit passer apres fix)
        assertDoesNotThrow(() -> service.sauvegarderValeur(dossier, champ, "false", "test"),
                "La 2e sauvegarde d'un meme champ ne doit pas violer uk_champ_valeurs_courante");

        // Verification : exactement 1 courante=true avec la nouvelle valeur false
        List<ChampValeur> courantes = repo
                .findByDossierIdAndChampIdAndCouranteTrue(dossier.getId(), champ.getId());
        assertEquals(1, courantes.size(), "exactement une ligne courante=true attendue");
        assertFalse(courantes.get(0).getValeurBoolean(), "la courante doit porter la valeur false");
    }
}
