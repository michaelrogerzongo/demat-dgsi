package bf.gov.dgsi.demat.controller;

import bf.gov.dgsi.demat.acte.ActeDelivre;
import bf.gov.dgsi.demat.acte.StatutActe;
import bf.gov.dgsi.demat.service.ActePdfService;
import bf.gov.dgsi.demat.acte.repo.ActeDelivreRepository;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;

/**
 * Page publique de vérification d'un acte délivré.
 * Accessible SANS authentification (scan du QR par un agent de contrôle).
 * Ne divulgue que le strict nécessaire (nom de famille masqué).
 */
@Controller
public class VerificationController {

    private static final DateTimeFormatter FORMAT_DATE =
            DateTimeFormatter.ofPattern("dd/MM/yyyy").withZone(ZoneOffset.UTC);

    private final ActeDelivreRepository acteRepository;

    public VerificationController(ActeDelivreRepository acteRepository) {
        this.acteRepository = acteRepository;
    }

    @GetMapping(value = "/verification/{reference}", produces = MediaType.TEXT_HTML_VALUE)
    public String verifier(@PathVariable String reference, Model model) {
        ActeDelivre acte = acteRepository.findByReference(reference);
        if (acte == null) {
            model.addAttribute("introuvable", true);
            model.addAttribute("reference", reference);
            return "verification";
        }

        model.addAttribute("introuvable", false);
        model.addAttribute("reference", acte.getReference());
        model.addAttribute("libelle", acte.getLibelle());
        model.addAttribute("dateDelivrance", FORMAT_DATE.format(acte.getDateDelivrance()));
        model.addAttribute("statut", acte.getStatut().name());
        model.addAttribute("statutLabel", labelStatut(acte.getStatut()));
        model.addAttribute("cssClass", cssClass(acte.getStatut()));
        model.addAttribute("motifRevocation", acte.getMotifRevocation());
        model.addAttribute("agentDelivreur", acte.getAgentDelivreurNom());

        model.addAttribute("organisation", ActePdfService.organisation(acte));

        if (acte.getDossier() != null) {
            model.addAttribute("referenceDossier", acte.getDossier().getReference());
            model.addAttribute("beneficiaire", masquerNom(acte.getDossier().getUsagerNom()));
        } else {
            model.addAttribute("referenceDossier", null);
            model.addAttribute("beneficiaire", null);
        }
        return "verification";
    }

    private static String labelStatut(StatutActe statut) {
        return switch (statut) {
            case VALIDE -> "Acte valide";
            case REVOQUE -> "Acte révoqué";
            case ANNULE -> "Acte annulé";
        };
    }

    private static String cssClass(StatutActe statut) {
        return switch (statut) {
            case VALIDE -> "valide";
            case REVOQUE -> "revoque";
            case ANNULE -> "annule";
        };
    }

    private static String masquerNom(String nom) {
        if (nom == null || nom.isBlank()) return null;
        String[] parts = nom.trim().split("\\s+");
        if (parts.length == 1) return parts[0];
        StringBuilder sb = new StringBuilder(parts[0]);
        for (int i = 1; i < parts.length; i++) {
            sb.append(' ').append(parts[i].charAt(0)).append('.');
        }
        return sb.toString();
    }
}
