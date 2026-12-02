package pe.agromarketperu.scraping;

import java.net.URI;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

/** Construye las rutas públicas de búsqueda utilizadas por tiendas VTEX. */
public final class VtexSearchUrls {
    private VtexSearchUrls() {
    }

    public static String plazaSearch(String term) {
        String encoded = encode(term);
        return "https://www.plazavea.com.pe/api/catalog_system/pub/products/search?ft="
                + encoded + "&_from=0&_to=49";
    }

    public static String metroSearch(String term) {
        return "https://www.metro.pe/api/catalog_system/pub/products/search?ft="
                + encode(term) + "&_from=0&_to=49";
    }

    public static String plazaPathSearch(String sourceUrl) {
        String term = termFromUrl(sourceUrl);
        if (term.isBlank()) throw new IllegalArgumentException("No se pudo recuperar el término de búsqueda de Plaza Vea");
        return "https://www.plazavea.com.pe/api/catalog_system/pub/products/search/"
                + encode(term) + "?_from=0&_to=49";
    }

    public static String metroPathSearch(String sourceUrl) {
        String term = termFromUrl(sourceUrl);
        if (term.isBlank()) throw new IllegalArgumentException("No se pudo recuperar el término de búsqueda de Metro");
        return "https://www.metro.pe/api/catalog_system/pub/products/search/"
                + encode(term) + "?_from=0&_to=49";
    }

    public static String termFromUrl(String sourceUrl) {
        String query = URI.create(sourceUrl).getRawQuery();
        if (query != null) {
            for (String parameter : query.split("&")) {
                if (parameter.startsWith("ft=")) {
                    return URLDecoder.decode(parameter.substring(3), StandardCharsets.UTF_8);
                }
            }
        }
        return "";
    }

    private static String encode(String term) {
        // VTEX puede rechazar algunas búsquedas de Plaza Vea si el espacio llega como '+'.
        return URLEncoder.encode(term, StandardCharsets.UTF_8).replace("+", "%20");
    }
}
