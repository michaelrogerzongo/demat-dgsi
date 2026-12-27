package bf.gov.dgsi.demat.wopi;

import org.w3c.dom.Attr;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NamedNodeMap;
import org.w3c.dom.NodeList;

import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import java.util.zip.ZipOutputStream;

/**
 * Contrôle de sécurité des .docx reçus (import, création, enregistrement par l'éditeur).
 * <p>
 * L'archive est lue par son répertoire central, comme le font Collabora et LibreOffice, puis <b>reconstruite</b>
 * avec les seules parties vérifiées : c'est ce fichier reconstruit qu'on enregistre, jamais l'original. Une archive
 * truquée (données cachées entre les entrées, entrées locales différentes du répertoire) ne passe donc pas.
 * <p>
 * Contrôles : taille et décompression bornées (contre les « zip bombs »), types de parties en liste blanche
 * (XML, relations, images), pas de macros, pas d'objets OLE ni de documents inclus, et rien qui fasse charger
 * une ressource externe à l'ouverture (Collabora ou LibreOffice iraient la chercher sur le réseau) :
 * - une partie déclarée XML dans [Content_Types].xml doit porter l'extension .xml ou .rels (elle est donc vérifiée) ;
 * - une relation externe n'est admise que pour un lien hypertexte, et seulement utilisée par un élément de lien ;
 * - aucun champ Word ne charge de contenu externe (INCLUDEPICTURE, INCLUDETEXT, LINK…).
 * Les erreurs sont des IllegalArgumentException, renvoyées en 400 avec leur message.
 */
public final class ValidateurDocx {

    public static final long TAILLE_MAX = 5L * 1024 * 1024;
    static final long DECOMPRESSION_MAX = 100L * 1024 * 1024;
    static final int ENTREES_MAX = 2000;

    private static final String PAS_WORD = "Ce fichier n'est pas un document Word (.docx).";
    private static final String EXTERNE = "Le document charge une ressource externe : il n'est pas accepté.";
    private static final String MACROS = "Les modèles contenant des macros ne sont pas acceptés.";
    private static final String INCLUS = "Les objets incorporés (OLE) et documents inclus ne sont pas acceptés.";
    /** Champs qui chargent un contenu hors du document. Sans « \b » : deux champs voisins ne se masquent pas. */
    private static final Pattern CHAMP_EXTERNE = Pattern.compile("INCLUDEPICTURE|INCLUDETEXT|IMPORT|DDE|(?<!HYPER)LINK",
            Pattern.CASE_INSENSITIVE);
    /** Les parties admises : XML et relations (vérifiées), images, polices incorporées, réglages d'imprimante. */
    private static final Pattern PARTIE_ADMISE = Pattern.compile(
            ".*\\.(xml|rels|png|jpe?g|gif|bmp|tiff?|emf|wmf|odttf)|(.*/)?printersettings/[^/]+\\.bin");
    /** Relations refusées même internes : objets OLE, paquets incorporés, documents inclus. */
    private static final Pattern RELATION_INTERDITE = Pattern.compile(".*/(afchunk|oleobject|package|subdocument|vbaproject)");
    /** Seuls ces éléments peuvent utiliser une relation externe (lien hypertexte). */
    private static final Set<String> ELEMENTS_LIEN = Set.of("hyperlink", "hlinkClick", "hlinkHover", "hlinkMouseOver");

    private ValidateurDocx() { }

