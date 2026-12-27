package bf.gov.dgsi.demat.wopi;

import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;
import java.util.UUID;

/**
 * Endpoints WOPI, appelés par Collabora et jamais par le navigateur.
 * Ils n'utilisent pas Keycloak : c'est le jeton WOPI (access_token), vérifié à chaque appel, qui les protège.
 */
@RestController
@RequestMapping("/wopi/files")
public class WopiController {

    private static final Logger log = LoggerFactory.getLogger(WopiController.class);

    private final WopiService wopi;

    public WopiController(WopiService wopi) {
        this.wopi = wopi;
    }

    /** CheckFileInfo */
    @GetMapping(value = "/{id}", produces = MediaType.APPLICATION_JSON_VALUE)
    public Map<String, Object> informations(@PathVariable UUID id,
                                            @RequestParam(value = "access_token", required = false) String jeton) {
        return wopi.informations(id, jeton);
    }

    /** GetFile */
    @GetMapping("/{id}/contents")
    public ResponseEntity<byte[]> lire(@PathVariable UUID id,
                                       @RequestParam(value = "access_token", required = false) String jeton) {
        WopiService.Contenu c = wopi.lire(id, jeton);
        return ResponseEntity.ok()
                .header("X-WOPI-ItemVersion", Integer.toString(c.version()))
                .contentType(MediaType.APPLICATION_OCTET_STREAM)
                .body(c.octets());
    }

    /** PutFile */
    @PostMapping(value = "/{id}/contents", produces = MediaType.APPLICATION_JSON_VALUE)
    public Map<String, Object> ecrire(@PathVariable UUID id,
                                      @RequestParam(value = "access_token", required = false) String jeton,
                                      @RequestHeader(value = "X-COOL-WOPI-Timestamp", required = false) String horodatage,
                                      @RequestHeader(value = "X-LOOL-WOPI-Timestamp", required = false) String horodatageAncien,
                                      @RequestHeader(value = HttpHeaders.CONTENT_LENGTH, required = false) Long longueur,
                                      @RequestBody(required = false) byte[] corps,
                                      HttpServletRequest http) {
        if (longueur != null && longueur > ValidateurDocx.TAILLE_MAX) {
            throw new WopiException(413, "Le modèle dépasse 5 Mo.");
        }
        return wopi.ecrire(id, jeton, corps, horodatage != null ? horodatage : horodatageAncien,
                http.getRemoteAddr(), http.getHeader("User-Agent"));
    }

    /** Lock, Unlock, PutRelativeFile… ne sont pas proposés (SupportsLocks=false, UserCanNotWriteRelative=true). */
    @PostMapping("/{id}")
    public ResponseEntity<Void> autresOperations(@PathVariable UUID id) {
        return ResponseEntity.status(HttpStatus.NOT_IMPLEMENTED).build();
    }

    @ExceptionHandler(WopiException.class)
    public ResponseEntity<Map<String, Object>> erreurWopi(WopiException e) {
        log.info("WOPI refusé ({}) : {}", e.statut(), e.getMessage());
        return ResponseEntity.status(e.statut()).contentType(MediaType.APPLICATION_JSON).body(e.corps());
    }

    /** Fichier refusé par ValidateurDocx, ou identifiant mal formé. */
    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<Map<String, Object>> fichierRefuse(IllegalArgumentException e) {
        log.info("WOPI : fichier refusé : {}", e.getMessage());
        return ResponseEntity.badRequest().contentType(MediaType.APPLICATION_JSON).body(Map.of());
    }
}
