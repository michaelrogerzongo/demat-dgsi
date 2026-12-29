package bf.gov.dgsi.demat.dto;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import java.util.List;
import java.util.function.Function;

/** Une page d'une liste. {@code numero} commence à 1. */
public record PageDto<T>(List<T> lignes, int numero, int pages, int de, int a, long total) {

    private static final int TAILLE_MAX = 100;

    /** Un numéro de page trop grand est ramené à la dernière page. */
    public static <E, T> PageDto<T> charger(Function<Pageable, Page<E>> requete, int page, int taille,
                                            Function<E, T> versDto) {
        int parPage = Math.min(Math.max(taille, 1), TAILLE_MAX);
        Page<E> resultat = requete.apply(PageRequest.of(Math.max(page, 1) - 1, parPage));
        if (resultat.isEmpty() && resultat.getTotalPages() > 0) {
            resultat = requete.apply(PageRequest.of(resultat.getTotalPages() - 1, parPage));
        }
        int avant = resultat.getNumber() * parPage;
        int nombre = resultat.getNumberOfElements();
        return new PageDto<>(
                resultat.getContent().stream().map(versDto).toList(),
                nombre == 0 ? 1 : resultat.getNumber() + 1,
                Math.max(1, resultat.getTotalPages()),
                nombre == 0 ? 0 : avant + 1,
                nombre == 0 ? 0 : avant + nombre,
                resultat.getTotalElements());
    }
}
