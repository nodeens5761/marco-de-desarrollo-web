package pe.agromarketperu.scraping;

import java.io.IOException;
import java.math.BigDecimal;
import java.net.URI;
import java.time.LocalDateTime;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.jsoup.Connection;
import org.jsoup.HttpStatusException;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import pe.agromarketperu.model.ProductComparisonKey;
import pe.agromarketperu.service.ProductService;
import pe.agromarketperu.service.ProductService.UpsertResult;

@Service
public class SupermarketScraperService {
    private static final Pattern PRICE = Pattern.compile("(?i)S\\s*/\\.?\\s*([0-9]{1,4}(?:[.,][0-9]{1,2})?)");
    private static final Pattern ONLINE_PRICE = Pattern.compile("(?i)precio online[^0-9]{0,35}([0-9]{1,4}(?:[.,][0-9]{1,2})?)");
    private static final List<Source> SOURCES = List.of(
        new Source("Plaza Vea", "Abarrotes", VtexSearchUrls.plazaSearch("arroz")),
        new Source("Plaza Vea", "Abarrotes", VtexSearchUrls.plazaSearch("aceite")),
        new Source("Plaza Vea", "Lácteos", VtexSearchUrls.plazaSearch("leche")),
        new Source("Plaza Vea", "Lácteos", VtexSearchUrls.plazaSearch("yogurt")),
        new Source("Plaza Vea", "Abarrotes", VtexSearchUrls.plazaSearch("fideos")),
        new Source("Plaza Vea", "Abarrotes", VtexSearchUrls.plazaSearch("atun")),
        new Source("Plaza Vea", "Frutas y Verduras", VtexSearchUrls.plazaSearch("frutas")),
        new Source("Plaza Vea", "Frutas y Verduras", VtexSearchUrls.plazaSearch("verduras")),
        new Source("Plaza Vea", "Carnes y Aves", VtexSearchUrls.plazaSearch("pollo")),
        new Source("Plaza Vea", "Bebidas", VtexSearchUrls.plazaSearch("gaseosas")),
        new Source("Plaza Vea", "Limpieza e Higiene", VtexSearchUrls.plazaSearch("detergente")),
        new Source("Plaza Vea", "Abarrotes", VtexSearchUrls.plazaSearch("huevos")),
        new Source("Plaza Vea", "Bebidas", VtexSearchUrls.plazaSearch("agua")),
        // Búsquedas por marcas compartidas para aumentar coincidencias reales entre tiendas.
        new Source("Plaza Vea", "Abarrotes", VtexSearchUrls.plazaSearch("primor")),
        new Source("Plaza Vea", "Lácteos", VtexSearchUrls.plazaSearch("gloria")),
        new Source("Plaza Vea", "Abarrotes", VtexSearchUrls.plazaSearch("florida")),
        new Source("Plaza Vea", "Bebidas", VtexSearchUrls.plazaSearch("coca cola")),

        new Source("Tottus", "Abarrotes", "https://www.tottus.com.pe/tottus-pe/lista/CATG16815/Arroz"),
        new Source("Tottus", "Abarrotes", "https://www.tottus.com.pe/tottus-pe/lista/CATG16817/Aceite"),
        new Source("Tottus", "Lácteos", "https://www.tottus.com.pe/tottus-pe/lista/CATG16782/Leches"),
        new Source("Tottus", "Frutas y Verduras", "https://www.tottus.com.pe/tottus-pe/lista/CATG16681/Frutas"),
        new Source("Tottus", "Carnes y Aves", "https://www.tottus.com.pe/tottus-pe/lista/CATG17691/Pollo"),
        new Source("Tottus", "Carnes y Aves", "https://www.tottus.com.pe/tottus-pe/lista/CATG16076/Carnes"),
        new Source("Tottus", "Carnes y Aves", "https://www.tottus.com.pe/tottus-pe/lista/CATG16074/Pescados-y-Mariscos"),
        new Source("Tottus", "Bebidas", "https://www.tottus.com.pe/tottus-pe/lista/CATG16845/Gaseosas"),
        new Source("Tottus", "Limpieza e Higiene", "https://www.tottus.com.pe/tottus-pe/seleccion/detergente"),
        new Source("Tottus", "Lácteos", "https://www.tottus.com.pe/tottus-pe/lista/CATG16783/Yogurt"),
        new Source("Tottus", "Abarrotes", "https://www.tottus.com.pe/tottus-pe/seleccion/huevo"),
        new Source("Tottus", "Bebidas", "https://www.tottus.com.pe/tottus-pe/lista/CATG16846/Aguas"),
        new Source("Tottus", "Abarrotes", "https://www.tottus.com.pe/tottus-pe/lista/CATG17705/Conservas"),
        // Páginas oficiales de marcas con presencia en los otros dos supermercados.
        new Source("Tottus", "Abarrotes", "https://www.tottus.com.pe/tottus-pe/marca/PRIMOR"),
        new Source("Tottus", "Lácteos", "https://www.tottus.com.pe/tottus-pe/marca/GLORIA"),
        new Source("Tottus", "Abarrotes", "https://www.tottus.com.pe/tottus-pe/marca/FLORIDA"),
        new Source("Tottus", "Bebidas", "https://www.tottus.com.pe/tottus-pe/marca/COCA%20COLA"),

        new Source("Metro", "Abarrotes", VtexSearchUrls.metroSearch("arroz")),
        new Source("Metro", "Abarrotes", VtexSearchUrls.metroSearch("aceite")),
        new Source("Metro", "Lácteos", VtexSearchUrls.metroSearch("leche")),
        new Source("Metro", "Lácteos", VtexSearchUrls.metroSearch("yogurt")),
        new Source("Metro", "Abarrotes", VtexSearchUrls.metroSearch("atun")),
        new Source("Metro", "Carnes y Aves", VtexSearchUrls.metroSearch("pollo")),
        new Source("Metro", "Frutas y Verduras", VtexSearchUrls.metroSearch("frutas")),
        new Source("Metro", "Frutas y Verduras", VtexSearchUrls.metroSearch("verduras")),
        new Source("Metro", "Bebidas", VtexSearchUrls.metroSearch("gaseosas")),
        new Source("Metro", "Limpieza e Higiene", VtexSearchUrls.metroSearch("detergente")),
        new Source("Metro", "Abarrotes", VtexSearchUrls.metroSearch("fideos")),
        new Source("Metro", "Abarrotes", VtexSearchUrls.metroSearch("huevos")),
        new Source("Metro", "Carnes y Aves", VtexSearchUrls.metroSearch("carne")),
        // Las búsquedas por marca traen presentaciones comunes que no siempre aparecen
        // entre los primeros resultados de las consultas genéricas por categoría.
        new Source("Metro", "Abarrotes", VtexSearchUrls.metroSearch("primor")),
        new Source("Metro", "Lácteos", VtexSearchUrls.metroSearch("gloria")),
        new Source("Metro", "Abarrotes", VtexSearchUrls.metroSearch("florida")),
        new Source("Metro", "Bebidas", VtexSearchUrls.metroSearch("coca cola"))
    );

