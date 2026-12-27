package bf.gov.dgsi.demat.service;

import bf.gov.dgsi.demat.document.TypeDocument;
import bf.gov.dgsi.demat.document.repo.TypeDocumentRepository;
import bf.gov.dgsi.demat.dto.ReferentielAdminDto.TypeDocumentCreation;
import bf.gov.dgsi.demat.dto.ReferentielAdminDto.TypeDocumentModification;
import bf.gov.dgsi.demat.dto.ReferentielAdminDto.TypeDocumentVue;
import bf.gov.dgsi.demat.exception.ConflitException;
import bf.gov.dgsi.demat.exception.RessourceIntrouvableException;
import bf.gov.dgsi.demat.procedure.repo.OperationDocumentExigeRepository;
import bf.gov.dgsi.demat.service.HistoriqueService.AuteurInfo;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class TypeDocumentServiceTest {

    @Mock private TypeDocumentRepository repository;
    @Mock private AuditService auditService;
    @Mock private OperationDocumentExigeRepository documentExigeRepository;

    private TypeDocumentService service;

    private final AuteurInfo admin = new AuteurInfo("kc-1", "admin", "ADMIN", null, null);

    @BeforeEach
    void setUp() {
        service = new TypeDocumentService(repository, auditService, documentExigeRepository);
        lenient().when(documentExigeRepository.existsByTypeDocumentId(any())).thenReturn(false);
        lenient().when(repository.save(any(TypeDocument.class))).thenAnswer(inv -> {
            TypeDocument t = inv.getArgument(0);
            if (t.getId() == null) t.setId(UUID.randomUUID());
            return t;
        });
    }

    private static TypeDocument doc(String nom, String formats, int taille) {
        TypeDocument t = new TypeDocument();
        t.setId(UUID.randomUUID());
        t.setNom(nom);
        t.setFormatsAutorises(formats);
        t.setTailleMaxMo(taille);
        return t;
    }

    @Test
    void listerRetourneLesFormatsEnListe() {
        lenient().when(repository.findAllByOrderByNomAsc())
                .thenReturn(List.of(doc("Acte de naissance", "pdf,jpg,png", 5)));
        List<TypeDocumentVue> vues = service.lister();
        assertEquals(1, vues.size());
        assertEquals(List.of("pdf", "jpg", "png"), vues.get(0).formats());
        assertEquals(5, vues.get(0).tailleMaxMo());
    }

    @Test
    void creerJointLesFormatsEnMinusculesSansDoublons() {
        lenient().when(repository.existsByNomIgnoreCase("Acte de naissance")).thenReturn(false);
        TypeDocumentVue v = service.creer(new TypeDocumentCreation(
                "Acte de naissance", List.of("PDF", "jpg", "pdf", " PNG "), 5), admin);
        assertEquals(List.of("pdf", "jpg", "png"), v.formats());
        verify(auditService).enregistrerSucces(eq("TYPE_DOCUMENT"), any(UUID.class), eq("CREATION"),
                isNull(), any(), eq(admin));
    }

    @Test
    void creerRefuseUnNomDejaPris() {
        lenient().when(repository.existsByNomIgnoreCase("Acte de naissance")).thenReturn(true);
        assertThrows(ConflitException.class, () -> service.creer(
                new TypeDocumentCreation("Acte de naissance", List.of("pdf"), 5), admin));
    }

    @Test
    void creerRefuseDesFormatsVides() {
        lenient().when(repository.existsByNomIgnoreCase("X")).thenReturn(false);
        assertThrows(IllegalArgumentException.class, () -> service.creer(
                new TypeDocumentCreation("X", List.of("   "), 5), admin));
    }

    @Test
    void creerRefuseUneTailleHorsBornes() {
        lenient().when(repository.existsByNomIgnoreCase("X")).thenReturn(false);
        assertThrows(IllegalArgumentException.class, () -> service.creer(
                new TypeDocumentCreation("X", List.of("pdf"), 0), admin));
        assertThrows(IllegalArgumentException.class, () -> service.creer(
                new TypeDocumentCreation("X", List.of("pdf"), 500), admin));
    }

    @Test
    void modifierRemplaceLesChampsEtAudite() {
        TypeDocument t = doc("Acte de naissance", "pdf,jpg,png", 5);
        lenient().when(repository.findById(t.getId())).thenReturn(Optional.of(t));
        lenient().when(repository.findByNomIgnoreCase("Acte de naissance révisé")).thenReturn(Optional.empty());

        TypeDocumentVue v = service.modifier(t.getId(), new TypeDocumentModification(
                "Acte de naissance révisé", List.of("pdf", "docx"), 10), admin);
        assertEquals(List.of("pdf", "docx"), v.formats());
        assertEquals(10, v.tailleMaxMo());
        verify(auditService).enregistrerSucces(eq("TYPE_DOCUMENT"), eq(t.getId()), eq("MODIFICATION"),
                any(), any(), eq(admin));
    }

    @Test
    void modifierTypeInconnuEchoue() {
        UUID id = UUID.randomUUID();
        lenient().when(repository.findById(id)).thenReturn(Optional.empty());
        assertThrows(RessourceIntrouvableException.class, () -> service.modifier(id,
                new TypeDocumentModification("X", List.of("pdf"), 5), admin));
    }

    @Test
    void supprimerEffaceEtAudite() {
        TypeDocument t = doc("Acte de naissance", "pdf", 5);
        lenient().when(repository.findById(t.getId())).thenReturn(Optional.of(t));
        service.supprimer(t.getId(), admin);
        verify(repository).delete(t);
        verify(auditService).enregistrerSucces(eq("TYPE_DOCUMENT"), eq(t.getId()), eq("SUPPRESSION"),
                any(), isNull(), eq(admin));
    }

    @Test
    void supprimerTypeInconnuEchoue() {
        UUID id = UUID.randomUUID();
        lenient().when(repository.findById(id)).thenReturn(Optional.empty());
        assertThrows(RessourceIntrouvableException.class, () -> service.supprimer(id, admin));
    }

    @Test
    void supprimerRefuseSiLeTypeEstExigeParUneOperation() {
        TypeDocument t = doc("Acte de naissance", "pdf", 5);
        lenient().when(repository.findById(t.getId())).thenReturn(Optional.of(t));
        lenient().when(documentExigeRepository.existsByTypeDocumentId(t.getId())).thenReturn(true);

        assertThrows(ConflitException.class, () -> service.supprimer(t.getId(), admin));
        verify(repository, never()).delete(any());
    }

}
