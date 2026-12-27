package bf.gov.dgsi.demat.service;

import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;

import static org.junit.jupiter.api.Assertions.*;

class DocxModeleTest {

    static byte[] docx(String corps) throws IOException {
        return zip(Map.of(
                "[Content_Types].xml", "<Types xmlns=\"http://schemas.openxmlformats.org/package/2006/content-types\"/>",
                "_rels/.rels", "<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">"
                        + "<Relationship Id=\"rId1\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument\""
                        + " Target=\"word/document.xml\"/></Relationships>",
                "word/document.xml", document(corps)));
    }

    private static String document(String corps) {
        return "<w:document xmlns:w=\"http://schemas.openxmlformats.org/wordprocessingml/2006/main\"><w:body>"
                + corps + "</w:body></w:document>";
    }

    private static byte[] zip(Map<String, String> fichiers) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (ZipOutputStream z = new ZipOutputStream(out)) {
            for (var f : fichiers.entrySet()) {
                z.putNextEntry(new ZipEntry(f.getKey()));
                z.write(f.getValue().getBytes(StandardCharsets.UTF_8));
            }
        }
        return out.toByteArray();
    }

    private static String xml(byte[] docx) throws IOException {
        try (ZipInputStream z = new ZipInputStream(new ByteArrayInputStream(docx))) {
            for (ZipEntry e = z.getNextEntry(); e != null; e = z.getNextEntry()) {
                if (e.getName().equals("word/document.xml")) return new String(z.readAllBytes(), StandardCharsets.UTF_8);
            }
        }
        return "";
    }

    private static String texte(byte[] docx) throws IOException {
        return xml(docx).replaceAll("<[^>]+>", "");
    }

    @Test
    void remplitUneInformationDecoupeeParWord() throws IOException {
        byte[] modele = docx("<w:p><w:r><w:t>Né : {dem</w:t></w:r><w:r><w:rPr><w:b/></w:rPr><w:t>ande</w:t></w:r>"
                + "<w:r><w:t>ur}, {VILLE} et {VILLE}.</w:t></w:r></w:p>");

        assertEquals(Set.of("demandeur", "VILLE"), DocxModele.lire(modele).variables());
        byte[] rempli = DocxModele.lire(modele).remplir(c -> c.equals("VILLE") ? "Pô & <Léo>" : "Awa {VILLE}");

        assertEquals("Né : Awa {VILLE}, Pô &amp; &lt;Léo&gt; et Pô &amp; &lt;Léo&gt;.", texte(rempli));
        assertTrue(xml(rempli).contains("<w:b/>"));
    }

    @Test
    void accepteLesCodesDeLAncienDeliacte() throws IOException {
        byte[] modele = docx("<w:p><w:r><w:t>Nom : $</w:t></w:r><w:r><w:t>{</w:t></w:r><w:r><w:t>NOM</w:t></w:r>"
                + "<w:r><w:t>}, 100 $</w:t></w:r></w:p>");

        assertEquals(Set.of("NOM"), DocxModele.lire(modele).variables());
        assertEquals("Nom : Kaboré, 100 $", texte(DocxModele.lire(modele).remplir(c -> "Kaboré")));
    }

    @Test
    void uneReponseSurPlusieursLignesNeCassePasLeDocument() throws IOException {
        byte[] rempli = DocxModele.lire(docx("<w:p><w:r><w:t>{A}</w:t></w:r></w:p>")).remplir(c -> "un\n\u0001deux");
        assertEquals("un deux", texte(rempli));
        assertDoesNotThrow(() -> DocxModele.lire(rempli));
    }

    @Test
    void refuseUnFichierQuiNEstPasDuWord() {
        assertThrows(IllegalArgumentException.class, () -> DocxModele.lire("bonjour".getBytes(StandardCharsets.UTF_8)));
        assertThrows(IllegalArgumentException.class, () -> DocxModele.lire(zip(Map.of("a.txt", "a"))));
    }

    @Test
    void refuseLesFichiersExterieursMaisPasLesLiens() throws IOException {
        String relation = "<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">"
                + "<Relationship Id=\"r1\" Type=\"http://x/%s\" Target=\"http://exemple.bf/a\" TargetMode=\"External\"/></Relationships>";
        byte[] image = zip(Map.of("word/document.xml", document(""), "word/_rels/document.xml.rels", relation.formatted("image")));
        byte[] lien = zip(Map.of("word/document.xml", document(""), "word/_rels/document.xml.rels", relation.formatted("hyperlink")));

        assertThrows(IllegalArgumentException.class, () -> DocxModele.lire(image));
        assertDoesNotThrow(() -> DocxModele.lire(lien));
        assertThrows(IllegalArgumentException.class, () -> DocxModele.lire(
                docx("<w:p><w:r><w:instrText>INCLUDE</w:instrText></w:r><w:r><w:instrText>TEXT \"/etc/passwd\"</w:instrText></w:r></w:p>")));
    }

    @Test
    void refuseUneEntiteXmlExterne() {
        assertThrows(IllegalArgumentException.class, () -> DocxModele.lire(zip(Map.of("word/document.xml",
                "<!DOCTYPE a [<!ENTITY x SYSTEM \"file:///etc/passwd\">]><a>&x;</a>"))).variables());
    }
}