    private final ProductService products;
    private final ObjectMapper json;
    private final int timeout;
    private final int maxPerPage;

    public SupermarketScraperService(ProductService products, ObjectMapper json,
            @Value("${agromarket.scraping.timeout-ms:12000}") int timeout,
            @Value("${agromarket.scraping.max-products-per-page:24}") int maxPerPage) {
        this.products = products;
        this.json = json;
        this.timeout = timeout;
        this.maxPerPage = maxPerPage;
    }


    public ScrapingReport actualizar() {
        List<CompletableFuture<StoreResult>> tasks = List.of(
            CompletableFuture.supplyAsync(() -> scrapeStore("Plaza Vea", sourcesFor("Plaza Vea"))),
            CompletableFuture.supplyAsync(() -> scrapeStore("Tottus", sourcesFor("Tottus"))),
            CompletableFuture.supplyAsync(() -> scrapeStore("Metro", sourcesFor("Metro")))
        );
        CompletableFuture.allOf(tasks.toArray(CompletableFuture[]::new)).join();
        List<StoreResult> stores = tasks.stream().map(CompletableFuture::join).toList();

        Map<String, ScrapedOffer> unique = new LinkedHashMap<>();
        List<String> errors = new ArrayList<>();
        List<String> successful = new ArrayList<>();
        for (StoreResult result : stores) {
            errors.addAll(result.errors());
            if (!result.products().isEmpty()) successful.add(result.tienda() + " (" + result.products().size() + " productos detectados)");
            for (ScrapedOffer offer : result.products()) {
                String key = ProductComparisonKey.fromName(offer.nombre()) + "|" + offer.unidadPrecio() + "|" + offer.tienda();
                unique.putIfAbsent(key, offer);
            }
        }

        int created = 0;
        int updated = 0;
        int histories = 0;
        for (ScrapedOffer offer : unique.values()) {
            try {
                UpsertResult result = products.upsertScraped(offer);
                if (result.created()) created++;
                if (result.priceChanged()) updated++;
                if (result.historyAdded()) histories++;
            } catch (RuntimeException e) {
                errors.add(offer.tienda() + ": no se pudo guardar " + offer.nombre() + " (" + shortError(e) + ")");
            }
        }

        int found = unique.size();
        String message = found == 0
                ? "No se encontraron ofertas verificables. Se conservaron los últimos precios válidos del catálogo."
                : "Se procesaron " + found + " ofertas con página de producto e imagen identificables.";
        if (found > 0 && !errors.isEmpty()) message += " Algunas fuentes no respondieron o no pudieron procesarse.";
        return new ScrapingReport(LocalDateTime.now().withNano(0), found, created, updated, histories, successful, errors, message);
    }

    private List<Source> sourcesFor(String store) {
        return SOURCES.stream().filter(s -> s.tienda().equals(store)).toList();
    }

    private StoreResult scrapeStore(String store, List<Source> sources) {
        List<ScrapedOffer> all = new ArrayList<>();
        List<String> errors = new ArrayList<>();
        int pages = 0;
        for (Source source : sources) {
            try {
                List<ScrapedOffer> extracted;
                if (source.url().contains("/api/catalog_system/pub/products/search")) {
                    extracted = extractVtexSource(source);
                } else {
                    extracted = extract(fetch(source.url()), source);
                }
                pages++;
                all.addAll(extracted);
                if (extracted.isEmpty()) {
                    String reason = "Tottus".equals(store)
                            ? "la página respondió, pero no se identificó un producto con precio de internet, ficha oficial e imagen en el JSON SSR/HTML"
                            : "la página respondió, pero no se reconocieron ofertas válidas";
                    errors.add(store + ": " + reason + ": " + source.url());
                }
            } catch (Exception e) {
                errors.add(store + ": no fue posible leer " + source.url() + " (" + shortError(e) + ")");
            }
            pause(350);
        }
        return new StoreResult(store, pages, deduplicate(all), errors);
    }

    private List<ScrapedOffer> extractVtexSource(Source source) throws Exception {
        try {
            return extractVtex(fetchText(source.url()), source);
        } catch (HttpStatusException error) {
            if (error.getStatusCode() != 400) throw error;
            if ("Metro".equals(source.tienda())) {
                String fallbackUrl = VtexSearchUrls.metroPathSearch(source.url());
                try {
                    return extractVtex(fetchText(fallbackUrl), source);
                } catch (Exception fallbackError) {
                    throw new IOException("Metro rechazó la búsqueda VTEX por parámetro ft y también falló la ruta de búsqueda alternativa: "
                            + shortError(fallbackError), fallbackError);
                }
            }
            if ("Plaza Vea".equals(source.tienda())) {
                return extractPlazaVeaFallback(source);
            }
            throw error;
        }
    }