    /** Vérifie le fichier et renvoie l'archive reconstruite, seule à enregistrer. */
    public static byte[] valider(byte[] octets) {
        if (octets == null || octets.length == 0) throw new IllegalArgumentException("Le fichier est vide.");
        if (octets.length > TAILLE_MAX) throw new IllegalArgumentException("Le modèle dépasse 5 Mo.");
        if (octets.length < 4 || octets[0] != 'P' || octets[1] != 'K') throw new IllegalArgumentException(PAS_WORD);

        Map<String, byte[]> parties = lireArchive(octets);
        Map<String, byte[]> parNom = new HashMap<>();
        parties.forEach((nom, contenu) -> parNom.put(nom.toLowerCase(Locale.ROOT), contenu));
        byte[] types = parNom.get("[content_types].xml");
        if (types == null || !parNom.containsKey("word/document.xml") || !parNom.containsKey("_rels/.rels")) {
            throw new IllegalArgumentException(PAS_WORD);
        }
        verifierTypes(types);
        verifierDocumentPrincipal(parNom.get("_rels/.rels"));

        // 1. Les relations : seules les relations externes de type lien hypertexte sont admises, et on note leurs Id.
        Map<String, Set<String>> liensParPartie = new HashMap<>();
        parNom.forEach((nom, contenu) -> {
            if (nom.endsWith(".rels")) liensParPartie.put(partieSource(nom), relationsExternes(contenu));
        });
        // 2. Chaque partie XML : pas de champ externe, et les liens hypertextes ne servent qu'à des éléments de lien.
        parNom.forEach((nom, contenu) -> {
            if (nom.endsWith(".xml") && !nom.equals("[content_types].xml")) {
                verifierPartie(lire(contenu), liensParPartie.getOrDefault(nom, Set.of()));
            }
        });
        return reconstruire(parties);
    }

    /**
     * Lit l'archive par son répertoire central (ce que lisent Collabora et LibreOffice), en bornant tout.
     * Les noms sont comparés sans la casse : deux entrées qui ne diffèrent que par la casse sont refusées.
     */
    private static Map<String, byte[]> lireArchive(byte[] octets) {
        Map<String, byte[]> parties = new LinkedHashMap<>();
        Set<String> vus = new HashSet<>();
        long total = 0;
        int entrees = 0;
        Path temporaire = null;
        try {
            temporaire = Files.createTempFile("modele-", ".docx");
            Files.write(temporaire, octets);
            try (ZipFile zip = new ZipFile(temporaire.toFile())) {
                Enumeration<? extends ZipEntry> liste = zip.entries();
                while (liste.hasMoreElements()) {
                    ZipEntry e = liste.nextElement();
                    if (++entrees > ENTREES_MAX) throw new IllegalArgumentException("Archive anormale : trop d'éléments.");
                    String nom = e.getName();
                    String minuscule = nom.toLowerCase(Locale.ROOT);
                    if (nom.isEmpty() || nom.contains("..") || nom.startsWith("/") || nom.contains("\\") || nom.indexOf('\0') >= 0) {
                        throw new IllegalArgumentException("Archive anormale : chemin interdit.");
                    }
                    if (minuscule.endsWith("vbaproject.bin")) throw new IllegalArgumentException(MACROS);
                    if (minuscule.contains("embeddings/")) throw new IllegalArgumentException(INCLUS);
                    if (e.isDirectory()) continue;
                    if (!minuscule.equals("[content_types].xml") && !PARTIE_ADMISE.matcher(minuscule).matches()) {
                        throw new IllegalArgumentException("Le document contient un élément non admis (« " + nom + " »).");
                    }
                    if (!vus.add(minuscule)) throw new IllegalArgumentException("Archive anormale : élément en double.");
                    ByteArrayOutputStream contenu = new ByteArrayOutputStream();
                    byte[] tampon = new byte[8192];
                    try (InputStream flux = zip.getInputStream(e)) {
                        int lu;
                        while ((lu = flux.read(tampon)) > 0) {
                            total += lu;
                            if (total > DECOMPRESSION_MAX) {
                                throw new IllegalArgumentException("Archive anormale : taille décompressée excessive.");
                            }
                            contenu.write(tampon, 0, lu);
                        }
                    }
                    parties.put(nom, contenu.toByteArray());
                }
            }
        } catch (IOException ex) {
            throw new IllegalArgumentException("Archive illisible. " + PAS_WORD);
        } finally {
            if (temporaire != null) {
                try { Files.deleteIfExists(temporaire); } catch (IOException ignore) { /* fichier temporaire */ }
            }
        }
        return parties;
    }

