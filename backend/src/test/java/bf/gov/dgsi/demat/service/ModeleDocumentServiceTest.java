package bf.gov.dgsi.demat.service;

import bf.gov.dgsi.demat.acte.ModeleDocument;
import bf.gov.dgsi.demat.acte.repo.ModeleDocumentRepository;
import bf.gov.dgsi.demat.exception.ConflitException;
import bf.gov.dgsi.demat.organisation.Organisation;
import bf.gov.dgsi.demat.organisation.repo.OrganisationRepository;
import bf.gov.dgsi.demat.procedure.Procedure;
import bf.gov.dgsi.demat.procedure.repo.ProcedureRepository;
import bf.gov.dgsi.demat.service.HistoriqueService.AuteurInfo;
import com.lowagie.text.Document;
import com.lowagie.text.Paragraph;
import com.lowagie.text.pdf.PdfReader;
import com.lowagie.text.pdf.PdfWriter;
import com.lowagie.text.pdf.parser.PdfTextExtractor;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.io.ByteArrayOutputStream;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ModeleDocumentServiceTest {

    @Mock private ModeleDocumentRepository modeles;
    @Mock private OrganisationRepository organisations;
    @Mock private ProcedureRepository procedures;
    @Mock private ConvertisseurPdf convertisseur;
    @Mock private AuditService audit;

    private final AuteurInfo admin = new AuteurInfo("a", "Mariam", "AGENT", null, null);
    private final UUID org = UUID.randomUUID();
    private ModeleDocumentService service;
    private byte[] docx;

    @BeforeEach
    void setUp() throws Exception {
        service = new ModeleDocumentService(modeles, organisations, procedures, convertisseur, new QrCodeService(), audit);
        docx = DocxModeleTest.docx("<w:p><w:r><w:t>{demandeur}</w:t></w:r></w:p>");
        Organisation o = new Organisation();
        o.setNom("DGSI");
        lenient().when(organisations.findById(org)).thenReturn(Optional.of(o));
        lenient().when(modeles.save(any())).thenAnswer(i -> i.getArgument(0));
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

    @Test
    void ajouteUnModeleEtReprendLeNomDuFichier() throws Exception {
        when(convertisseur.versPdf(any())).thenReturn(pdf());

        var vue = service.ajouter(org, " ", "C:\\docs\\Attestation.docx", docx, admin);

        assertEquals("Attestation", vue.nom());
        assertEquals("Attestation.docx", vue.fichierNom());
    }

    @Test
    void refuseUnAutreFormatUnDoublonOuUnFichierInconvertible() {
        assertThrows(IllegalArgumentException.class, () -> service.ajouter(org, "A", "a.doc", docx, admin));
        assertThrows(IllegalArgumentException.class, () -> service.ajouter(org, "A", "a.docx", new byte[6 * 1024 * 1024], admin));
        when(modeles.existsByOrganisationIdAndNomIgnoreCase(org, "A")).thenReturn(true);
        assertThrows(ConflitException.class, () -> service.ajouter(org, "A", "a.docx", docx, admin));
        when(convertisseur.versPdf(any())).thenThrow(new IllegalStateException("conversion"));
        assertThrows(IllegalStateException.class, () -> service.ajouter(org, "B", "b.docx", docx, admin));
        verify(modeles, never()).save(any());
    }

    @Test
    void refuseDeSupprimerUnModeleUtilise() {
        UUID id = UUID.randomUUID();
        Procedure p = new Procedure();
        p.setLibelle("Certificat");
        when(modeles.findById(id)).thenReturn(Optional.of(new ModeleDocument()));
        when(procedures.findByModeleDocumentId(id)).thenReturn(List.of(p));

        assertTrue(assertThrows(ConflitException.class, () -> service.supprimer(id, admin)).getMessage().contains("Certificat"));
        verify(modeles, never()).delete(any());
    }

    @Test
    void lePdfPorteLaReferenceDeVerification() throws Exception {
        UUID id = UUID.randomUUID();
        ModeleDocument m = new ModeleDocument();
        m.setFichierDonnees(docx);
        when(modeles.findById(id)).thenReturn(Optional.of(m));
        when(convertisseur.versPdf(any())).thenReturn(pdf());

        byte[] resultat = service.produire(id, code -> "Awa", "ACT-2026-ABC");

        String texte = new PdfTextExtractor(new PdfReader(resultat)).getTextFromPage(1);
        assertTrue(texte.contains("Contenu") && texte.contains("ACT-2026-ABC"));
    }
}
