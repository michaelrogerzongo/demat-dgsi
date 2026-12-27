package bf.gov.dgsi.demat.wopi;

import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class CollaboraServiceTest {

    private static final String DECOUVERTE = """
            <wopi-discovery><net-zone name="external-http">
              <app name="writer">
                <action default="true" ext="docx" name="edit" urlsrc="http://collabora:9980/browser/abc123/cool.html?"/>
                <action ext="odt" name="edit" urlsrc="http://collabora:9980/browser/abc123/cool.html?"/>
              </app>
              <app name="Capabilities"><action ext="" name="getinfo" urlsrc="http://collabora:9980/hosting/capabilities"/></app>
            </net-zone></wopi-discovery>""";

    @Test
    void laDecouverteDonneLAdresseDEditionDesDocx() {
        Map<String, String> actions = CollaboraService.analyser(DECOUVERTE);

        assertEquals("http://collabora:9980/browser/abc123/cool.html?", actions.get("docx:edit"));
        assertFalse(actions.containsKey(":getinfo"));
    }

    @Test
    void uneDecouverteAvecDoctypeEstRefuseeContreLesAttaquesXxe() {
        String piege = "<?xml version=\"1.0\"?><!DOCTYPE x [<!ENTITY e SYSTEM \"file:///etc/passwd\">]>"
                + "<wopi-discovery><action ext=\"docx\" name=\"edit\" urlsrc=\"&e;\"/></wopi-discovery>";

        assertThrows(IllegalArgumentException.class, () -> CollaboraService.analyser(piege));
    }

    @Test
    void lAdresseEstVueDuNavigateurEtPorteWopiSrc() {
        String url = CollaboraService.construire("http://collabora:9980/browser/abc123/cool.html?<ui=UI_LLCC&>",
                "http://localhost:9980", "http://backend:8080/api/wopi/files/42", ModeAcces.EDITION);

        assertEquals("http://localhost:9980/browser/abc123/cool.html?WOPISrc="
                + "http%3A%2F%2Fbackend%3A8080%2Fapi%2Fwopi%2Ffiles%2F42&lang=fr&ui_defaults=TextSidebar%3Dfalse", url);
        assertEquals("http://localhost:9980", CollaboraService.origine(url));
    }

    @Test
    void enLectureSeuleCollaboraLeSaitAussi() {
        String url = CollaboraService.construire("http://collabora:9980/cool.html?a=1",
                "", "http://backend:8080/api/wopi/files/42", ModeAcces.LECTURE);

        assertTrue(url.startsWith("http://collabora:9980/cool.html?a=1&WOPISrc="));
        assertTrue(url.endsWith("&permission=readonly"));
    }

    @Test
    void collaboraInjoignableDonneUnMessageClair() {
        CollaboraService service = new CollaboraService("http://127.0.0.1:1/hosting/discovery",
                "http://localhost:9980", "http://backend:8080/api/wopi");

        IllegalStateException e = assertThrows(IllegalStateException.class,
                () -> service.urlEditeur(UUID.randomUUID(), ModeAcces.EDITION));
        assertTrue(e.getMessage().contains("Collabora ne répond pas"));
    }
}
