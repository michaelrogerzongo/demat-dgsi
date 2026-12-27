package bf.gov.dgsi.demat.service;

import bf.gov.dgsi.demat.document.Document;
import bf.gov.dgsi.demat.document.TypeDocument;
import bf.gov.dgsi.demat.document.repo.DocumentRepository;
import bf.gov.dgsi.demat.document.repo.TypeDocumentRepository;
import bf.gov.dgsi.demat.dossier.Dossier;
import bf.gov.dgsi.demat.exception.RessourceIntrouvableException;
import bf.gov.dgsi.demat.service.HistoriqueService.AuteurInfo;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class DocumentServiceTest {

    @Mock private DocumentRepository documentRepository;
    @Mock private TypeDocumentRepository typeDocumentRepository;
    @Mock private AuditService auditService;

    private DocumentService service;

    private final AuteurInfo usager = AuteurInfo.of("citoyen1", "USAGER");
    private Dossier dossier;
    private TypeDocument typeDocument;

    @BeforeEach
    void setUp() {
        service = new DocumentService(documentRepository, typeDocumentRepository, auditService);
        dossier = new Dossier();
        dossier.setId(UUID.randomUUID());
        dossier.setReference("D-0042");
        typeDocument = new TypeDocument();
        typeDocument.setId(UUID.randomUUID());
        typeDocument.setNom("Acte de naissance");
        typeDocument.setFormatsAutorises("pdf,jpg,png");
        typeDocument.setTailleMaxMo(5);

        lenient().when(typeDocumentRepository.findById(typeDocument.getId()))
                .thenReturn(Optional.of(typeDocument));
        lenient().when(documentRepository.save(any(Document.class))).thenAnswer(inv -> {
            Document d = inv.getArgument(0);
            if (d.getId() == null) d.setId(UUID.randomUUID());
            return d;
        });
    }

    @Test
    void enregistrerUnPdfValide() {
        MultipartFile f = new MockMultipartFile(
                "fichier", "acte.pdf", "application/pdf", "contenu".getBytes());

        Document doc = service.enregistrer(dossier, typeDocument.getId(), "Acte de naissance",
                f, usager);

        assertNotNull(doc.getId());
        assertTrue(doc.getReference().startsWith("DOC-"));
        assertEquals("acte.pdf", doc.getFichierNom());
        assertEquals("application/pdf", doc.getFichierType());
        assertEquals("Acte de naissance", doc.getTypeDocument());
        verify(auditService).enregistrerSucces(eq("DOCUMENT"), any(), eq("CREATION"),
                eq(null), any(), eq(usager));
    }

    @Test
    void enregistrerRefuseUnFormatNonAutorise() {
        MultipartFile f = new MockMultipartFile(
                "fichier", "scan.exe", "application/x-msdownload", "MZ".getBytes());

        ChampValidationException e = assertThrows(ChampValidationException.class,
                () -> service.enregistrer(dossier, typeDocument.getId(), null, f, usager));

        assertTrue(e.getErreurs().get(0).contains("Format non autorisé"));
    }

    @Test
    void enregistrerRefuseUnFichierTropVolumineux() {
        byte[] contenu = new byte[6 * 1024 * 1024]; // 6 Mo > 5 Mo
        MultipartFile f = new MockMultipartFile(
                "fichier", "gros.pdf", "application/pdf", contenu);

        ChampValidationException e = assertThrows(ChampValidationException.class,
                () -> service.enregistrer(dossier, typeDocument.getId(), null, f, usager));

        assertTrue(e.getErreurs().get(0).contains("volumineux"));
    }

    @Test
    void enregistrerRefuseUnFichierVide() {
        MultipartFile f = new MockMultipartFile(
                "fichier", "vide.pdf", "application/pdf", new byte[0]);

        assertThrows(IllegalArgumentException.class,
                () -> service.enregistrer(dossier, typeDocument.getId(), null, f, usager));
    }

    @Test
    void enregistrerRefuseUnTypeDeDocumentInconnu() {
        UUID inconnu = UUID.randomUUID();
        lenient().when(typeDocumentRepository.findById(inconnu)).thenReturn(Optional.empty());
        MultipartFile f = new MockMultipartFile(
                "fichier", "acte.pdf", "application/pdf", "x".getBytes());

        assertThrows(RessourceIntrouvableException.class,
                () -> service.enregistrer(dossier, inconnu, null, f, usager));
    }

    @Test
    void listerRetourneLesDocumentsTries() {
        Document d1 = new Document();
        d1.setId(UUID.randomUUID());
        Document d2 = new Document();
        d2.setId(UUID.randomUUID());
        lenient().when(documentRepository.findByDossierIdOrderByDateCreationDesc(dossier.getId()))
                .thenReturn(List.of(d2, d1));

        List<Document> result = service.lister(dossier.getId());

        assertEquals(2, result.size());
        assertEquals(d2.getId(), result.get(0).getId());
    }
}
