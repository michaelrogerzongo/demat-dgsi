package bf.gov.dgsi.demat.service;

import bf.gov.dgsi.demat.acte.ActeDelivre;
import bf.gov.dgsi.demat.acte.repo.ActeDelivreRepository;
import bf.gov.dgsi.demat.dossier.Dossier;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.thymeleaf.TemplateEngine;
import org.thymeleaf.context.Context;
import org.xhtmlrenderer.pdf.ITextRenderer;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.io.ByteArrayOutputStream;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.UUID;

/**
 * Génère le PDF d'un acte délivré.
 * Pipeline : données + template Thymeleaf -> HTML XHTML -> PDF (flying-saucer + openpdf).
 */
@Service
public class ActePdfService {

    private static final JsonMapper JSON = new JsonMapper();
    private static final DateTimeFormatter FORMAT_DATE =
            DateTimeFormatter.ofPattern("dd/MM/yyyy").withZone(ZoneOffset.UTC);

    private final ActeDelivreRepository acteRepository;
    private final QrCodeService qrCodeService;
    private final TemplateEngine templateEngine;

    public ActePdfService(ActeDelivreRepository acteRepository,
                          QrCodeService qrCodeService,
                          TemplateEngine templateEngine) {
        this.acteRepository = acteRepository;
        this.qrCodeService = qrCodeService;
        this.templateEngine = templateEngine;
    }

    @Transactional(readOnly = true)
    public byte[] genererPdf(String reference) {
        if (reference == null || reference.isBlank()) {
            throw new IllegalArgumentException("La référence de l'acte est obligatoire.");
        }
        ActeDelivre acte = acteRepository.findByReference(reference);
        if (acte == null) {
            throw new IllegalArgumentException("Acte introuvable : " + reference);
        }
        return genererPourActe(acte);
    }

    @Transactional(readOnly = true)
    public byte[] genererPdf(UUID acteId) {
        if (acteId == null) {
            throw new IllegalArgumentException("L'identifiant de l'acte est obligatoire.");
        }
        ActeDelivre acte = acteRepository.findById(acteId)
                .orElseThrow(() -> new IllegalArgumentException("Acte introuvable : " + acteId));
        return genererPourActe(acte);
    }

    static String urlVerification(String reference) {
        return "http://localhost:8080/api/verification/" + reference;
    }

    private byte[] genererPourActe(ActeDelivre acte) {
        if (acte.getFichierDonnees() != null) return acte.getFichierDonnees(); // issu du modèle Word
        String urlVerification = urlVerification(acte.getReference());
        String qrBase64 = qrCodeService.genererBase64(urlVerification);

        Context ctx = new Context();
        ctx.setVariable("acte", acte);
        ctx.setVariable("qrBase64", qrBase64);
        ctx.setVariable("dateDelivrance", FORMAT_DATE.format(acte.getDateDelivrance()));
        ctx.setVariable("dateExpiration",
                acte.getDateExpiration() == null ? null : FORMAT_DATE.format(acte.getDateExpiration()));
        ctx.setVariable("urlVerification", urlVerification);
        String texte = lire(acte, "texte");
        ctx.setVariable("paragraphes", texte == null ? List.of() : texte.lines().filter(l -> !l.isBlank()).toList());
        ctx.setVariable("organisation", organisation(acte));
        if (acte.getDossier() != null) {
            Dossier d = acte.getDossier();
            ctx.setVariable("dossier", d);
            ctx.setVariable("referenceDossier", d.getReference());
            ctx.setVariable("usagerNom", d.getUsagerNom());
        }

        String html = templateEngine.process("acte-template", ctx);
        return htmlVersPdf(html);
    }

    public static String organisation(ActeDelivre acte) {
        return lire(acte, "organisation");
    }

    /** Contenu figé à la délivrance ; absent des actes créés avant les modèles par procédure. */
    private static String lire(ActeDelivre acte, String cle) {
        if (acte.getContenuJson() == null) return null;
        JsonNode valeur = JSON.readTree(acte.getContenuJson()).get(cle);
        return valeur == null || valeur.isNull() ? null : valeur.asString();
    }

    private byte[] htmlVersPdf(String xhtml) {
        try (ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            ITextRenderer renderer = new ITextRenderer();
            renderer.setDocumentFromString(xhtml);
            renderer.layout();
            renderer.createPDF(out);
            return out.toByteArray();
        } catch (Exception e) {
            throw new IllegalStateException("Échec de génération du PDF", e);
        }
    }
}
