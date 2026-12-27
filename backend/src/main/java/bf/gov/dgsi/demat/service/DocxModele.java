package bf.gov.dgsi.demat.service;

import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.transform.TransformerFactory;
import javax.xml.transform.dom.DOMSource;
import javax.xml.transform.stream.StreamResult;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.UnaryOperator;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;

/**
 * Un modèle Word (.docx) contenant des informations à remplir, comme {demandeur}.
 * Word découpe souvent « {demandeur} » en plusieurs morceaux : la recherche se fait
 * donc sur le texte entier de chaque paragraphe, et la mise en forme est conservée.
 */
final class DocxModele {

    /** {CODE}, ou ${CODE} comme dans les modèles de l'ancien Deliacte. */
    static final Pattern VARIABLE = Pattern.compile("\\$?\\{\\s*([\\p{L}0-9_-]+)\\s*}");

    private static final String W = "http://schemas.openxmlformats.org/wordprocessingml/2006/main";
    private static final Pattern PARTIES = Pattern.compile("word/(document|header\\d*|footer\\d*|footnotes|endnotes)\\.xml");
    private static final Pattern CHAMPS_INTERDITS = Pattern.compile("\\b(INCLUDETEXT|DDE|DDEAUTO|LINK)\\b", Pattern.CASE_INSENSITIVE);
    private static final long TAILLE_MAX = 60L * 1024 * 1024;
    private static final int FICHIERS_MAX = 2000;
    private static final String INVALIDE = "Ce fichier n'est pas un document Word valide. Enregistrez-le au format .docx.";

    private final Map<String, byte[]> fichiers;

    private DocxModele(Map<String, byte[]> fichiers) {
        this.fichiers = fichiers;
    }

    static DocxModele lire(byte[] docx) {
        Map<String, byte[]> fichiers = new LinkedHashMap<>();
        long reste = TAILLE_MAX;
        try (ZipInputStream zip = new ZipInputStream(new ByteArrayInputStream(docx))) {
            for (ZipEntry e = zip.getNextEntry(); e != null; e = zip.getNextEntry()) {
                if (e.isDirectory()) continue;
                byte[] contenu = zip.readNBytes((int) reste + 1); // borne la décompression
                reste -= contenu.length;
                if (reste < 0 || fichiers.size() >= FICHIERS_MAX) {
                    throw new IllegalArgumentException("Ce document Word est trop volumineux.");
                }
                fichiers.put(e.getName(), contenu);
            }
        } catch (IOException e) {
            throw new IllegalArgumentException(INVALIDE);
        }
        if (!fichiers.containsKey("word/document.xml")) throw new IllegalArgumentException(INVALIDE);
        DocxModele modele = new DocxModele(fichiers);
        modele.ecarterLiensExternes();
        return modele;
    }

    /** Les informations demandées par le modèle, telles qu'elles sont écrites. */
    Set<String> variables() {
        Set<String> codes = new LinkedHashSet<>();
        fichiers.forEach((nom, xml) -> {
            if (PARTIES.matcher(nom).matches()) {
                parcourir(analyser(xml), code -> { codes.add(code); return null; });
            }
        });
        return codes;
    }

    /** Le document rempli. La fonction donne la valeur de chaque information. */
    byte[] remplir(UnaryOperator<String> valeurs) {
        ByteArrayOutputStream sortie = new ByteArrayOutputStream();
        try (ZipOutputStream zip = new ZipOutputStream(sortie)) {
            for (Map.Entry<String, byte[]> f : fichiers.entrySet()) {
                byte[] contenu = f.getValue();
                if (PARTIES.matcher(f.getKey()).matches()) {
                    Document xml = analyser(contenu);
                    parcourir(xml, code -> propre(valeurs.apply(code)));
                    contenu = ecrire(xml);
                }
                zip.putNextEntry(new ZipEntry(f.getKey()));
                zip.write(contenu);
                zip.closeEntry();
            }
        } catch (IOException e) {
            throw new IllegalStateException("Le document Word n'a pas pu être rempli.", e);
        }
        return sortie.toByteArray();
    }

    // ------------------------------------------------------------------

    private static void parcourir(Document xml, UnaryOperator<String> valeurs) {
        NodeList paragraphes = xml.getElementsByTagNameNS(W, "p");
        for (int i = 0; i < paragraphes.getLength(); i++) {
            Element paragraphe = (Element) paragraphes.item(i);
            List<Element> morceaux = new ArrayList<>();
            NodeList textes = paragraphe.getElementsByTagNameNS(W, "t");
            for (int j = 0; j < textes.getLength(); j++) {
                // Une zone de texte contient ses propres paragraphes, traités à part.
                if (paragrapheDe(textes.item(j)) == paragraphe) morceaux.add((Element) textes.item(j));
            }
            remplacer(morceaux, valeurs);
        }
    }

    private static Node paragrapheDe(Node n) {
        Node p = n.getParentNode();
        while (p != null && !(W.equals(p.getNamespaceURI()) && "p".equals(p.getLocalName()))) p = p.getParentNode();
        return p;
    }

