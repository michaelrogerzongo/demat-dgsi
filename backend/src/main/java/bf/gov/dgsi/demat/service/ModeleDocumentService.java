package bf.gov.dgsi.demat.service;

import bf.gov.dgsi.demat.acte.ModeleDocument;
import bf.gov.dgsi.demat.acte.repo.ModeleDocumentRepository;
import bf.gov.dgsi.demat.dto.ModeleDocumentDto;
import bf.gov.dgsi.demat.exception.ConflitException;
import bf.gov.dgsi.demat.exception.RessourceIntrouvableException;
import bf.gov.dgsi.demat.organisation.Organisation;
import bf.gov.dgsi.demat.organisation.repo.OrganisationRepository;
import bf.gov.dgsi.demat.procedure.repo.ProcedureRepository;
import bf.gov.dgsi.demat.service.HistoriqueService.AuteurInfo;
import bf.gov.dgsi.demat.wopi.ValidateurDocx;
import com.lowagie.text.DocumentException;
import com.lowagie.text.Image;
import com.lowagie.text.pdf.BaseFont;
import com.lowagie.text.pdf.PdfContentByte;
import com.lowagie.text.pdf.PdfReader;
import com.lowagie.text.pdf.PdfStamper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Base64;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.function.UnaryOperator;

/** Les modèles Word des documents délivrés : liste par organisation, et production du PDF rempli. */
@Service
@Transactional(readOnly = true)
public class ModeleDocumentService {

    public record Fichier(String nom, byte[] donnees) { }

    private static final String ENTITE = "MODELE_DOCUMENT";
    private static final int TAILLE_MAX = 5 * 1024 * 1024;

    private final ModeleDocumentRepository modeles;
    private final OrganisationRepository organisations;
    private final ProcedureRepository procedures;
    private final ConvertisseurPdf convertisseur;
    private final QrCodeService qrCodes;
    private final AuditService audit;

    public ModeleDocumentService(ModeleDocumentRepository modeles, OrganisationRepository organisations,
                                 ProcedureRepository procedures, ConvertisseurPdf convertisseur,
                                 QrCodeService qrCodes, AuditService audit) {
        this.modeles = modeles;
        this.organisations = organisations;
        this.procedures = procedures;
        this.convertisseur = convertisseur;
        this.qrCodes = qrCodes;
        this.audit = audit;
    }

    public List<ModeleDocumentDto> lister(Collection<UUID> organisationIds) {
        return organisationIds.isEmpty() ? List.of() : modeles.lister(organisationIds);
    }

    /** Les modèles utilisables par une organisation : les siens et ceux de ses organisations parentes. */
    public List<ModeleDocumentDto> utilisables(Organisation organisation) {
        Set<UUID> ids = new LinkedHashSet<>();
        for (Organisation o = organisation; o != null && ids.add(o.getId()); o = o.getParent()) { }
        return lister(ids);
    }

    public UUID organisationDe(UUID id) {
        UUID organisation = modeles.organisationDe(id);
        if (organisation == null) throw new RessourceIntrouvableException("Modèle de document introuvable.");
        return organisation;
    }

