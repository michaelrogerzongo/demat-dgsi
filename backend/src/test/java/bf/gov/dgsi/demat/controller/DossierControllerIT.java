package bf.gov.dgsi.demat.controller;

import bf.gov.dgsi.demat.dto.DossierCreateDto;
import bf.gov.dgsi.demat.dto.TransitionEtatDto;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class DossierControllerIT {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private EntityManager entityManager;

    @Test
    void creerDossier_avecDonneesValides_retourne201() throws Exception {
        String json = """
            {
                "reference": "DOS-2024-001",
                "procedureVersionId": "b1eebc99-9c0b-4ef8-bb6d-6bb9bd380a12",
                "usagerId": "user-123",
                "usagerNom": "John Doe",
                "usagerEmail": "john@example.com",
                "usagerTelephone": "+22670123456"
            }
            """;

        mockMvc.perform(post("/api/dossiers")
                .contentType(MediaType.APPLICATION_JSON)
                .content(json))
                .andExpect(status().isCreated());
    }

    @Test
    void transitionnerEtat_deBrouillonVersEnCours_retourne200() throws Exception {
        // Crée un dossier d'abord
        String createJson = """
            {
                "reference": "DOS-2024-002",
                "procedureVersionId": "b1eebc99-9c0b-4ef8-bb6d-6bb9bd380a12",
                "usagerId": "user-123"
            }
            """;

        mockMvc.perform(post("/api/dossiers")
                .contentType(MediaType.APPLICATION_JSON)
                .content(createJson))
                .andExpect(status().isCreated());

        // Effectue la transition
        String transitionJson = """
            {
                "dossierId": "a0eebc99-9c0b-4ef8-bb6d-6bb9bd380a11",
                "nouveauStatut": "EN_COURS",
                "auteurId": "agent-001",
                "auteurType": "AGENT",
                "commentaire": "Début de traitement"
            }
            """;

        mockMvc.perform(post("/api/dossiers/transition")
                .contentType(MediaType.APPLICATION_JSON)
                .content(transitionJson))
                .andExpect(status().isOk());
    }
}