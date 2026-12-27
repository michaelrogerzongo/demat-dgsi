package bf.gov.dgsi.demat.wopi;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class JetonWopiServiceTest {

    private static final String SECRET = "une-cle-de-test-suffisamment-longue-pour-hmac";
    private final Instant maintenant = Instant.parse("2026-12-27T10:00:00Z");
    private final UUID modele = UUID.randomUUID();

    private JetonWopiService service(Instant a) {
        return new JetonWopiService(SECRET, Duration.ofHours(4), Clock.fixed(a, ZoneOffset.UTC));
    }

    @Test
    void unJetonValideDonneLeModeLUtilisateurEtLExpiration() {
        JetonWopiService.JetonEmis emis = service(maintenant).emettre(modele, "u-1", ModeAcces.EDITION);

        JetonWopiService.Jeton jeton = service(maintenant).verifier(emis.valeur(), modele).orElseThrow();

        assertEquals("u-1", jeton.utilisateurId());
        assertEquals(ModeAcces.EDITION, jeton.mode());
        assertEquals(maintenant.plus(Duration.ofHours(4)), jeton.expiration());
        assertEquals(jeton.expiration(), emis.expiration());
    }

    @Test
    void unJetonFalsifieEstRefuse() {
        String valeur = service(maintenant).emettre(modele, "u-1", ModeAcces.LECTURE).valeur();
        // On remplace la charge par celle d'un jeton en édition, sans pouvoir la signer.
        String charge = service(maintenant).emettre(modele, "u-1", ModeAcces.EDITION).valeur().split("\\.")[0];
        String falsifie = charge + valeur.substring(valeur.indexOf('.'));

        assertTrue(service(maintenant).verifier(falsifie, modele).isEmpty());
        assertTrue(service(maintenant).verifier(valeur + "x", modele).isEmpty());
        assertTrue(service(maintenant).verifier("n'importe quoi", modele).isEmpty());
        assertTrue(service(maintenant).verifier(null, modele).isEmpty());
    }

    @Test
    void unJetonExpireEstRefuse() {
        String valeur = service(maintenant).emettre(modele, "u-1", ModeAcces.EDITION).valeur();

        assertTrue(service(maintenant.plus(Duration.ofHours(4))).verifier(valeur, modele).isEmpty());
        assertTrue(service(maintenant.plus(Duration.ofHours(3))).verifier(valeur, modele).isPresent());
    }

    @Test
    void unJetonNeVautQuePourSonModele() {
        String valeur = service(maintenant).emettre(modele, "u-1", ModeAcces.EDITION).valeur();

        assertTrue(service(maintenant).verifier(valeur, UUID.randomUUID()).isEmpty());
    }

    @Test
    void uneAutreCleNeReconnaitPasLeJeton() {
        String valeur = service(maintenant).emettre(modele, "u-1", ModeAcces.EDITION).valeur();
        JetonWopiService autre = new JetonWopiService("une-autre-cle-de-test-tout-aussi-longue-oui",
                Duration.ofHours(4), Clock.fixed(maintenant, ZoneOffset.UTC));

        assertTrue(autre.verifier(valeur, modele).isEmpty());
    }

    @Test
    void unSecretTropCourtEstRefuseEtSansSecretUneCleAleatoireEstTiree() {
        assertThrows(IllegalStateException.class, () -> new JetonWopiService("court", Duration.ofHours(1)));

        JetonWopiService sansSecret = new JetonWopiService("", Duration.ofHours(1));
        String valeur = sansSecret.emettre(modele, "u-1", ModeAcces.EDITION).valeur();
        assertTrue(sansSecret.verifier(valeur, modele).isPresent());
        assertTrue(new JetonWopiService("", Duration.ofHours(1)).verifier(valeur, modele).isEmpty());
    }
}