    private List<ScrapedOffer> extractPlazaVeaFallback(Source source) throws Exception {
        String pathUrl = VtexSearchUrls.plazaPathSearch(source.url());
        Exception pathFailure = null;
        try {
            List<ScrapedOffer> pathResults = extractVtex(fetchText(pathUrl), source);
            if (!pathResults.isEmpty()) return pathResults;
        } catch (Exception e) {
            pathFailure = e;
        }

        // Para términos compuestos como "coca cola", una búsqueda amplia por
        // la primera palabra evita el 400 de la consulta original. La respuesta
        // sigue pasando por extractVtex y sus validaciones de ficha, precio e imagen.
        String term = VtexSearchUrls.termFromUrl(source.url());
        String simpleTerm = term.trim().split("\\s+")[0];
        if (!simpleTerm.isBlank() && !simpleTerm.equalsIgnoreCase(term)) {
            Source simpleSource = new Source(source.tienda(), source.categoria(), VtexSearchUrls.plazaSearch(simpleTerm));
            try {
                return extractVtex(fetchText(simpleSource.url()), simpleSource);
            } catch (Exception simpleFailure) {
                String detail = pathFailure == null ? shortError(simpleFailure)
                        : shortError(pathFailure) + "; búsqueda amplia: " + shortError(simpleFailure);
                throw new IOException("Plaza Vea rechazó la consulta VTEX original y no respondió a las búsquedas alternativas: "
                        + detail, simpleFailure);
            }
        }
        if (pathFailure != null) {
            throw new IOException("Plaza Vea rechazó la búsqueda VTEX por parámetro ft y también falló la ruta alternativa: "
                    + shortError(pathFailure), pathFailure);
        }
        return List.of();
    }

    private List<ScrapedOffer> deduplicate(List<ScrapedOffer> offers) {
        Map<String, ScrapedOffer> result = new LinkedHashMap<>();
        for (ScrapedOffer offer : offers) {
            String key = ProductComparisonKey.fromName(offer.nombre()) + "|" + offer.unidadPrecio() + "|" + offer.tienda();
            result.putIfAbsent(key, offer);
        }
        return new ArrayList<>(result.values());
    }

    private Document fetch(String url) throws Exception {
        Exception failure = null;
        for (int attempt = 0; attempt < 2; attempt++) {
            try { return connection(url, false).get(); }
            catch (Exception e) {
                if (!retryable(e)) throw e;
                failure = e;
                pause(350);
            }
        }
        throw failure;
    }

    private String fetchText(String url) throws Exception {
        Exception failure = null;
        for (int attempt = 0; attempt < 2; attempt++) {
            try {
                Connection.Response response = connection(url, true).execute();
                if (response.statusCode() >= 400) throw new HttpStatusException("HTTP " + response.statusCode(), response.statusCode(), url);
                return response.body();
            } catch (Exception e) {
                if (!retryable(e)) throw e;
                failure = e;
                pause(350);
            }
        }
        throw failure;
    }

    private boolean retryable(Exception error) {
        if (!(error instanceof HttpStatusException status)) return true;
        int code = status.getStatusCode();
        return code == 408 || code == 429 || code >= 500;
    }

    private void pause(long millis) {
        try { Thread.sleep(millis); }
        catch (InterruptedException e) { Thread.currentThread().interrupt(); }
    }

