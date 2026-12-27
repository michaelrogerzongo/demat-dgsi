package bf.gov.dgsi.demat.wopi;

import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class ValidateurDocxTest {

    private static String refus(byte[] fichier) {
        return assertThrows(IllegalArgumentException.class, () -> ValidateurDocx.valider(fichier)).getMessage();
    }

    private static byte[] avec(String nom, String contenu) {
        Map<String, String> parties = Docx.base();
        parties.put(nom, contenu);
        return Docx.zip(parties);
    }

    @Test
    void unDocxSainEstAccepte() {
        assertDoesNotThrow(() -> ValidateurDocx.valider(Docx.valide()));
    }

    @Test
    void lesFichiersVidesTropGrosOuQuiNeSontPasDesDocxSontRefuses() {
        assertTrue(refus(new byte[0]).contains("vide"));
        assertTrue(refus(null).contains("vide"));
        assertTrue(refus(new byte[(int) ValidateurDocx.TAILLE_MAX + 1]).contains("5 Mo"));
        assertTrue(refus("%PDF-1.7 pas un docx".getBytes()).contains("Word"));
        Map<String, String> sansDocument = Docx.base();
        sansDocument.remove("word/document.xml");
        assertTrue(refus(Docx.zip(sansDocument)).contains("Word"));
    }

    @Test
    void lesMacrosSontRefusees() {
        assertTrue(refus(avec("word/vbaProject.bin", "macro")).contains("macros"));
        Map<String, String> typeMacro = Docx.base();
        typeMacro.put("[Content_Types].xml", Docx.TYPES.replace("document.main+xml", "document.macroEnabled.main+xml"));
        assertTrue(refus(Docx.zip(typeMacro)).contains("macros"));
    }

    @Test
    void lesObjetsIncorporesSontRefuses() {
        assertTrue(refus(avec("word/embeddings/oleObject1.bin", "ole")).contains("OLE"));
    }

    @Test
    void uneRessourceExterneChargeeAutomatiquementEstRefusee() {
        String relations = "<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">"
                + "<Relationship Id=\"rId9\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/attachedTemplate\""
                + " Target=\"http://exemple.invalid/piege.dotm\" TargetMode=\"External\"/></Relationships>";

        assertTrue(refus(avec("word/_rels/settings.xml.rels", relations)).contains("ressource externe"));
    }

    @Test
    void unLienHypertexteExterneResteAccepte() {
        String relations = "<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">"
                + "<Relationship Id=\"rId9\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/hyperlink\""
                + " Target=\"https://www.gouvernement.gov.bf\" TargetMode=\"External\"/></Relationships>";

        assertDoesNotThrow(() -> ValidateurDocx.valider(avec("word/_rels/document.xml.rels", relations)));
    }

    @Test
    void touteRelationExterneAutreQuUnLienEstRefusee() {
        // Image externe, guillemets simples, espaces et casse : la liste blanche ne se contourne pas.
        String image = "<Relationships xmlns='http://schemas.openxmlformats.org/package/2006/relationships'>"
                + "<Relationship Id='rId5' Type='http://schemas.openxmlformats.org/officeDocument/2006/relationships/image'"
                + " Target='http://169.254.169.254/latest/meta-data/'  TargetMode = ' external '/></Relationships>";

        assertTrue(refus(avec("word/_rels/document.xml.rels", image)).contains("ressource externe"));
        assertTrue(refus(avec("word/_rels/Document.xml.RELS", image)).contains("ressource externe"));
    }

    @Test
    void unChampWordQuiChargeUnContenuExterneEstRefuse() {
        Map<String, String> parties = Docx.base();
        parties.put("word/document.xml", "<w:document xmlns:w=\"http://schemas.openxmlformats.org/wordprocessingml/2006/main\"><w:body>"
                + "<w:p><w:r><w:instrText> INCLUDE</w:instrText></w:r><w:r><w:instrText>PICTURE \"http://exemple.invalid/x.png\" </w:instrText></w:r></w:p>"
                + "</w:body></w:document>");
        assertTrue(refus(Docx.zip(parties)).contains("ressource externe"));

        parties.put("word/header1.xml", "<w:hdr xmlns:w=\"http://schemas.openxmlformats.org/wordprocessingml/2006/main\">"
                + "<w:fldSimple w:instr=\" INCLUDETEXT &quot;http://exemple.invalid/a.docx&quot; \"/></w:hdr>");
        parties.put("word/document.xml", Docx.DOCUMENT);
        assertTrue(refus(Docx.zip(parties)).contains("ressource externe"));
    }

    @Test
    void unChampVoisinNeMasquePasUnChampExterne() {
        Map<String, String> parties = Docx.base();
        parties.put("word/document.xml", "<w:document xmlns:w=\"http://schemas.openxmlformats.org/wordprocessingml/2006/main\"><w:body>"
                + "<w:p><w:r><w:instrText>PAGE</w:instrText></w:r><w:r><w:instrText>INCLUDEPICTURE \"http://exemple.invalid/x\"</w:instrText></w:r></w:p>"
                + "</w:body></w:document>");
        assertTrue(refus(Docx.zip(parties)).contains("ressource externe"));
    }

    @Test
    void leFormatStrictEtLesSousDossiersSontAussiVerifies() {
        Map<String, String> strict = Docx.base();
        strict.put("word/document.xml", "<w:document xmlns:w=\"http://purl.oclc.org/ooxml/wordprocessingml/main\"><w:body>"
                + "<w:p><w:fldSimple w:instr=\" INCLUDETEXT &quot;http://exemple.invalid/a&quot; \"/></w:p></w:body></w:document>");
        assertTrue(refus(Docx.zip(strict)).contains("ressource externe"));

        Map<String, String> glossaire = Docx.base();
        glossaire.put("word/glossary/document.xml", "<w:glossaryDocument xmlns:w=\"http://schemas.openxmlformats.org/wordprocessingml/2006/main\">"
                + "<w:p><w:r><w:instrText>LINK Excel.Sheet \"http://exemple.invalid/b.xlsx\"</w:instrText></w:r></w:p></w:glossaryDocument>");
        assertTrue(refus(Docx.zip(glossaire)).contains("ressource externe"));
    }

    @Test
    void unLienHypertexteReutilisePourUneImageEstRefuse() {
        Map<String, String> parties = Docx.base();
        parties.put("word/_rels/document.xml.rels", "<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">"
                + "<Relationship Id=\"rId7\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/hyperlink\""
                + " Target=\"http://169.254.169.254/\" TargetMode=\"External\"/></Relationships>");
        parties.put("word/document.xml", "<w:document xmlns:w=\"http://schemas.openxmlformats.org/wordprocessingml/2006/main\""
                + " xmlns:a=\"http://schemas.openxmlformats.org/drawingml/2006/main\""
                + " xmlns:r=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships\"><w:body>"
                + "<w:p><w:r><a:blip r:link=\"rId7\"/></w:r></w:p></w:body></w:document>");
        assertTrue(refus(Docx.zip(parties)).contains("ressource externe"));

        // Le même lien, utilisé par un vrai lien hypertexte, est accepté.
        parties.put("word/document.xml", "<w:document xmlns:w=\"http://schemas.openxmlformats.org/wordprocessingml/2006/main\""
                + " xmlns:r=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships\"><w:body>"
                + "<w:p><w:hyperlink r:id=\"rId7\"><w:r><w:t>site</w:t></w:r></w:hyperlink>"
                + "<w:r><w:instrText> HYPERLINK \"https://www.gouvernement.gov.bf\" </w:instrText></w:r></w:p></w:body></w:document>");
        assertDoesNotThrow(() -> ValidateurDocx.valider(Docx.zip(parties)));
    }

    @Test
    void lesRelationsSontRattacheesASaPartie() {
        assertEquals("word/document.xml", ValidateurDocx.partieSource("word/_rels/document.xml.rels"));
        assertEquals("", ValidateurDocx.partieSource("_rels/.rels"));
        assertEquals("word/glossary/document.xml", ValidateurDocx.partieSource("word/glossary/_rels/document.xml.rels"));
    }

    @Test
    void leMotLinkDansLeTexteNEstPasUnChamp() {
        Map<String, String> parties = Docx.base();
        parties.put("word/document.xml", Docx.DOCUMENT.replace("Bonjour", "Voir le LINK et l'IMPORT"));

        assertDoesNotThrow(() -> ValidateurDocx.valider(Docx.zip(parties)));
    }

    @Test
    void unePartieXmlIllisibleOuAvecDoctypeEstRefusee() {
        assertTrue(refus(avec("word/_rels/document.xml.rels", "<Relationships><pas fermé")).contains("illisible"));
        assertTrue(refus(avec("word/_rels/document.xml.rels",
                "<!DOCTYPE x [<!ENTITY e SYSTEM \"file:///etc/passwd\">]><Relationships>&e;</Relationships>")).contains("illisible"));
    }

    @Test
    void unePartieHorsDeLaListeBlancheEstRefusee() {
        assertTrue(refus(avec("word/document.bin", "<w:document/>")).contains("non admis"));
        assertTrue(refus(avec("word/media/image.svg", "<svg/>")).contains("non admis"));
    }

    @Test
    void unContenuXmlDeclarePourUnePartieNonXmlEstRefuse() {
        // word/media/x.png déclaré comme document XML échapperait aux contrôles : refusé.
        Map<String, String> surcharge = Docx.base();
        surcharge.put("[Content_Types].xml", Docx.TYPES.replace("</Types>",
                "<Override PartName=\"/word/media/x.png\" ContentType=\"application/vnd.openxmlformats-officedocument.wordprocessingml.document.main+xml\"/></Types>"));
        assertTrue(refus(Docx.zip(surcharge)).contains("contenu XML"));

        Map<String, String> defaut = Docx.base();
        defaut.put("[Content_Types].xml", Docx.TYPES.replace("<Override", "<Default Extension=\"png\" ContentType=\"application/xml\"/><Override"));
        assertTrue(refus(Docx.zip(defaut)).contains("contenu XML"));
    }

    @Test
    void leDocumentPrincipalDoitEtreCeluiQuiEstVerifie() {
        Map<String, String> parties = Docx.base();
        parties.put("_rels/.rels", "<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">"
                + "<Relationship Id=\"rId1\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument\""
                + " Target=\"word/autre.xml\"/></Relationships>");
        assertTrue(refus(Docx.zip(parties)).contains("Word"));

        parties.remove("_rels/.rels");
        assertTrue(refus(Docx.zip(parties)).contains("Word"));
    }

    @Test
    void unDocumentInclusEstRefuseMemeInterne() {
        String relations = "<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">"
                + "<Relationship Id=\"rId8\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/aFChunk\""
                + " Target=\"inclus.xml\"/></Relationships>";
        assertTrue(refus(avec("word/_rels/document.xml.rels", relations)).contains("inclus"));
    }

    @Test
    void laCasseDesNomsNeDetachePasLesRelationsDeLeurPartie() {
        Map<String, String> parties = Docx.base();
        parties.put("WORD/_RELS/DOCUMENT.XML.RELS", "<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">"
                + "<Relationship Id=\"rId7\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/hyperlink\""
                + " Target=\"http://169.254.169.254/\" TargetMode=\"External\"/></Relationships>");
        parties.put("word/document.xml", "<w:document xmlns:w=\"http://schemas.openxmlformats.org/wordprocessingml/2006/main\""
                + " xmlns:a=\"http://schemas.openxmlformats.org/drawingml/2006/main\""
                + " xmlns:r=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships\"><w:body>"
                + "<w:p><w:r><a:blip r:link=\"rId7\"/></w:r></w:p></w:body></w:document>");
        assertTrue(refus(Docx.zip(parties)).contains("ressource externe"));
    }

    @Test
    void lArchiveRenvoyeeEstReconstruiteAvecLesSeulesPartiesVerifiees() throws Exception {
        Map<String, String> parties = Docx.base();
        parties.put("word/media/logo.png", "image");
        byte[] recu = Docx.zip(parties);
        // Des octets cachés derrière l'archive ne doivent pas survivre.
        byte[] avecQueue = java.util.Arrays.copyOf(recu, recu.length + 9);
        System.arraycopy("cache-moi".getBytes(), 0, avecQueue, recu.length, 9);

        byte[] propre = ValidateurDocx.valider(recu);

        java.util.List<String> noms = new java.util.ArrayList<>();
        try (var zip = new java.util.zip.ZipInputStream(new java.io.ByteArrayInputStream(propre))) {
            for (var e = zip.getNextEntry(); e != null; e = zip.getNextEntry()) noms.add(e.getName());
        }
        assertEquals("[Content_Types].xml", noms.get(0));
        assertEquals(java.util.Set.of("[Content_Types].xml", "_rels/.rels", "word/document.xml", "word/media/logo.png"),
                java.util.Set.copyOf(noms));
        assertEquals(Docx.DOCUMENT, ValidateurDocx.partie(propre, "word/document.xml"));
        assertFalse(new String(ValidateurDocx.valider(avecQueue), java.nio.charset.StandardCharsets.ISO_8859_1).contains("cache-moi"));
    }

    @Test
    void lesCheminsQuiSortentDeLArchiveSontRefuses() {
        assertTrue(refus(avec("../../etc/passwd", "x")).contains("chemin interdit"));
    }
}
