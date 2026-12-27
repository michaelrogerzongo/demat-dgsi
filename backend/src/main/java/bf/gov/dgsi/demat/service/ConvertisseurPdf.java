package bf.gov.dgsi.demat.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.util.FileSystemUtils;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;

/**
 * Convertit un document Word en PDF avec LibreOffice, installé dans l'image Docker.
 * Hors Docker, indiquer son emplacement dans la variable DEMAT_LIBREOFFICE.
 */
@Service
public class ConvertisseurPdf {

    private static final Logger log = LoggerFactory.getLogger(ConvertisseurPdf.class);
    private static final int DELAI_SECONDES = 60;

    private final String libreOffice;
    /** LibreOffice est gourmand en mémoire : deux conversions à la fois au plus. */
    private final Semaphore places = new Semaphore(2);

    public ConvertisseurPdf(@Value("${demat.libreoffice:soffice}") String libreOffice) {
        this.libreOffice = libreOffice;
    }

    public byte[] versPdf(byte[] docx) {
        Path dossier = null;
        boolean place = false;
        try {
            place = places.tryAcquire(DELAI_SECONDES, TimeUnit.SECONDS);
            if (!place) throw echec("trop de conversions en cours", null);
            dossier = Files.createTempDirectory("acte-");
            Path source = Files.write(dossier.resolve("acte.docx"), docx);
            ProcessBuilder commande = new ProcessBuilder(libreOffice,
                    "-env:UserInstallation=" + dossier.resolve("profil").toUri(),
                    "--headless", "--norestore", "--convert-to", "pdf:writer_pdf_Export",
                    "--outdir", dossier.toString(), source.toString());
            // Le programme externe ne reçoit pas les mots de passe de l'application.
            commande.environment().keySet().removeIf(cle -> cle.toUpperCase().matches(".*(PASSWORD|SECRET|TOKEN|DB_|KEY).*"));
            commande.environment().put("HOME", dossier.toString());
            commande.redirectErrorStream(true).redirectOutput(dossier.resolve("journal.txt").toFile());
            Process processus;
            try {
                processus = commande.start();
            } catch (IOException e) {
                log.error("LibreOffice introuvable ({}) : {}", libreOffice, e.getMessage());
                throw new IllegalStateException("La conversion Word vers PDF n'est pas installée sur ce serveur.");
            }
            try {
                if (!processus.waitFor(DELAI_SECONDES, TimeUnit.SECONDS)) throw echec("délai dépassé", null);
            } finally {
                processus.descendants().forEach(ProcessHandle::destroyForcibly);
                processus.destroyForcibly();
            }
            Path pdf = dossier.resolve("acte.pdf");
            if (!Files.exists(pdf)) throw echec(Files.readString(dossier.resolve("journal.txt")), null);
            return Files.readAllBytes(pdf);
        } catch (IOException e) {
            throw echec(e.getMessage(), e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw echec("interrompu", e);
        } finally {
            if (place) places.release();
            if (dossier != null) supprimer(dossier);
        }
    }

    private static void supprimer(Path dossier) {
        try {
            FileSystemUtils.deleteRecursively(dossier);
        } catch (IOException e) {
            log.warn("Dossier temporaire non supprimé : {}", dossier);
        }
    }

    private static IllegalStateException echec(String raison, Exception cause) {
        log.error("Conversion Word vers PDF : {}", raison);
        return new IllegalStateException("Le document Word n'a pas pu être converti en PDF. Réessayez, ou vérifiez le modèle.", cause);
    }
}
