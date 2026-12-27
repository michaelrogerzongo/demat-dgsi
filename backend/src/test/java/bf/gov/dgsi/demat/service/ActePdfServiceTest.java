package bf.gov.dgsi.demat.service;

import bf.gov.dgsi.demat.acte.ActeDelivre;
import bf.gov.dgsi.demat.acte.StatutActe;
import bf.gov.dgsi.demat.acte.repo.ActeDelivreRepository;
import bf.gov.dgsi.demat.dossier.Dossier;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.thymeleaf.TemplateEngine;
import org.thymeleaf.context.Context;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ActePdfServiceTest {

    @Mock private ActeDelivreRepository acteRepository;
    @Mock private QrCodeService qrCodeService;
    @Mock private TemplateEngine templateEngine;

    private ActePdfService service;

    private final UUID acteId = UUID.randomUUID();
    private final String reference = "ACT-2026-ABCDEF012345";

    @BeforeEach
    void setUp() {
        service = new ActePdfService(acteRepository, qrCodeService, templateEngine);
        lenient().when(qrCodeService.genererBase64(anyString())).thenReturn("QRBASE64");
    }

    private ActeDelivre acteValide() {
        Dossier dossier = new Dossier();
        dossier.setReference("D-0042");
        dossier.setUsagerNom("Fatimata Ilboudo");

        ActeDelivre a = new ActeDelivre();
        a.setId(acteId);
        a.setReference(reference);
        a.setTypeActe("EXTRAIT_CASIER_JUDICIAIRE");
        a.setLibelle("Extrait de casier judiciaire");
        a.setStatut(StatutActe.VALIDE);
        a.setDateDelivrance(Instant.parse("2026-12-13T10:00:00Z"));
        a.setAgentDelivreurNom("Awa Traoré");
        a.setDossier(dossier);
        return a;
    }

    @Test
    void pdfParReferenceGenereUnPdfAvecEnTete() {
        when(acteRepository.findByReference(reference)).thenReturn(acteValide());
        when(templateEngine.process(eq("acte-template"), any(Context.class))).thenReturn(
                "<!DOCTYPE html><html xmlns=\"http://www.w3.org/1999/xhtml\">" +
                "<head><title>Acte</title></head><body><p>Acte</p></body></html>");

        byte[] pdf = service.genererPdf(reference);

        assertNotNull(pdf);
        assertTrue(pdf.length > 0);
        assertTrue(pdf.length > 3 && pdf[0] == 0x25 && pdf[1] == 0x50 && pdf[2] == 0x44 && pdf[3] == 0x46);
        verify(qrCodeService).genererBase64(anyString());
        verify(templateEngine).process(eq("acte-template"), any(Context.class));
    }

    @Test
    void leTexteFigeEstDecoupeEnParagraphesSansLigneVide() {
        ActeDelivre a = acteValide();
        a.setContenuJson("{\"texte\": \"Premier.\\n\\nSecond.\", \"organisation\": \"Mairie\"}");
        when(acteRepository.findByReference(reference)).thenReturn(a);
        var contexte = org.mockito.ArgumentCaptor.forClass(Context.class);
        when(templateEngine.process(eq("acte-template"), contexte.capture())).thenReturn(
                "<!DOCTYPE html><html xmlns=\"http://www.w3.org/1999/xhtml\"><head><title>A</title></head><body><p>A</p></body></html>");

        service.genererPdf(reference);

        assertEquals(java.util.List.of("Premier.", "Second."), contexte.getValue().getVariable("paragraphes"));
        assertEquals("Mairie", contexte.getValue().getVariable("organisation"));
    }

    @Test
    void pdfParIdFonctionne() {
        when(acteRepository.findById(acteId)).thenReturn(Optional.of(acteValide()));
        when(templateEngine.process(eq("acte-template"), any(Context.class))).thenReturn(
                "<!DOCTYPE html><html xmlns=\"http://www.w3.org/1999/xhtml\"><head><title>A</title></head><body><p>A</p></body></html>");

        byte[] pdf = service.genererPdf(acteId);
        assertNotNull(pdf);
        assertTrue(pdf.length > 0);
    }

    @Test
    void referenceInconnueEchoue() {
        when(acteRepository.findByReference("INCONNUE")).thenReturn(null);
        assertThrows(IllegalArgumentException.class, () -> service.genererPdf("INCONNUE"));
        verify(templateEngine, never()).process(anyString(), any(Context.class));
    }

    @Test
    void referenceVideEchoue() {
        assertThrows(IllegalArgumentException.class, () -> service.genererPdf(""));
        assertThrows(IllegalArgumentException.class, () -> service.genererPdf((String) null));
    }
}
