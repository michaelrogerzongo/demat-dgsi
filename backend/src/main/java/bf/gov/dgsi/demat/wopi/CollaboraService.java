package bf.gov.dgsi.demat.wopi;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;
import org.xml.sax.InputSource;

import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;
import java.io.StringReader;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * L'adresse de l'éditeur Collabora pour un modèle. Collabora publie ses adresses dans /hosting/discovery.
 *
 * Trois adresses, car le navigateur, le backend et Collabora ne se voient pas de la même façon :
 * - url-publique : Collabora vu par le navigateur ;
 * - decouverte   : la découverte de Collabora, vue par le backend ;
 * - wopi.base    : les endpoints WOPI du backend, vus par Collabora (WOPISrc).
 */
@Service
public class CollaboraService {

    private static final Duration DUREE_CACHE = Duration.ofHours(1);
    static final String UI_DEFAUTS = "TextSidebar=false";

    private final URI urlDecouverte;
    private final String urlPublique;
    private final String baseWopi;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();

    private volatile Map<String, String> actions;
    private volatile Instant chargeLe = Instant.EPOCH;

    public CollaboraService(@Value("${demat.collabora.decouverte:http://localhost:9980/hosting/discovery}") String urlDecouverte,
                            @Value("${demat.collabora.url-publique:http://localhost:9980}") String urlPublique,
                            @Value("${demat.wopi.base:http://host.docker.internal:8080/api/wopi}") String baseWopi) {
        this.urlDecouverte = URI.create(urlDecouverte);
        this.urlPublique = urlPublique == null ? "" : urlPublique.replaceAll("/+$", "");
        this.baseWopi = baseWopi.replaceAll("/+$", "");
    }

    /** L'adresse à ouvrir dans l'iframe. En lecture, Collabora masque aussi ses outils d'édition. */
    public String urlEditeur(UUID modeleId, ModeAcces mode) {
        Map<String, String> a = actions();
        String src = a.getOrDefault("docx:edit", a.get("docx:view"));
        if (src == null) throw new IllegalStateException("L'éditeur Collabora ne sait pas ouvrir les fichiers .docx.");
        return construire(src, urlPublique, baseWopi + "/files/" + modeleId, mode);
    }

    static String construire(String urlsrc, String urlPublique, String wopiSrc, ModeAcces mode) {
        String url = urlsrc.replaceAll("<[^>]*>", "");
        if (urlPublique != null && !urlPublique.isEmpty()) url = reecrireOrigine(url, urlPublique);
        if (!url.contains("?")) url += "?";
        else if (!url.endsWith("?") && !url.endsWith("&")) url += "&";
        url += "WOPISrc=" + URLEncoder.encode(wopiSrc, StandardCharsets.UTF_8) + "&lang=fr"
                // Sans le panneau « Propriétés » : plus de place pour le document (réouvrable par le menu Affichage).
                + "&ui_defaults=" + URLEncoder.encode(UI_DEFAUTS, StandardCharsets.UTF_8);
        if (mode == ModeAcces.LECTURE) url += "&permission=readonly";
        return url;
    }

    private Map<String, String> actions() {
        Map<String, String> a = actions;
        if (a != null && Instant.now().isBefore(chargeLe.plus(DUREE_CACHE))) return a;
        synchronized (this) {
            try {
                HttpResponse<String> r = http.send(HttpRequest.newBuilder(urlDecouverte)
                        .timeout(Duration.ofSeconds(10)).GET().build(), HttpResponse.BodyHandlers.ofString());
                if (r.statusCode() != 200) throw new IllegalStateException("HTTP " + r.statusCode());
                actions = analyser(r.body());
                chargeLe = Instant.now();
                return actions;
            } catch (Exception e) {
                if (actions != null) return actions; // on garde la dernière découverte valide
                if (e instanceof InterruptedException) Thread.currentThread().interrupt();
                throw new IllegalStateException("L'éditeur Collabora ne répond pas. "
                        + "Vérifiez que le service « collabora » est démarré, puis réessayez dans une minute.", e);
            }
        }
    }

    /** Les couples « extension:action » → urlsrc du XML de découverte. */
    static Map<String, String> analyser(String xml) {
        try {
            DocumentBuilderFactory f = DocumentBuilderFactory.newInstance();
            f.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true); // contre les attaques XXE
            f.setAttribute(XMLConstants.ACCESS_EXTERNAL_DTD, "");
            f.setAttribute(XMLConstants.ACCESS_EXTERNAL_SCHEMA, "");
            NodeList noeuds = f.newDocumentBuilder().parse(new InputSource(new StringReader(xml)))
                    .getElementsByTagName("action");
            Map<String, String> resultat = new HashMap<>();
            for (int i = 0; i < noeuds.getLength(); i++) {
                Element e = (Element) noeuds.item(i);
                String ext = e.getAttribute("ext"), nom = e.getAttribute("name"), src = e.getAttribute("urlsrc");
                if (!ext.isEmpty() && !src.isEmpty()) resultat.putIfAbsent(ext + ":" + nom, src);
            }
            return resultat;
        } catch (Exception e) {
            throw new IllegalArgumentException("Découverte Collabora illisible.", e);
        }
    }

    static String reecrireOrigine(String url, String nouvelleOrigine) {
        URI u = URI.create(url);
        return nouvelleOrigine + url.substring((u.getScheme() + "://" + u.getRawAuthority()).length());
    }

    /** « http://hôte:port » d'une adresse : le frontend n'accepte que les messages de cette origine. */
    public static String origine(String url) {
        URI u = URI.create(url);
        return u.getScheme() + "://" + u.getRawAuthority();
    }
}
