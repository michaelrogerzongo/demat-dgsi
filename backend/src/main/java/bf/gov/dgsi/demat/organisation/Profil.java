package bf.gov.dgsi.demat.organisation;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

/**
 * Profil métier (SUPER_ADMIN, ADMIN_ORGANISATION, RESPONSABLE_PROCEDURE, INTERVENANT).
 * Distinct des rôles Keycloak (ROLE_AGENT, ROLE_ADMIN, ROLE_CITOYEN).
 */
@Entity
@Table(name = "profils")
public class Profil {

    public static final String SUPER_ADMIN = "SUPER_ADMIN";
    public static final String ADMIN_ORGANISATION = "ADMIN_ORGANISATION";
    public static final String RESPONSABLE_PROCEDURE = "RESPONSABLE_PROCEDURE";
    public static final String INTERVENANT = "INTERVENANT";

    @Id
    @GeneratedValue
    @Column(columnDefinition = "UUID DEFAULT gen_random_uuid()")
    private UUID id;

    @Column(nullable = false, unique = true, length = 50)
    private String code;

    @Column(nullable = false, length = 255)
    private String nom;

    @Column(columnDefinition = "TEXT")
    private String description;

    @Column(name = "date_creation", nullable = false, updatable = false)
    private Instant dateCreation = Instant.now();

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }

    public String getCode() { return code; }
    public void setCode(String code) { this.code = code; }

    public String getNom() { return nom; }
    public void setNom(String nom) { this.nom = nom; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public Instant getDateCreation() { return dateCreation; }
    public void setDateCreation(Instant dateCreation) { this.dateCreation = dateCreation; }

    @PrePersist
    protected void onCreate() {
        dateCreation = Instant.now();
    }
}