    /** Une nouvelle archive avec les seules parties vérifiées ; [Content_Types].xml en premier, comme Word. */
    private static byte[] reconstruire(Map<String, byte[]> parties) {
        ByteArrayOutputStream sortie = new ByteArrayOutputStream();
        try (ZipOutputStream zip = new ZipOutputStream(sortie)) {
            for (boolean typesSeulement : new boolean[] {true, false}) {
                for (Map.Entry<String, byte[]> p : parties.entrySet()) {
                    if (p.getKey().equalsIgnoreCase("[Content_Types].xml") != typesSeulement) continue;
                    zip.putNextEntry(new ZipEntry(p.getKey()));
                    zip.write(p.getValue());
                    zip.closeEntry();
                }
            }
        } catch (IOException e) {
            throw new IllegalStateException("Le document n'a pas pu être reconstruit.", e);
        }
        return sortie.toByteArray();
    }

    /**
     * [Content_Types].xml : pas de macros, et un contenu XML seulement dans une partie .xml ou .rels,
     * sinon il échapperait aux contrôles (par exemple word/document.bin déclaré comme document principal).
     */
    private static void verifierTypes(byte[] xml) {
        Document d = lire(xml);
        NodeList defauts = d.getElementsByTagNameNS("*", "Default");
        for (int i = 0; i < defauts.getLength(); i++) {
            Element e = (Element) defauts.item(i);
            String type = typeContenu(e);
            String extension = e.getAttribute("Extension").trim().toLowerCase(Locale.ROOT);
            if (estXml(type) && !extension.equals("xml") && !extension.equals("rels")) {
                throw new IllegalArgumentException("Archive anormale : contenu XML déclaré pour « ." + extension + " ».");
            }
        }
        NodeList surcharges = d.getElementsByTagNameNS("*", "Override");
        for (int i = 0; i < surcharges.getLength(); i++) {
            Element e = (Element) surcharges.item(i);
            String type = typeContenu(e);
            String partie = e.getAttribute("PartName").trim().toLowerCase(Locale.ROOT);
            if (estXml(type) && !partie.endsWith(".xml") && !partie.endsWith(".rels")) {
                throw new IllegalArgumentException("Archive anormale : contenu XML déclaré pour « " + partie + " ».");
            }
        }
    }

    private static String typeContenu(Element e) {
        String type = e.getAttribute("ContentType").trim().toLowerCase(Locale.ROOT);
        if (type.contains("macroenabled") || type.contains("vbaproject")) throw new IllegalArgumentException(MACROS);
        if (type.contains("oleobject")) throw new IllegalArgumentException(INCLUS);
        return type;
    }

    private static boolean estXml(String type) {
        int parametres = type.indexOf(';');
        String t = (parametres < 0 ? type : type.substring(0, parametres)).trim();
        return t.endsWith("+xml") || t.endsWith("/xml");
    }

    /** Le document principal annoncé par _rels/.rels est bien word/document.xml, celui qu'on vérifie. */
    private static void verifierDocumentPrincipal(byte[] rels) {
        NodeList relations = lire(rels).getElementsByTagNameNS("*", "Relationship");
        boolean trouve = false;
        for (int i = 0; i < relations.getLength(); i++) {
            Element r = (Element) relations.item(i);
            if (!r.getAttribute("Type").trim().endsWith("/officeDocument")) continue;
            String cible = r.getAttribute("Target").trim();
            if (cible.startsWith("/")) cible = cible.substring(1);
            if (!cible.equalsIgnoreCase("word/document.xml")) throw new IllegalArgumentException(PAS_WORD);
            trouve = true;
        }
        if (!trouve) throw new IllegalArgumentException(PAS_WORD);
    }