    private static void remplacer(List<Element> morceaux, UnaryOperator<String> valeurs) {
        StringBuilder texte = new StringBuilder();
        List<Integer> debuts = new ArrayList<>();
        for (Element t : morceaux) {
            debuts.add(texte.length());
            texte.append(t.getTextContent());
        }
        record Trouve(int debut, int fin, String valeur) { }
        List<Trouve> trouves = new ArrayList<>();
        Matcher m = VARIABLE.matcher(texte);
        while (m.find()) {
            String valeur = valeurs.apply(m.group(1));
            if (valeur != null) trouves.add(new Trouve(m.start(), m.end(), valeur));
        }
        // De la fin vers le début : les positions restantes ne bougent pas.
        for (int k = trouves.size() - 1; k >= 0; k--) {
            Trouve v = trouves.get(k);
            int premier = morceau(debuts, v.debut());
            int dernier = morceau(debuts, v.fin() - 1);
            String avant = morceaux.get(premier).getTextContent().substring(0, v.debut() - debuts.get(premier));
            String apres = morceaux.get(dernier).getTextContent().substring(v.fin() - debuts.get(dernier));
            for (int i = premier + 1; i < dernier; i++) morceaux.get(i).setTextContent("");
            if (premier == dernier) {
                ecrireTexte(morceaux.get(premier), avant + v.valeur() + apres);
            } else {
                ecrireTexte(morceaux.get(premier), avant + v.valeur());
                ecrireTexte(morceaux.get(dernier), apres);
            }
        }
    }

    /** Le dernier morceau non vide qui commence avant cette position. */
    private static int morceau(List<Integer> debuts, int position) {
        int i = debuts.size() - 1;
        while (debuts.get(i) > position) i--;
        return i;
    }

    private static void ecrireTexte(Element t, String texte) {
        t.setTextContent(texte);
        t.setAttributeNS(XMLConstants.XML_NS_URI, "xml:space", "preserve");
    }

    /** Une réponse tient sur une ligne et ne contient aucun caractère interdit en XML. */
    private static String propre(String valeur) {
        return valeur.replaceAll("[\\p{Cntrl}\\uFFFE\\uFFFF]+", " ").trim();
    }

    /** Le serveur ne doit aller chercher aucun fichier extérieur en convertissant le document. */
    private void ecarterLiensExternes() {
        fichiers.replaceAll((nom, contenu) -> {
            if (!nom.endsWith(".rels")) return contenu;
            Document xml = analyser(contenu);
            NodeList relations = xml.getElementsByTagNameNS("*", "Relationship");
            boolean modifie = false;
            for (int i = relations.getLength() - 1; i >= 0; i--) {
                Element r = (Element) relations.item(i);
                String type = r.getAttribute("Type");
                if (!"External".equalsIgnoreCase(r.getAttribute("TargetMode")) || type.endsWith("/hyperlink")) continue;
                if (!type.endsWith("/attachedTemplate")) {
                    throw new IllegalArgumentException("Ce document utilise une image ou un fichier lié. "
                            + "Dans Word, insérez l'image directement dans le document, puis rechargez-le.");
                }
                r.getParentNode().removeChild(r);
                modifie = true;
            }
            return modifie ? ecrire(xml) : contenu;
        });
        fichiers.forEach((nom, contenu) -> {
            if (!PARTIES.matcher(nom).matches()) return;
            Document xml = analyser(contenu);
            StringBuilder champs = new StringBuilder();
            NodeList instructions = xml.getElementsByTagNameNS(W, "instrText");
            for (int i = 0; i < instructions.getLength(); i++) champs.append(instructions.item(i).getTextContent());
            NodeList simples = xml.getElementsByTagNameNS(W, "fldSimple");
            for (int i = 0; i < simples.getLength(); i++) {
                champs.append(' ').append(((Element) simples.item(i)).getAttributeNS(W, "instr"));
            }
            if (CHAMPS_INTERDITS.matcher(champs).find()) {
                throw new IllegalArgumentException("Ce document inclut le contenu d'un autre fichier. Copiez ce contenu dans le document.");
            }
        });
    }

    private static Document analyser(byte[] xml) {
        try {
            DocumentBuilderFactory f = DocumentBuilderFactory.newInstance();
            f.setNamespaceAware(true);
            f.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            f.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
            return f.newDocumentBuilder().parse(new ByteArrayInputStream(xml));
        } catch (Exception e) {
            throw new IllegalArgumentException(INVALIDE);
        }
    }

    private static byte[] ecrire(Document xml) {
        try {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            xml.setXmlStandalone(true);
            TransformerFactory.newInstance().newTransformer().transform(new DOMSource(xml), new StreamResult(out));
            return out.toByteArray();
        } catch (Exception e) {
            throw new IllegalStateException("Le document Word n'a pas pu être rempli.", e);
        }
    }
}
