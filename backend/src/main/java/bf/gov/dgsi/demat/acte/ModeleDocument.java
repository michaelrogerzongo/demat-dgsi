package bf.gov.dgsi.demat.acte;

import bf.gov.dgsi.demat.organisation.Organisation;
import jakarta.persistence.*;

import java.time.Instant;
import java.util.UUID;

/** Un modèle Word (.docx) de document à délivrer, réutilisable par les procédures d'une organisation. */
@Entity
@Table(name = "modeles_document")
public class ModeleDocument {

    @Id
    @GeneratedValue
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "organisation_id", nullable = false)
    private Organisation organisation;

    @Column(nullable = false, length = 255)
    private String nom;

    @Column(name = "fichier_nom", nullable = false, length = 255)
    private String fichierNom;

    @Column(name = "fichier_donnees", nullable = false, columnDefinition = "BYTEA")
    private byte[] fichierDonnees;

    @Column(name = "date_creation", nullable = false, updatable = false)
    private Instant dateCreation = Instant.now();

    @Column(name = "cree_par", length = 100)
    private String creePar;

    /** Verrouillé : le modèle s'ouvre en lecture seule pour tout le monde. */
    @Column(name = "edition_verrouillee", nullable = false)
    private boolean editionVerrouillee;

    @Column(name = "verrouille_par", length = 255)
    private String verrouillePar;

    @Column(name = "verrouille_le")
    private Instant verrouilleLe;

    /** Augmente à chaque enregistrement depuis l'éditeur. */
    @Column(name = "numero_version", nullable = false)
    private int numeroVersion = 1;

    @Column(name = "date_modification", nullable = false)
    private Instant dateModification = Instant.now();

    /** Nom de la personne, pour l'affichage. L'identifiant est dans le journal d'audit. */
    @Column(name = "modifie_par", length = 255)
    private String modifiePar;

    public boolean isEditionVerrouillee() { return editionVerrouillee; }
    public void setEditionVerrouillee(boolean editionVerrouillee) { this.editionVerrouillee = editionVerrouillee; }

    public String getVerrouillePar() { return verrouillePar; }
    public void setVerrouillePar(String verrouillePar) { this.verrouillePar = verrouillePar; }

    public Instant getVerrouilleLe() { return verrouilleLe; }
    public void setVerrouilleLe(Instant verrouilleLe) { this.verrouilleLe = verrouilleLe; }

    public int getNumeroVersion() { return numeroVersion; }
    public void setNumeroVersion(int numeroVersion) { this.numeroVersion = numeroVersion; }

    public Instant getDateModification() { return dateModification; }
    public void setDateModification(Instant dateModification) { this.dateModification = dateModification; }

    public String getModifiePar() { return modifiePar; }
    public void setModifiePar(String modifiePar) { this.modifiePar = modifiePar; }

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }

    public Organisation getOrganisation() { return organisation; }
    public void setOrganisation(Organisation organisation) { this.organisation = organisation; }

    public String getNom() { return nom; }
    public void setNom(String nom) { this.nom = nom; }

    public String getFichierNom() { return fichierNom; }
    public void setFichierNom(String fichierNom) { this.fichierNom = fichierNom; }

    public byte[] getFichierDonnees() { return fichierDonnees; }
    public void setFichierDonnees(byte[] fichierDonnees) { this.fichierDonnees = fichierDonnees; }

    public Instant getDateCreation() { return dateCreation; }

    public String getCreePar() { return creePar; }
    public void setCreePar(String creePar) { this.creePar = creePar; }
}
