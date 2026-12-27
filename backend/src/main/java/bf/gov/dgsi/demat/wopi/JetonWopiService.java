package bf.gov.dgsi.demat.wopi;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Optional;
import java.util.UUID;

/**
 * Les jetons que Collabora présente au backend (paramètre access_token des appels WOPI).
 * Signés HMAC-SHA256, liés à un modèle, un utilisateur et un mode, et limités dans le temps.
 * Ce ne sont jamais les jetons Keycloak.
 *
 * Sans WOPI_SECRET, une clé aléatoire est tirée au démarrage : les éditeurs ouverts
 * doivent alors être rouverts après un redémarrage du backend.
 */
@Service
public class JetonWopiService {

    private static final Logger log = LoggerFactory.getLogger(JetonWopiService.class);
    private static final String ALGORITHME = "HmacSHA256";
    private static final int LONGUEUR_MIN = 32;
    private static final Base64.Encoder B64 = Base64.getUrlEncoder().withoutPadding();
    private static final Base64.Decoder D64 = Base64.getUrlDecoder();

    /** Ce que le jeton autorise. */
    public record Jeton(UUID modeleId, String utilisateurId, ModeAcces mode, Instant expiration) { }

    public record JetonEmis(String valeur, Instant expiration) { }

    private final byte[] cle;
    private final Duration duree;
    private final Clock horloge;

    @Autowired
    public JetonWopiService(@Value("${demat.wopi.secret:}") String secret,
                            @Value("${demat.wopi.duree-jeton:PT4H}") Duration duree) {
        this(secret, duree, Clock.systemUTC());
    }

    JetonWopiService(String secret, Duration duree, Clock horloge) {
        if (secret == null || secret.isBlank()) {
            byte[] aleatoire = new byte[32];
            new SecureRandom().nextBytes(aleatoire);
            this.cle = aleatoire;
            log.warn("WOPI_SECRET n'est pas défini : clé aléatoire. Les éditeurs ouverts devront être rouverts après un redémarrage.");
        } else {
            if (secret.length() < LONGUEUR_MIN) {
                throw new IllegalStateException("WOPI_SECRET doit contenir au moins " + LONGUEUR_MIN + " caractères.");
            }
            this.cle = secret.getBytes(StandardCharsets.UTF_8);
        }
        this.duree = duree;
        this.horloge = horloge;
    }

    public JetonEmis emettre(UUID modeleId, String utilisateurId, ModeAcces mode) {
        Instant expiration = horloge.instant().plus(duree);
        String contenu = modeleId + "|" + utilisateurId + "|" + mode.name() + "|" + expiration.toEpochMilli();
        String charge = B64.encodeToString(contenu.getBytes(StandardCharsets.UTF_8));
        return new JetonEmis(charge + "." + B64.encodeToString(signer(charge)), expiration);
    }

    /** Vide si le jeton est absent, falsifié, expiré ou fait pour un autre modèle. */
    public Optional<Jeton> verifier(String valeur, UUID modeleId) {
        if (valeur == null || modeleId == null) return Optional.empty();
        int point = valeur.indexOf('.');
        if (point <= 0) return Optional.empty();
        String charge = valeur.substring(0, point);
        try {
            if (!MessageDigest.isEqual(signer(charge), D64.decode(valeur.substring(point + 1)))) return Optional.empty();
            String[] champs = new String(D64.decode(charge), StandardCharsets.UTF_8).split("\\|");
            if (champs.length != 4) return Optional.empty();
            Jeton jeton = new Jeton(UUID.fromString(champs[0]), champs[1], ModeAcces.valueOf(champs[2]),
                    Instant.ofEpochMilli(Long.parseLong(champs[3])));
            if (!jeton.modeleId().equals(modeleId) || !horloge.instant().isBefore(jeton.expiration())) {
                return Optional.empty();
            }
            return Optional.of(jeton);
        } catch (IllegalArgumentException e) { // base64, UUID, mode ou nombre mal formé
            return Optional.empty();
        }
    }

    private byte[] signer(String charge) {
        try {
            Mac mac = Mac.getInstance(ALGORITHME);
            mac.init(new SecretKeySpec(cle, ALGORITHME));
            return mac.doFinal(charge.getBytes(StandardCharsets.UTF_8));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Signature du jeton WOPI impossible.", e);
        }
    }
}