    /** Le fichier est converti une fois en PDF : un modèle inutilisable est refusé tout de suite. */
    @Transactional
    public ModeleDocumentDto ajouter(UUID organisationId, String nom, String fichier, byte[] docx, AuteurInfo auteur) {
        Organisation organisation = organisations.findById(organisationId)
                .orElseThrow(() -> new RessourceIntrouvableException("Organisation introuvable."));
        String nomFichier = fichier == null ? "" : fichier.replaceAll(".*[/\\\\]", "").replaceAll("[\\p{Cntrl}\"]", "").trim();
        if (!nomFichier.toLowerCase(Locale.ROOT).endsWith(".docx")) {
            throw new IllegalArgumentException("Le modèle doit être un document Word au format .docx.");
        }
        if (nomFichier.length() > 255) nomFichier = nomFichier.substring(nomFichier.length() - 255);
        String titre = nom == null || nom.isBlank() ? nomFichier.substring(0, nomFichier.length() - 5).trim() : nom.trim();
        if (titre.isEmpty()) throw new IllegalArgumentException("Le nom du modèle est obligatoire.");
        if (titre.length() > 255) throw new IllegalArgumentException("Le nom du modèle dépasse 255 caractères.");
        if (docx == null || docx.length == 0) throw new IllegalArgumentException("Le fichier est vide.");
        if (docx.length > TAILLE_MAX) throw new IllegalArgumentException("Le modèle dépasse 5 Mo.");
        // Contrôle de sécurité : on garde l'archive reconstruite, jamais le fichier reçu tel quel.
        docx = ValidateurDocx.valider(docx);
        if (modeles.existsByOrganisationIdAndNomIgnoreCase(organisationId, titre)) {
            throw new ConflitException("Un modèle « " + titre + " » existe déjà dans cette organisation.");
        }
        apercu(docx);

        ModeleDocument m = new ModeleDocument();
        m.setOrganisation(organisation);
        m.setNom(titre);
        m.setFichierNom(nomFichier);
        m.setFichierDonnees(docx);
        m.setCreePar(auteur.id());
        m = modeles.save(m);
        audit.enregistrerSucces(ENTITE, m.getId(), "CREATION", null,
                AuditService.jsonObjet("nom", titre, "fichier", nomFichier, "organisation", organisation.getNom()), auteur);
        return new ModeleDocumentDto(m.getId(), titre, nomFichier, organisationId, organisation.getNom(), m.getDateCreation(), 0);
    }

    /** Point de départ de « Créer le modèle ». */
    public enum Source { VIDE, COPIE, IMPORT }

    /**
     * Crée un modèle dans la bibliothèque de l'organisation : document vide, copie d'un modèle utilisable par
     * l'organisation (l'original ne change pas), ou fichier importé. Les mêmes contrôles que l'ajout s'appliquent,
     * plus le contrôle de sécurité des fichiers Word.
     */
    @Transactional
    public ModeleDocumentDto creer(UUID organisationId, String nom, Source source, UUID modeleSourceId,
                                   String fichier, byte[] docx, AuteurInfo auteur) {
        if (source == null) throw new IllegalArgumentException("Choisissez comment créer le modèle.");
        String titre = nom == null ? "" : nom.trim();
        String nomFichier;
        byte[] contenu;
        switch (source) {
            case VIDE -> {
                if (titre.isEmpty()) throw new IllegalArgumentException("Donnez un nom au modèle.");
                nomFichier = titre + ".docx";
                contenu = DocxVierge.creer();
            }
            case COPIE -> {
                if (modeleSourceId == null) throw new IllegalArgumentException("Choisissez le modèle à copier.");
                Organisation organisation = organisations.findById(organisationId)
                        .orElseThrow(() -> new RessourceIntrouvableException("Organisation introuvable."));
                if (utilisables(organisation).stream().noneMatch(d -> d.id().equals(modeleSourceId))) {
                    throw new IllegalArgumentException("Ce modèle ne peut pas être copié dans cette organisation.");
                }
                ModeleDocument original = trouver(modeleSourceId);
                if (titre.isEmpty()) titre = "Copie de " + original.getNom();
                nomFichier = original.getFichierNom();
                contenu = original.getFichierDonnees().clone();
            }
            default -> {
                if (docx == null || docx.length == 0) throw new IllegalArgumentException("Choisissez le fichier Word à importer.");
                nomFichier = fichier;
                contenu = docx;
            }
        }
        if (titre.length() > 255) titre = titre.substring(0, 255).trim();
        return ajouter(organisationId, titre, nomFichier, contenu, auteur);
    }

