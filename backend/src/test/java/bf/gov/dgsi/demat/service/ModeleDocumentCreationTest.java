package bf.gov.dgsi.demat.service;

import bf.gov.dgsi.demat.acte.ModeleDocument;
import bf.gov.dgsi.demat.acte.repo.ModeleDocumentRepository;
import bf.gov.dgsi.demat.dto.ModeleDocumentDto;
import bf.gov.dgsi.demat.organisation.Organisation;
import bf.gov.dgsi.demat.organisation.repo.OrganisationRepository;
import bf.gov.dgsi.demat.procedure.repo.ProcedureRepository;
import bf.gov.dgsi.demat.service.HistoriqueService.AuteurInfo;
import bf.gov.dgsi.demat.service.ModeleDocumentService.Source;
import bf.gov.dgsi.demat.wopi.ValidateurDocx;
import com.lowagie.text.Document;
import com.lowagie.text.Paragraph;
import com.lowagie.text.pdf.PdfWriter;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/** « Créer le modèle » : page vide, copie, import. */
@ExtendWith(MockitoExtension.class)
class ModeleDocumentCreationTest {

    @Mock private ModeleDocumentRepository modeles;
    @Mock private OrganisationRepository organisations;
    @Mock private ProcedureRepository procedures;
    @Mock private ConvertisseurPdf convertisseur;
    @Mock private AuditService audit;

    private final AuteurInfo manager = new AuteurInfo("m", "Salif", "AGENT", null, null);
    private final UUID org = UUID.randomUUID();
    private final Organisation dgsi = new Organisation();
    private ModeleDocumentService service;

    @BeforeEach
    void setUp() throws Exception {
        service = new ModeleDocumentService(modeles, organisations, procedures, convertisseur, new QrCodeService(), audit);
        dgsi.setId(org);
        dgsi.setNom("DGSI");
        lenient().when(organisations.findById(org)).thenReturn(Optional.of(dgsi));
        lenient().when(modeles.save(any())).thenAnswer(i -> i.getArgument(0));
        lenient().when(convertisseur.versPdf(any())).thenReturn(pdf());
    }

    private static byte[] pdf() throws Exception {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        Document d = new Document();
        PdfWriter.getInstance(d, out);
        d.open();
        d.add(new Paragraph("Contenu"));
        d.close();
        return out.toByteArray();
    }

    private static byte[] docx(Map<String, String> parties) throws IOException {
        ByteArrayOutputStream sortie = new ByteArrayOutputStream();
        try (ZipOutputStream zip = new ZipOutputStream(sortie)) {
            for (Map.Entry<String, String> p : parties.entrySet()) {
                zip.putNextEntry(new ZipEntry(p.getKey()));
                zip.write(p.getValue().getBytes());
                zip.closeEntry();
            }
        }
        return sortie.toByteArray();
    }

    private static Map<String, String> docxSain() {
        return new java.util.LinkedHashMap<>(Map.of(
                "[Content_Types].xml", "<Types xmlns=\"http://schemas.openxmlformats.org/package/2006/content-types\"/>",
                "_rels/.rels", "<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">"
                        + "<Relationship Id=\"rId1\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument\""
                        + " Target=\"word/document.xml\"/></Relationships>",
                "word/document.xml", "<w:document xmlns:w=\"http://schemas.openxmlformats.org/wordprocessingml/2006/main\">"
                        + "<w:body><w:p><w:r><w:t>{demandeur}</w:t></w:r></w:p></w:body></w:document>"));
    }

    private ModeleDocument enregistre() {
        ArgumentCaptor<ModeleDocument> m = ArgumentCaptor.forClass(ModeleDocument.class);
        verify(modeles).save(m.capture());
        return m.getValue();
    }

    @Test
    void unePageVideEstUnDocxSainAuNomDuModele() {
        ModeleDocumentDto d = service.creer(org, "Attestation de travail", Source.VIDE, null, null, null, manager);

        assertEquals("Attestation de travail", d.nom());
        assertEquals("Attestation de travail.docx", d.fichierNom());
        ModeleDocument m = enregistre();
        assertDoesNotThrow(() -> ValidateurDocx.valider(m.getFichierDonnees()));
        assertTrue(DocxModele.lire(m.getFichierDonnees()).variables().isEmpty());
        assertSame(dgsi, m.getOrganisation());
    }

    @Test
    void unePageVideDemandeUnNom() {
        assertThrows(IllegalArgumentException.class, () -> service.creer(org, " ", Source.VIDE, null, null, null, manager));
        verify(modeles, never()).save(any());
    }

    @Test
    void laCopieGardeLeContenuSansToucherALOriginal() throws Exception {
        byte[] contenu = docx(docxSain());
        ModeleDocument original = new ModeleDocument();
        UUID source = UUID.randomUUID();
        original.setId(source);
        original.setNom("Certificat");
        original.setFichierNom("certificat.docx");
        original.setFichierDonnees(contenu);
        when(modeles.findById(source)).thenReturn(Optional.of(original));
        when(modeles.lister(any())).thenReturn(List.of(new ModeleDocumentDto(source, "Certificat", "certificat.docx", org, "DGSI", null, 1)));

        ModeleDocumentDto copie = service.creer(org, "", Source.COPIE, source, null, null, manager);

        assertEquals("Copie de Certificat", copie.nom());
        ModeleDocument m = enregistre();
        assertNotSame(original, m);
        // Le fichier enregistré est l'archive reconstruite par le contrôle de sécurité : même contenu.
        assertEquals(DocxModele.lire(contenu).variables(), DocxModele.lire(m.getFichierDonnees()).variables());
        assertNotSame(contenu, m.getFichierDonnees());
        assertEquals("Certificat", original.getNom());
    }

    @Test
    void onNeCopiePasUnModeleQueLOrganisationNePeutPasUtiliser() {
        when(modeles.lister(any())).thenReturn(List.of());

        assertThrows(IllegalArgumentException.class,
                () -> service.creer(org, "X", Source.COPIE, UUID.randomUUID(), null, null, manager));
        verify(modeles, never()).save(any());
    }

    @Test
    void lImportAccepteUnDocxSainEtRefuseUnFichierPiege() throws Exception {
        ModeleDocumentDto d = service.creer(org, "", Source.IMPORT, null, "C:\\Mes documents\\attestation.docx", docx(docxSain()), manager);
        assertEquals("attestation", d.nom());
        assertEquals("attestation.docx", d.fichierNom());

        Map<String, String> piege = docxSain();
        piege.put("word/vbaProject.bin", "macro");
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> service.creer(org, "Piège", Source.IMPORT, null, "piege.docx", docx(piege), manager));
        assertTrue(e.getMessage().contains("macros"));
        assertThrows(IllegalArgumentException.class, () -> service.creer(org, "Rien", Source.IMPORT, null, null, null, manager));
        assertThrows(IllegalArgumentException.class, () -> service.creer(org, "Rien", null, null, null, null, manager));
    }
}