    private Connection connection(String url, boolean jsonResponse) {
        String host = url.contains("plazavea.com.pe") ? "https://www.plazavea.com.pe/"
                : url.contains("tottus.com.pe") ? "https://www.tottus.com.pe/" : "https://www.metro.pe/";
        return Jsoup.connect(url)
                .userAgent("Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/130.0.0.0 Safari/537.36")
                .header("Accept-Language", "es-PE,es;q=0.9,en;q=0.7")
                .header("Accept", jsonResponse ? "application/json, text/plain, */*" : "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
                .header("Referer", host)
                .header("Cache-Control", "no-cache")
                .header("Upgrade-Insecure-Requests", jsonResponse ? "0" : "1")
                .header("Sec-Fetch-Dest", jsonResponse ? "empty" : "document")
                .header("Sec-Fetch-Mode", jsonResponse ? "cors" : "navigate")
                .header("Sec-Fetch-Site", "same-origin")
                .timeout(timeout)
                .followRedirects(true)
                .ignoreHttpErrors(false)
                .ignoreContentType(jsonResponse);
    }

    private List<ScrapedOffer> extractVtex(String body, Source source) throws Exception {
        JsonNode root = json.readTree(body);
        Map<String, ScrapedOffer> found = new LinkedHashMap<>();
        if (root == null || !root.isArray()) throw new IOException("La API pública no devolvió un listado de productos");
        for (JsonNode product : root) {
            String name = firstText(product, "productName", "productTitle", "name");
            if (!isPlausibleName(name)) continue;
            String link = text(product.get("link"));
            if (link.isBlank()) continue;
            String productBase = baseUrl(source.tienda());
            String url = absolute(link, productBase);
            String image = "";
            JsonNode items = product.path("items");
            if (items.isArray()) {
                for (JsonNode item : items) {
                    if (image.isBlank()) image = imageFrom(item);
                    JsonNode sellers = item.path("sellers");
                    if (!sellers.isArray()) continue;
                    for (JsonNode seller : sellers) {
                        JsonNode offer = seller.path("commertialOffer");
                        BigDecimal price = firstDecimal(offer, "SellingPrice", "Price", "price");
                        JsonNode stock = offer.get("AvailableQuantity");
                        boolean outOfStock = stock != null && stock.isNumber() && stock.asInt() <= 0;
                        // En Metro, la cantidad puede ser cero por el contexto público de entrega
                        // aunque la ficha siga mostrando un precio vigente. No descartamos esa oferta.
                        if (price == null || (outOfStock && source.tienda().equals("Plaza Vea"))) continue;
                        String imageUrl = safeImage(image, productBase);
                        String unit = firstText(item, "measurementUnit", "unit");
                        add(found, new ScrapedOffer(cleanName(name), categoryFor(name, source.categoria()), source.tienda(), price,
                                normalizeUnit(unit), imageUrl, url));
                        break;
                    }
                    if (found.size() >= maxPerPage) break;
                }
            }
            if (found.size() >= maxPerPage) break;
        }
        return new ArrayList<>(found.values());
    }

    private String baseUrl(String store) {
        return switch (store) {
            case "Tottus" -> "https://www.tottus.com.pe/";
            case "Metro" -> "https://www.metro.pe/";
            default -> "https://www.plazavea.com.pe/";
        };
    }

    private String imageFrom(JsonNode item) {
        JsonNode images = item.path("images");
        if (images.isArray() && images.size() > 0) return text(images.get(0).path("imageUrl"));
        return "";
    }

    private BigDecimal firstDecimal(JsonNode node, String... names) {
        for (String name : names) {
            BigDecimal value = decimal(node.get(name));
            if (value != null) return value;
        }
        return null;
    }

    private String firstText(JsonNode node, String... names) {
        for (String name : names) {
            String value = text(node.get(name));
            if (!value.isBlank()) return value;
        }
        return "";
    }

    private List<ScrapedOffer> extract(Document document, Source source) {
        Map<String, ScrapedOffer> result = new LinkedHashMap<>();
        boolean tottus = source.tienda().equals("Tottus");
        if (tottus) {
            extractTottusNextData(document, source, result);
            if (result.size() >= maxPerPage) return new ArrayList<>(result.values());
        }
        boolean detailPage = tottus && (source.url().contains("/articulo/") || source.url().contains("/product/"));
        if (detailPage && document.text().toLowerCase(Locale.ROOT).contains("producto sin stock")) return List.of();
        if (detailPage) {
            extractTottusDetail(document, source, result);
            collectStructuredOffers(document, source, result);
            return new ArrayList<>(result.values());
        }
        String linksSelector = tottus
                ? "a[href*=\"/articulo/\"], a[href*=\"/product/\"], a[data-url], a[data-href], a[data-product-url]"
                : "a[href]";
        for (Element link : document.select(linksSelector)) {
            String rawHref = firstNonBlank(link.attr("href"), link.attr("data-url"), link.attr("data-href"), link.attr("data-product-url"));
            String href = absolute(rawHref, document.location());
            if (!isProductLink(href, source.tienda())) continue;
            Element card = findCard(link);
            String name = cardName(link, card, source.tienda());
            String cardText = card == null ? link.text() : card.text();
            String normalizedCardText = cardText.toLowerCase(Locale.ROOT);
            if (normalizedCardText.contains("agotado") || normalizedCardText.contains("sin stock")
                    || normalizedCardText.contains("no disponible")) continue;
            PriceValue price = extractPriceInfo(cardText, source.tienda());
            if (name.isBlank() || price == null) continue;
            String image = card == null ? "" : card.select("img").stream()
                    .map(img -> firstNonBlank(img.absUrl("data-src"), img.absUrl("data-original"), img.absUrl("src"), img.absUrl("data-lazy-src")))
                    .filter(value -> !value.isBlank() && !value.startsWith("data:image"))
                    .findFirst().orElse("");
            add(result, new ScrapedOffer(cleanName(name), categoryFor(name, source.categoria()), source.tienda(), price.price(),
                    price.unit(), safeImage(image, document.location()), href));
            if (result.size() >= maxPerPage) break;
        }
        collectStructuredOffers(document, source, result);
        return new ArrayList<>(result.values());
    }

    private void extractTottusNextData(Document document, Source source, Map<String, ScrapedOffer> result) {
        // Jsoup reconoce el atributo id aunque el sitio cambie el orden de id/nonce/type.
        // También revisamos scripts JSON alternativos porque Tottus puede mover el estado
        // inicial entre distintos bloques sin cambiar los datos del catálogo.
        for (Element script : document.select("script")) {
            if (result.size() >= maxPerPage) return;
            String id = script.id();
            String type = script.attr("type");
            String payload = script.data();
            if (payload == null || payload.isBlank()) payload = script.html();
            if (payload == null || payload.isBlank()) continue;

            boolean nextData = "__NEXT_DATA__".equalsIgnoreCase(id);
            boolean productState = (payload.contains("displayName") || payload.contains("productName"))
                    && (payload.contains("internetPrice") || payload.contains("prices") || payload.contains("productId"));
            boolean jsonBlock = type.toLowerCase(Locale.ROOT).contains("json") && productState;
            boolean inlineState = productState && (payload.stripLeading().startsWith("{")
                    || payload.stripLeading().startsWith("[") || payload.contains("__NEXT_DATA__"));
            if (!nextData && !jsonBlock && !inlineState) continue;
            parseTottusJson(payload, source, result);
        }
    }

    private void parseTottusJson(String payload, Source source, Map<String, ScrapedOffer> result) {
        try {
            collectTottusProducts(json.readTree(payload), source, result);
            return;
        } catch (Exception ignored) {
            // Algunos SSR envuelven el JSON en una asignación JavaScript.
        }
        int objectStart = payload.indexOf('{');
        int objectEnd = payload.lastIndexOf('}');
        if (objectStart >= 0 && objectEnd > objectStart) {
            try {
                collectTottusProducts(json.readTree(payload.substring(objectStart, objectEnd + 1)), source, result);
            } catch (Exception ignored) {
                // Se conserva el respaldo HTML/JSON-LD.
            }
        }
    }

    private void collectTottusProducts(JsonNode node, Source source, Map<String, ScrapedOffer> result) {
        if (node == null || result.size() >= maxPerPage) return;
        if (node.isTextual()) {
            String embedded = node.asText().trim();
            if ((embedded.startsWith("{") || embedded.startsWith("["))
                    && (embedded.contains("displayName") || embedded.contains("internetPrice"))) {
                parseTottusJson(embedded, source, result);
            }
            return;
        }
        if (node.isArray()) {
            for (JsonNode child : node) {
                collectTottusProducts(child, source, result);
                if (result.size() >= maxPerPage) return;
            }
            return;
        }
        if (!node.isObject()) return;

        String name = firstText(node, "displayName", "productName", "productTitle", "title", "name");
        if (isTottusCatalogName(name)) {
            BigDecimal price = tottusCurrentPrice(node);
            String productUrl = tottusProductUrl(node, name);
            String image = tottusImage(node);
            String imageUrl = safeImage(image, baseUrl(source.tienda()));
            if (price != null && !productUrl.isBlank() && !imageUrl.isBlank()) {
                add(result, new ScrapedOffer(cleanName(name), categoryFor(name, source.categoria()), source.tienda(),
                        price, tottusUnit(node), imageUrl, productUrl));
            }
        }

        var fields = node.fields();
        while (fields.hasNext() && result.size() < maxPerPage) {
            Map.Entry<String, JsonNode> entry = fields.next();
            if (entry.getValue().isContainerNode() || entry.getValue().isTextual())
                collectTottusProducts(entry.getValue(), source, result);
        }
    }

    private BigDecimal tottusCurrentPrice(JsonNode product) {
        JsonNode prices = product.get("prices");
        if (prices != null && prices.isArray()) {
            BigDecimal normal = null;
            for (JsonNode item : prices) {
                String type = firstText(item, "type", "priceType", "price_type", "label", "key", "name")
                        .toLowerCase(Locale.ROOT);
                BigDecimal value = priceValue(item);
                if (value == null) continue;
                if (type.contains("internet") || type.contains("selling") || type.contains("sale")
                        || type.contains("offer") || type.contains("vigente")) return value;
                if (type.contains("normal") || type.contains("regular") || type.contains("list")
                        || type.contains("lista")) normal = value;
            }
            if (normal != null) return normal;
        }
        if (prices != null && prices.isObject()) {
            for (String key : List.of("internetPrice", "internet_price", "sellingPrice", "selling_price", "salePrice", "sale_price", "offerPrice", "currentPrice", "current_price", "price")) {
                BigDecimal value = priceValue(prices.get(key));
                if (value != null) return value;
            }
            BigDecimal normal = priceValue(prices.has("normalPrice") ? prices.get("normalPrice") : prices.get("normal_price"));
            if (normal != null) return normal;
        }
        for (String key : List.of("internetPrice", "internet_price", "sellingPrice", "selling_price", "salePrice", "sale_price", "offerPrice", "currentPrice", "current_price", "priceInfo", "priceDetail", "price", "priceValue")) {
            BigDecimal value = priceValue(product.get(key));
            if (value != null) return value;
        }
        return priceValue(product.has("normalPrice") ? product.get("normalPrice") : product.get("normal_price"));
    }

    private BigDecimal priceValue(JsonNode value) {
        if (value == null || value.isNull()) return null;
        if (value.isValueNode()) return money(value.asText());
        if (value.isArray()) {
            for (JsonNode item : value) {
                BigDecimal parsed = priceValue(item);
                if (parsed != null) return parsed;
            }
        }
        for (String key : List.of("value", "price", "amount", "formatted", "formattedValue", "formattedPrice", "displayValue", "rawValue", "priceValue", "currentPrice", "internetPrice", "sellingPrice")) {
            BigDecimal parsed = priceValue(value.get(key));
            if (parsed != null) return parsed;
        }
        return null;
    }

    private String tottusProductUrl(JsonNode product, String name) {
        String raw = firstText(product, "productUrl", "productURL", "productPageUrl", "canonicalUrl", "canonicalURL",
                "url", "link", "href", "linkUrl", "urlKey");
        String base = baseUrl("Tottus");
        String resolved = absolute(raw, base);
        if (isProductLink(resolved, "Tottus")) return resolved;

        String id = firstText(product, "productId", "productID", "idProduct", "product_id", "skuId", "sku", "id");
        if (id.isBlank() || !id.matches("[0-9]{5,}")) return "";
        String slug = firstText(product, "slug", "urlSlug", "productSlug", "seoUrl", "seoName");
        if (slug.isBlank()) slug = slugify(name);
        // El enlace /articulo/ es la ficha pública que hoy publica Tottus Perú.
        return base + "tottus-pe/articulo/" + id + "/" + slug;
    }

    private String tottusImage(JsonNode product) {
        for (String key : List.of("imageUrl", "imageURL", "image_url", "mainImage", "mainImageUrl", "main_image", "primaryImage", "primaryImageUrl", "thumbnailUrl", "image", "picture")) {
            String value = imageValue(product.get(key));
            if (!value.isBlank()) return value;
        }
        for (String key : List.of("images", "imageUrls", "media", "gallery", "productImages", "imageList", "mediaUrls", "imagesUrls", "pictures")) {
            String value = imageValue(product.get(key));
            if (!value.isBlank()) return value;
        }
        return "";
    }

    private String imageValue(JsonNode node) {
        if (node == null || node.isNull()) return "";
        if (node.isTextual()) {
            String value = node.asText().trim();
            return value.matches("(?i)^(https?:)?//.+") || value.startsWith("/") ? value : "";
        }
        if (node.isArray()) {
            for (JsonNode item : node) {
                String value = imageValue(item);
                if (!value.isBlank()) return value;
            }
            return "";
        }
        if (node.isObject()) {
            for (String key : List.of("imageUrl", "imageURL", "url", "src", "source", "path", "largeImageUrl", "original", "href", "thumbnail")) {
                String value = imageValue(node.get(key));
                if (!value.isBlank()) return value;
            }
            var fields = node.fields();
            while (fields.hasNext()) {
                String value = imageValue(fields.next().getValue());
                if (!value.isBlank()) return value;
            }
        }
        return "";
    }

    private String tottusUnit(JsonNode product) {
        String unit = firstText(product, "measurementUnit", "measurementUnitUn", "unit", "unitOfMeasure", "priceUnit");
        if (unit.isBlank()) unit = firstText(product.path("measurements"), "measurementUnit", "unit", "unitOfMeasure");
        if (unit.isBlank()) unit = firstText(product.path("prices"), "measurementUnit", "unit", "unitOfMeasure");
        return normalizeUnit(unit);
    }

    private String slugify(String value) {
        return ProductComparisonKey.normalize(value).replace(' ', '-').replaceAll("[^a-z0-9-]", "");
    }

    private boolean isTottusCatalogName(String name) {
        String value = name == null ? "" : name.replaceAll("\\s+", " ").trim();
        String normalized = ProductComparisonKey.normalize(value);
        boolean nonFoodMerchandise = hasAny(normalized, List.of(
                "pelota", "destapador", "juguete", "juguetes", "vaso", "vasos", "hot wheels",
                "fifa", "camiseta", "accesorio", "accesorios", "auto", "carro", "juego de mesa"));
        return value.length() >= 5 && value.length() <= 180
                && normalized.matches(".*[a-z].*")
                && !normalized.contains("resultados")
                && !normalized.contains("ofertas y promociones")
                && !normalized.equals("tottus")
                && !normalized.equals("ver mas")
                && !nonFoodMerchandise
                && isRelevantProduct(value);
    }

    private void extractTottusDetail(Document document, Source source, Map<String, ScrapedOffer> result) {
        Element heading = document.selectFirst("main h1, h1");
        String name = heading == null ? "" : cleanName(heading.text());
        Element block = findDetailBlock(heading);
        String text = block == null ? document.select("main").text() : block.text();
        PriceValue price = extractPriceInfo(text, source.tienda());
        if (price == null) price = extractPriceInfo(document.text(), source.tienda());
        if (name.isBlank() || price == null) return;
        String image = "";
        Element meta = document.selectFirst("meta[property=og:image], meta[name=twitter:image]");
        if (meta != null) image = meta.attr("content");
        if (image.isBlank() && block != null) {
            Element img = block.selectFirst("img[data-src], img[data-original], img[src]");
            if (img != null) image = firstNonBlank(img.absUrl("data-src"), img.absUrl("data-original"), img.absUrl("src"));
        }
        add(result, new ScrapedOffer(name, categoryFor(name, source.categoria()), source.tienda(), price.price(),
                price.unit(), safeImage(image, document.location()), document.location()));
    }

    private Element findDetailBlock(Element heading) {
        for (Element current = heading; current != null; current = current.parent()) {
            String value = current.text().replace(' ', ' ').replace(' ', ' ');
            if (value.length() > 1800) break;
            if (value.length() >= 20 && PRICE.matcher(value).find()) return current;
        }
        return null;
    }

    private void collectStructuredOffers(Document document, Source source, Map<String, ScrapedOffer> result) {
        for (Element script : document.select("script[type=application/ld+json]")) {
            try { collectJson(json.readTree(script.data().isBlank() ? script.html() : script.data()), source, document, result); }
            catch (Exception ignored) {}
        }
    }

    private void collectJson(JsonNode node, Source source, Document doc, Map<String, ScrapedOffer> out) {
        if (node == null) return;
        if (node.isArray()) { node.forEach(n -> collectJson(n, source, doc, out)); return; }
        JsonNode type = node.get("@type");
        boolean productType = type != null && ((type.isTextual() && type.asText().equalsIgnoreCase("Product")) || (type.isArray() && iterableContains(type, "Product")));
        if (productType) {
            String name = text(node.get("name"));
            BigDecimal price = priceFromOffers(node.get("offers"));
            String rawUrl = text(node.get("url"));
            String url = rawUrl.isBlank() ? "" : absolute(rawUrl, doc.location());
            String image = text(node.get("image"));
            if (node.get("image") != null && node.get("image").isArray() && node.get("image").size() > 0) image = text(node.get("image").get(0));
            if (!name.isBlank() && price != null && !url.isBlank()) {
                String imageUrl = safeImage(image, doc.location());
                add(out, new ScrapedOffer(cleanName(name), categoryFor(name, source.categoria()), source.tienda(), price,
                        "UN", imageUrl, url));
            }
        }
        node.fields().forEachRemaining(entry -> {
            if (entry.getValue().isContainerNode()) collectJson(entry.getValue(), source, doc, out);
        });
    }

    private BigDecimal priceFromOffers(JsonNode offers) {
        if (offers == null) return null;
        if (offers.isArray()) {
            for (JsonNode offer : offers) {
                BigDecimal value = decimal(offer.has("price") ? offer.get("price") : offer.get("lowPrice"));
                if (value != null) return value;
            }
            return null;
        }
        return decimal(offers.has("price") ? offers.get("price") : offers.get("lowPrice"));
    }

    private PriceValue extractPriceInfo(String raw, String store) {
        String value = raw == null ? "" : raw.replace(' ', ' ').replace(' ', ' ');
        Matcher online = ONLINE_PRICE.matcher(value);
        if ((store.equals("Plaza Vea") || store.equals("Metro")) && online.find()) {
            BigDecimal price = money(online.group(1));
            if (price != null) return new PriceValue(price, unitAfter(value.substring(online.end())));
        }
        Matcher matcher = PRICE.matcher(value);
        PriceValue best = null;
        while (matcher.find()) {
            BigDecimal price = money(matcher.group(1));
            if (price != null && (best == null || price.compareTo(best.price()) < 0))
                best = new PriceValue(price, unitAfter(value.substring(matcher.end())));
        }
        return best;
    }

    private String unitAfter(String text) {
        String normalized = text == null ? "" : text.trim().toUpperCase(Locale.ROOT);
        return normalized.matches("^[^A-Z0-9]{0,10}(?:POR\\s+)?(?:KG|KILO|KILOGRAMO)(\\b|\\s|$).*") ? "KG" : "UN";
    }

    private Element findCard(Element link) {
        Element current = link;
        Element fallback = link.parent();
        for (int i = 0; i < 12 && current != null; i++, current = current.parent()) {
            String value = current.text().replace(' ', ' ').replace(' ', ' ');
            if (value.length() > 900) continue;
            boolean hasPrice = PRICE.matcher(value).find() || ONLINE_PRICE.matcher(value).find();
            boolean hasImage = !current.select("img").isEmpty();
            boolean hasTitle = !current.select("h1,h2,h3,h4,[class*=product-name],[class*=productName],[class*=product-title],[class*=productTitle],[data-testid*=product-name]").isEmpty();
            if (hasPrice && (hasImage || hasTitle)) return current;
        }
        return fallback;
    }

    private String cardName(Element link, Element card, String store) {
        String title = firstNonBlank(link.attr("title"), link.attr("aria-label"));
        if (!title.isBlank() && (isPlausibleName(title) || ("Tottus".equals(store) && isTottusCatalogName(title)))) return title;
        if (card != null) {
            Element heading = card.selectFirst("h1,h2,h3,h4,[class*=product-name],[class*=productName],[class*=product-title],[class*=productTitle],[data-testid*=product-name],[data-testid*=product-title],[data-product-name],[data-testid*=name]");
            if (heading != null && (isPlausibleName(heading.text()) || ("Tottus".equals(store) && isTottusCatalogName(heading.text())))) return heading.text();
            String dataName = firstNonBlank(card.attr("data-product-name"), card.attr("data-name"), card.attr("data-title"));
            if (isPlausibleName(dataName) || ("Tottus".equals(store) && isTottusCatalogName(dataName))) return dataName;
            Element image = card.selectFirst("img[alt]");
            if (image != null && (isPlausibleName(image.attr("alt")) || ("Tottus".equals(store) && isTottusCatalogName(image.attr("alt"))))) return image.attr("alt");
        }
        title = link.text();
        return isPlausibleName(title) || ("Tottus".equals(store) && isTottusCatalogName(title)) ? title : "";
    }

    private boolean isProductLink(String href, String store) {
        if (href == null || href.isBlank()) return false;
        try {
            URI uri = URI.create(href);
            String host = uri.getHost() == null ? "" : uri.getHost().toLowerCase(Locale.ROOT);
            String path = uri.getPath() == null ? "" : uri.getPath().toLowerCase(Locale.ROOT);
            if (!"https".equalsIgnoreCase(uri.getScheme())) return false;
            boolean officialHost = switch (store) {
                case "Plaza Vea" -> host.equals("plazavea.com.pe") || host.endsWith(".plazavea.com.pe");
                case "Tottus" -> host.equals("tottus.com.pe") || host.endsWith(".tottus.com.pe");
                case "Metro" -> host.equals("metro.pe") || host.endsWith(".metro.pe");
                default -> false;
            };
            if (!officialHost) return false;
            if (store.equals("Tottus")) return path.contains("/articulo/") || path.contains("/product/");
            return path.endsWith("/p") || path.endsWith("/p/");
        } catch (Exception e) {
            return false;
        }
    }

    private boolean isPlausibleName(String name) {
        String value = name == null ? "" : name.replaceAll("\\s+", " ").trim();
        return value.length() >= 4 && value.length() <= 180
                && !value.matches("(?i).*\\d+ resultados?.*") && isRelevantProduct(value);
    }

    private boolean isRelevantProduct(String name) {
        String s = ProductComparisonKey.normalize(name);
        return hasAny(s, List.of(
                "arroz", "aceite", "leche", "azucar", "fideo", "fideos", "spaghetti", "pasta", "pastas", "lenteja", "lentejas",
                "frejol", "frejoles", "frijol", "frijoles", "atun", "papa", "papas", "camote", "camotes", "platano", "platanos",
                "banana", "bananas", "huevo", "huevos", "harina", "quinua", "avena", "cebolla", "cebollas", "tomate", "tomates", "menestra",
                "menestras", "pollo", "sal", "galleta", "galletas", "pan", "detergente", "detergentes", "lejia", "lavavajilla",
                "lavavajillas", "lavaplatos", "papel higienico", "pasta dental", "shampoo", "shampoos", "champu", "gaseosa", "gaseosas",
                "coca cola", "inca kola", "bebida", "bebidas", "agua", "aguas", "naranja", "naranjas", "manzana", "manzanas", "limon",
                "limones", "palta", "paltas", "zanahoria", "zanahorias", "ajo", "ajos", "carne", "carnes", "res", "pescado",
                "pescados", "cerdo", "tilapia", "trucha", "bonito", "salmon", "langostino", "langostinos", "pejerrey", "merluza", "pavita", "pechuga", "bistec", "bisteck", "chuleta", "chancho", "yogurt", "yogurts", "yogur", "yogures", "queso", "quesos", "mantequilla", "crema de leche",
                "fresa", "fresas", "arandano", "arandanos", "blueberry", "fruta", "frutas", "pera", "peras", "uva", "uvas",
                "mango", "mangos", "papaya", "papayas", "melon", "melones", "sandia", "sandias", "pepino", "pepinos", "lechuga",
                "lechugas", "verdura", "verduras", "brocoli", "brocolis", "espinaca", "espinacas", "pimiento", "pimientos", "apio",
                "zapallo", "zapallos", "garbanzo", "garbanzos", "poroto", "porotos", "choclo", "choclos", "acelga", "acelgas",
                "maiz", "salchicha", "salchichas", "embutido", "embutidos"));
    }

    private String categoryFor(String name, String fallback) {
        String s = ProductComparisonKey.normalize(name);
        if (hasAny(s, List.of("huevo", "huevos"))) return "Abarrotes";
        if (hasAny(s, List.of("pollo", "carne", "carnes", "res", "pescado", "pescados", "cerdo", "salchicha", "salchichas", "embutido", "embutidos", "tilapia", "trucha", "bonito", "salmon", "langostino", "langostinos", "pejerrey", "merluza", "pavita", "pechuga", "bistec", "bisteck", "chuleta"))) return "Carnes y Aves";
        if (hasAny(s, List.of("leche", "yogurt", "yogurts", "yogur", "yogures", "queso", "quesos", "mantequilla", "crema de leche"))) return "Lácteos";
        if (hasAny(s, List.of("papa", "papas", "camote", "camotes", "platano", "platanos", "banana", "cebolla", "cebollas", "tomate", "tomates", "zanahoria", "zanahorias", "manzana", "manzanas", "naranja", "naranjas", "limon", "limones", "palta", "paltas", "ajo", "ajos", "fresa", "fresas", "arandano", "arandanos", "fruta", "frutas", "pera", "peras", "uva", "uvas", "mango", "mangos", "papaya", "papayas", "melon", "melones", "sandia", "sandias", "pepino", "pepinos", "lechuga", "lechugas", "verdura", "verduras", "brocoli", "brocolis", "espinaca", "espinacas", "pimiento", "pimientos", "apio", "zapallo", "zapallos", "acelga", "acelgas"))) return "Frutas y Verduras";
        if (hasAny(s, List.of("gaseosa", "gaseosas", "coca cola", "inca kola", "bebida", "bebidas", "agua", "aguas", "nectar", "jugo", "jugos", "refresco", "refrescos"))) return "Bebidas";
        if (hasAny(s, List.of("detergente", "detergentes", "lejia", "lavavajilla", "lavavajillas", "lavaplatos", "papel higienico", "pasta dental", "shampoo", "champu", "jabon", "jabones", "limpiador", "limpiadores"))) return "Limpieza e Higiene";
        return fallback == null || fallback.isBlank() ? "Abarrotes" : fallback;
    }

    private boolean hasAny(String normalized, List<String> terms) {
        for (String term : terms) {
            if (term.contains(" ")) {
                if (normalized.contains(term)) return true;
            } else if (normalized.matches(".*\\b" + Pattern.quote(term) + "\\b.*")) {
                return true;
            }
        }
        return false;
    }

    private String cleanName(String value) {
        return value.replaceAll("\\s+", " ").replaceAll("[|•]+$", "").trim();
    }

    private String safeImage(String value, String base) {
        if (value == null || value.isBlank() || value.startsWith("data:image")) return "";
        String image = absolute(value, base);
        if (image.startsWith("http://")) image = "https://" + image.substring(7);
        if (!image.startsWith("https://")) return "";
        String lower = image.toLowerCase(Locale.ROOT);
        if (lower.contains("placeholder") || lower.contains("no-image") || lower.contains("sin-imagen")) return "";
        return image;
    }

    private String absolute(String value, String base) {
        if (value == null || value.isBlank()) return "";
        try { return URI.create(base).resolve(value).toString(); } catch (Exception e) { return ""; }
    }

    private String firstNonBlank(String... values) {
        for (String value : values) if (value != null && !value.isBlank()) return value.trim();
        return "";
    }

    private String text(JsonNode node) {
        return node == null || node.isNull() ? "" : node.isValueNode() ? node.asText().trim() : "";
    }

    private BigDecimal decimal(JsonNode node) {
        if (node == null) return null;
        try { return money(node.asText()); } catch (Exception e) { return null; }
    }

    private BigDecimal money(String value) {
        if (value == null) return null;
        try {
            String normalized = value.trim().replaceAll("(?i)S\\s*/\\.?|PEN", "").replaceAll("[^0-9,.\\-]", "");
            if (normalized.isBlank()) return null;
            if (normalized.contains(",") && normalized.contains(".")) normalized = normalized.replace(",", "");
            else if (normalized.contains(",")) {
                int comma = normalized.lastIndexOf(',');
                int decimals = normalized.length() - comma - 1;
                normalized = decimals == 2 ? normalized.replace(',', '.') : normalized.replace(",", "");
            }
            BigDecimal price = new BigDecimal(normalized);
            return price.signum() > 0 && price.compareTo(new BigDecimal("1500")) < 0 ? price.setScale(2, java.math.RoundingMode.HALF_UP) : null;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private boolean iterableContains(JsonNode array, String value) {
        for (JsonNode n : array) if (n.asText().equalsIgnoreCase(value)) return true;
        return false;
    }

    private void add(Map<String, ScrapedOffer> result, ScrapedOffer offer) {
        if (offer.url() == null || offer.url().isBlank() || offer.url().length() > 500 || !isProductLink(offer.url(), offer.tienda())) return;
        if (offer.imagen() == null || offer.imagen().isBlank() || offer.imagen().length() > 500 || !offer.imagen().startsWith("https://")) return;
        boolean validName = isPlausibleName(offer.nombre())
                || ("Tottus".equals(offer.tienda()) && isTottusCatalogName(offer.nombre()));
        if (offer.nombre().length() > 180 || !validName || offer.precio() == null) return;
        String key = ProductComparisonKey.fromName(offer.nombre()) + "|" + offer.unidadPrecio() + "|" + offer.tienda();
        result.putIfAbsent(key, offer);
    }

    private String normalizeUnit(String unit) {
        if (unit == null || unit.isBlank()) return "UN";
        String normalized = unit.trim().toUpperCase(Locale.ROOT);
        return normalized.equals("KG") || normalized.equals("KILO") || normalized.equals("KILOGRAMO") ? "KG" : "UN";
    }

    private String shortError(Exception error) {
        String message = error.getMessage();
        if (message == null || message.isBlank()) return error.getClass().getSimpleName();
        return message.length() > 100 ? message.substring(0, 100) : message;
    }

    private record PriceValue(BigDecimal price, String unit) {}
    private record Source(String tienda, String categoria, String url) {}
    private record StoreResult(String tienda, int pagesRead, List<ScrapedOffer> products, List<String> errors) {}
}