    /** « word/_rels/document.xml.rels » décrit « word/document.xml ». */
    static String partieSource(String rels) {
        int barre = rels.lastIndexOf("_rels/");
        String dossier = barre < 0 ? "" : rels.substring(0, barre);
        String fichier = rels.substring(barre < 0 ? 0 : barre + "_rels/".length());
        return dossier + fichier.substring(0, fichier.length() - ".rels".length());
    }

    /**
     * Les Id des relations externes, toutes de type lien hypertexte ; toute autre relation externe est refusée,
     * ainsi que les objets OLE, paquets et documents inclus, même internes.
     */
    private static Set<String> relationsExternes(byte[] xml) {
        Set<String> liens = new HashSet<>();
        NodeList relations = lire(xml).getElementsByTagNameNS("*", "Relationship");
        for (int i = 0; i < relations.getLength(); i++) {
            Element r = (Element) relations.item(i);
            String type = r.getAttribute("Type").trim();
            if (RELATION_INTERDITE.matcher(type.toLowerCase(Locale.ROOT)).matches()) throw new IllegalArgumentException(INCLUS);
            if (!"external".equalsIgnoreCase(r.getAttribute("TargetMode").trim())) continue;
            if (!type.endsWith("/hyperlink")) throw new IllegalArgumentException(EXTERNE);
            liens.add(r.getAttribute("Id").trim());
        }
        return liens;
    }

    private static void verifierPartie(Document d, Set<String> liensExternes) {
        // Codes de champ, séparés pour qu'un champ ne masque pas son voisin.
        StringBuilder codes = new StringBuilder();
        NodeList textes = d.getElementsByTagNameNS("*", "instrText");
        for (int i = 0; i < textes.getLength(); i++) codes.append(textes.item(i).getTextContent());
        NodeList simples = d.getElementsByTagNameNS("*", "fldSimple");
        for (int i = 0; i < simples.getLength(); i++) {
            Element s = (Element) simples.item(i);
            codes.append(' ').append(s.getAttributeNS(s.getNamespaceURI(), "instr"));
        }
        if (CHAMP_EXTERNE.matcher(codes).find()) throw new IllegalArgumentException(EXTERNE);

        if (liensExternes.isEmpty()) return;
        // Une relation « lien hypertexte » ne doit être utilisée que par un élément de lien (pas par une image, un cadre…).
        NodeList tous = d.getElementsByTagNameNS("*", "*");
        for (int i = 0; i < tous.getLength(); i++) {
            Element e = (Element) tous.item(i);
            if (ELEMENTS_LIEN.contains(e.getLocalName())) continue;
            NamedNodeMap attributs = e.getAttributes();
            for (int j = 0; j < attributs.getLength(); j++) {
                Attr a = (Attr) attributs.item(j);
                String ns = a.getNamespaceURI();
                if (ns != null && ns.endsWith("/relationships") && liensExternes.contains(a.getValue().trim())) {
                    throw new IllegalArgumentException(EXTERNE);
                }
            }
        }
    }

    /** Lecteur XML durci : pas de DOCTYPE ni d'entités externes. Un XML illisible est refusé. */
    private static Document lire(byte[] xml) {
        try {
            DocumentBuilderFactory f = DocumentBuilderFactory.newInstance();
            f.setNamespaceAware(true);
            f.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            f.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
            f.setAttribute(XMLConstants.ACCESS_EXTERNAL_DTD, "");
            f.setAttribute(XMLConstants.ACCESS_EXTERNAL_SCHEMA, "");
            f.setExpandEntityReferences(false);
            return f.newDocumentBuilder().parse(new ByteArrayInputStream(xml));
        } catch (Exception e) {
            throw new IllegalArgumentException("Partie illisible dans le document. " + PAS_WORD);
        }
    }

    /** Utile aux tests : le texte d'une partie de l'archive reconstruite. */
    static String partie(byte[] docx, String nom) {
        return new String(lireArchive(docx).get(nom), StandardCharsets.UTF_8);
    }
}
