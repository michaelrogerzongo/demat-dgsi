package bf.gov.dgsi.demat.service;

import bf.gov.dgsi.demat.document.Document;
import bf.gov.dgsi.demat.document.TypeDocument;
import bf.gov.dgsi.demat.document.repo.DocumentRepository;
import bf.gov.dgsi.demat.document.repo.TypeDocumentRepository;
import bf.gov.dgsi.demat.dossier.Dossier;
import bf.gov.dgsi.demat.dto.DocumentDto;
import bf.gov.dgsi.demat.exception.RessourceIntrouvableException;
import bf.gov.dgsi.demat.service.HistoriqueService.AuteurInfo;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/**
 * Gestion des documents rattachés à un dossier (upload citoyen, listing, lecture).
 * Valide le format (MIME) et la taille contre le TypeDocument associé (cas 1.3).
 */
@Service
public class DocumentService {

    static final String ENTITE = "DOCUMENT";

    private final DocumentRepository documentRepository;
    private final TypeDocumentRepository typeDocumentRepository;
    private final AuditService auditService;

    public DocumentService(DocumentRepository documentRepository,
                           TypeDocumentRepository typeDocumentRepository,
                           AuditService auditService) {
        this.documentRepository = documentRepository;
        this.typeDocumentRepository = typeDocumentRepository;
        this.auditService = auditService;
    }

    @Transactional
    public Document enregistrer(Dossier dossier, UUID typeDocumentId, String titre,
                                MultipartFile fichier, AuteurInfo auteur) {
        if (dossier == null) {
            throw new IllegalArgumentException("Le dossier est obligatoire.");
        }
        if (fichier == null || fichier.isEmpty()) {
            throw new IllegalArgumentException("Le fichier est obligatoire.");
        }
        TypeDocument type = typeDocumentRepository.findById(typeDocumentId).orElse(null);
        if (type == null) {
            throw new RessourceIntrouvableException("Type de document introuvable.");
        }

        String mime = fichier.getContentType();
        List<String> autorises = splitFormats(type.getFormatsAutorises());
        if (mime == null || autorises.stream().noneMatch(f -> formatMatchesMime(f, mime))) {
            throw new ChampValidationException(List.of(
                    "Format non autorisé. Formats acceptés : " + String.join(", ", autorises) + "."));
        }

        long maxOctets = (long) type.getTailleMaxMo() * 1024L * 1024L;
        if (fichier.getSize() > maxOctets) {
            throw new ChampValidationException(List.of(
                    "Fichier trop volumineux. Maximum : " + type.getTailleMaxMo() + " Mo."));
        }

        Document doc = new Document();
        doc.setReference(genererReference());
        String titreEffectif = titre != null && !titre.isBlank()
                ? titre.trim() : fichier.getOriginalFilename();
        doc.setTitre(titreEffectif);
        doc.setTypeDocument(type.getNom());
        doc.setTypeDocumentRef(type);
        doc.setDossier(dossier);
        doc.setFichierNom(fichier.getOriginalFilename());
        doc.setFichierType(mime);
        doc.setFichierTaille(fichier.getSize());
        try {
            doc.setFichierDonnees(fichier.getBytes());
        } catch (IOException e) {
            throw new IllegalStateException("Lecture du fichier impossible : " + e.getMessage(), e);
        }
        String nom = auteur != null && auteur.nom() != null && !auteur.nom().isBlank()
                ? auteur.nom() : (auteur != null ? auteur.id() : null);
        doc.setCreePar(nom);
        doc.setModifiePar(nom);
        Document enr = documentRepository.save(doc);

        auditService.enregistrerSucces(ENTITE, enr.getId(), "CREATION", null,
                AuditService.jsonObjet("dossierReference", dossier.getReference(),
                        "typeDocument", type.getNom(),
                        "taille", String.valueOf(enr.getFichierTaille())),
                auteur);
        return enr;
    }

    @Transactional(readOnly = true)
    public List<Document> lister(UUID dossierId) {
        return documentRepository.findByDossierIdOrderByDateCreationDesc(dossierId);
    }

    @Transactional(readOnly = true)
    public Document trouver(UUID documentId) {
        Document d = documentRepository.findById(documentId).orElse(null);
        if (d == null) {
            throw new RessourceIntrouvableException("Document introuvable.");
        }
        return d;
    }

    public static DocumentDto toDto(Document d) {
        TypeDocument t = d.getTypeDocumentRef();
        return new DocumentDto(
                d.getId(), d.getReference(), d.getTitre(),
                d.getFichierNom(), d.getFichierType(), d.getFichierTaille(),
                t == null ? null : t.getId(),
                t == null ? d.getTypeDocument() : t.getNom(),
                d.getStatut(), d.getDateCreation());
    }

    // ------------------------------------------------------------------

    private static String genererReference() {
        return "DOC-" + UUID.randomUUID().toString().substring(0, 12).toUpperCase(Locale.ROOT);
    }

    private static List<String> splitFormats(String valeur) {
        if (valeur == null || valeur.isBlank()) {
            return List.of();
        }
        return java.util.Arrays.stream(valeur.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .map(s -> s.toLowerCase(Locale.ROOT))
                .toList();
    }

    private static boolean formatMatchesMime(String format, String mime) {
        String m = mime.toLowerCase(Locale.ROOT);
        return switch (format) {
            case "pdf" -> m.equals("application/pdf");
            case "jpg", "jpeg" -> m.equals("image/jpeg");
            case "png" -> m.equals("image/png");
            case "gif" -> m.equals("image/gif");
            case "doc" -> m.equals("application/msword");
            case "docx" -> m.equals("application/vnd.openxmlformats-officedocument.wordprocessingml.document");
            default -> m.endsWith("/" + format);
        };
    }
}