    /** « base », ou « base (2) », « base (3) »… : le premier nom libre dans l'organisation. */
    public String nomLibre(UUID organisationId, String base) {
        String racine = base.length() > 240 ? base.substring(0, 240).trim() : base.trim();
        String nom = racine;
        for (int i = 2; modeles.existsByOrganisationIdAndNomIgnoreCase(organisationId, nom); i++) {
            nom = racine + " (" + i + ")";
        }
        return nom;
    }

    @Transactional
    public void supprimer(UUID id, AuteurInfo auteur) {
        ModeleDocument m = trouver(id);
        List<String> utilisePar = procedures.findByModeleDocumentId(id).stream().map(p -> p.getLibelle()).toList();
        if (!utilisePar.isEmpty()) {
            throw new ConflitException("Ce modèle est utilisé par : " + String.join(", ", utilisePar)
                    + ". Choisissez d'abord un autre modèle pour cette procédure.");
        }
        modeles.delete(m);
        audit.enregistrerSucces(ENTITE, id, "SUPPRESSION", AuditService.jsonObjet("nom", m.getNom()), null, auteur);
    }

    public Fichier fichier(UUID id) {
        ModeleDocument m = trouver(id);
        return new Fichier(m.getFichierNom(), m.getFichierDonnees());
    }

    /** Les informations que le modèle demande de remplir. */
    public Set<String> variables(UUID id) {
        return DocxModele.lire(trouver(id).getFichierDonnees()).variables();
    }

    /** Le modèle en PDF, avec [information] à la place de chaque valeur. */
    public byte[] apercu(UUID id) {
        return apercu(trouver(id).getFichierDonnees());
    }

    /** Le PDF remis au citoyen. */
    public byte[] produire(UUID id, UnaryOperator<String> valeurs, String reference) {
        return produire(trouver(id).getFichierDonnees(), valeurs, reference);
    }

    // ------------------------------------------------------------------

    private byte[] apercu(byte[] docx) {
        return produire(docx, code -> "[" + code + "]", "ACT-APERCU");
    }

    private byte[] produire(byte[] docx, UnaryOperator<String> valeurs, String reference) {
        return ajouterVerification(convertisseur.versPdf(DocxModele.lire(docx).remplir(valeurs)), reference);
    }

    /** Le QR code de vérification et la référence, dans la marge en bas à droite de chaque page. */
    private byte[] ajouterVerification(byte[] pdf, String reference) {
        try (ByteArrayOutputStream sortie = new ByteArrayOutputStream()) {
            PdfReader lecteur = new PdfReader(pdf);
            PdfStamper tampon = new PdfStamper(lecteur, sortie);
            Image qr = Image.getInstance(Base64.getDecoder().decode(
                    qrCodes.genererBase64(ActePdfService.urlVerification(reference))));
            qr.scaleAbsolute(46, 46);
            BaseFont police = BaseFont.createFont(BaseFont.HELVETICA, BaseFont.WINANSI, BaseFont.NOT_EMBEDDED);
            for (int i = 1; i <= lecteur.getNumberOfPages(); i++) {
                float droite = lecteur.getPageSizeWithRotation(i).getWidth() - 20;
                PdfContentByte page = tampon.getOverContent(i);
                qr.setAbsolutePosition(droite - 46, 18);
                page.addImage(qr);
                page.beginText();
                page.setFontAndSize(police, 6);
                page.showTextAligned(PdfContentByte.ALIGN_RIGHT, reference, droite, 11, 0);
                page.endText();
            }
            tampon.close();
            lecteur.close();
            return sortie.toByteArray();
        } catch (IOException | DocumentException e) {
            throw new IllegalStateException("Le QR code n'a pas pu être ajouté au document.", e);
        }
    }

    private ModeleDocument trouver(UUID id) {
        return modeles.findById(id)
                .orElseThrow(() -> new RessourceIntrouvableException("Modèle de document introuvable."));
    }
}
