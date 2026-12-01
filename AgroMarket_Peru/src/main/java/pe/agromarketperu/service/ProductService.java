package pe.agromarketperu.service;

import java.math.BigDecimal;
import java.net.URI;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.agromarketperu.dto.ProductGroup;
import pe.agromarketperu.model.PriceHistory;
import pe.agromarketperu.model.Product;
import pe.agromarketperu.model.ProductComparisonKey;
import pe.agromarketperu.repository.PriceHistoryRepository;
import pe.agromarketperu.repository.ProductRepository;
import pe.agromarketperu.scraping.ScrapedOffer;

@Service
public class ProductService {
    private static final List<String> TIENDAS = List.of("Plaza Vea", "Tottus", "Metro");
    private static final List<String> ORIGENES_VALIDOS = List.of("SCRAPING", "MANUAL");
    private final ProductRepository products;
    private final PriceHistoryRepository history;

    public ProductService(ProductRepository products, PriceHistoryRepository history) {
        this.products = products;
        this.history = history;
    }

    public List<Product> all() {
        return products.findAllByOrderByNombreAscTiendaAsc().stream()
                .filter(this::isCatalogRecord)
                .toList();
    }

    public Product one(int id) {
        Product p = products.findById(id).orElse(null);
        return p != null && isCatalogRecord(p) ? p : null;
    }

    public List<PriceHistory> history(int id) {
        return history.findByProducto_IdOrderByRegistradoEnAsc(id);
    }

    public List<ProductGroup> groups() {
        Map<GroupKey, Map<String, Product>> grouped = new LinkedHashMap<>();
        for (Product p : all()) {
            String key = p.getClaveComparable() == null || p.getClaveComparable().isBlank()
                    ? ProductComparisonKey.fromName(p.getNombre()) : p.getClaveComparable();
            String unit = normalizeUnit(p.getUnidadPrecio());
            Map<String, Product> byStore = grouped.computeIfAbsent(new GroupKey(key, unit), k -> new LinkedHashMap<>());
            String storeKey = p.getTienda().toLowerCase(Locale.ROOT);
            byStore.merge(storeKey, p, ProductService::newerOffer);
        }
        return grouped.entrySet().stream().map(entry -> {
            List<Product> offers = entry.getValue().values().stream()
                    .sorted(Comparator.comparing(Product::getPrecio)).toList();
            Product sample = offers.get(0);
            return new ProductGroup(entry.getKey().key(), ProductComparisonKey.displayName(entry.getKey().key(), sample.getNombre()),
                    sample.getCategoria(), sample.getImagen(), entry.getKey().unit(), offers);
        }).sorted(Comparator.comparing(ProductGroup::getNombre)).toList();
    }

    private static Product newerOffer(Product current, Product candidate) {
        Comparator<Product> byUpdate = Comparator
                .comparing(Product::getFechaActualizacion, Comparator.nullsFirst(Comparator.naturalOrder()))
                .thenComparing(Product::getId, Comparator.nullsFirst(Comparator.naturalOrder()));
        return byUpdate.compare(candidate, current) > 0 ? candidate : current;
    }

    @Transactional
    public Product create(Product p) {
        validateRealSource(p);
        p.setClaveComparable(ProductComparisonKey.fromName(p.getNombre()));
        p.setUnidadPrecio(normalizeUnit(p.getUnidadPrecio()));
        boolean sameComparable = !products.findByClaveComparableAndTiendaIgnoreCaseAndUnidadPrecioIgnoreCase(
                p.getClaveComparable(), p.getTienda(), p.getUnidadPrecio()).isEmpty();
        boolean sameName = products.findFirstByNombreIgnoreCaseAndTiendaIgnoreCase(p.getNombre(), p.getTienda()).isPresent();
        if (sameComparable || sameName)
            throw new IllegalArgumentException("Ya existe una oferta de ese producto para esa tienda");
        p.setOrigen("MANUAL");
        p.setFechaActualizacion(LocalDateTime.now().withNano(0));
        Product saved = products.saveAndFlush(p);
        addHistory(saved, saved.getPrecio());
        return saved;
    }

    @Transactional
    public Product update(int id, Product changes) {
        Product current = products.findById(id).orElseThrow(() -> new IllegalArgumentException("Producto no encontrado"));
        validateRealSource(changes);
        if ("SCRAPING".equals(current.getOrigen()))
            throw new IllegalArgumentException("Las ofertas obtenidas del supermercado son de solo lectura; usa Actualizar precios.");
        Optional<Product> duplicate = products.findByClaveComparableAndTiendaIgnoreCaseAndUnidadPrecioIgnoreCase(
                ProductComparisonKey.fromName(changes.getNombre()), changes.getTienda(), normalizeUnit(changes.getUnidadPrecio()))
                .stream().filter(p -> !p.getId().equals(id)).findFirst();
        Optional<Product> sameName = products.findFirstByNombreIgnoreCaseAndTiendaIgnoreCase(
                changes.getNombre(), changes.getTienda()).filter(p -> !p.getId().equals(id));
        if (duplicate.isPresent() || sameName.isPresent())
            throw new IllegalArgumentException("Ya existe una oferta de ese producto para esa tienda");
        BigDecimal oldPrice = current.getPrecio();
        String oldUnit = normalizeUnit(current.getUnidadPrecio());
        current.setNombre(changes.getNombre());
        current.setCategoria(changes.getCategoria());
        current.setTienda(changes.getTienda());
        current.setPrecio(changes.getPrecio());
        current.setImagen(changes.getImagen());
        current.setUrl(changes.getUrl());
        current.setUnidadPrecio(normalizeUnit(changes.getUnidadPrecio()));
        current.setClaveComparable(ProductComparisonKey.fromName(changes.getNombre()));
        current.setOrigen("MANUAL");
        current.setFechaActualizacion(LocalDateTime.now().withNano(0));
        Product saved = products.saveAndFlush(current);
        if (oldPrice == null || oldPrice.compareTo(saved.getPrecio()) != 0 || !oldUnit.equals(saved.getUnidadPrecio())) addHistory(saved, saved.getPrecio());
        return saved;
    }

    @Transactional
    public void delete(int id) {
        Product p = products.findById(id).orElseThrow(() -> new IllegalArgumentException("Producto no encontrado"));
        if ("SCRAPING".equals(p.getOrigen()))
            throw new IllegalArgumentException("Las ofertas obtenidas del supermercado no se eliminan manualmente.");
        products.delete(p);
    }

    @Transactional
    public UpsertResult upsertScraped(ScrapedOffer offer) {
        String key = ProductComparisonKey.fromName(offer.nombre());
        String unit = normalizeUnit(offer.unidadPrecio());
        Product p = products.findByClaveComparableAndTiendaIgnoreCaseAndUnidadPrecioIgnoreCase(
                        key, offer.tienda(), unit).stream().max(ProductService::compareUpdateDate)
                .orElseGet(() -> products.findByNombreIgnoreCaseAndTiendaIgnoreCaseAndUnidadPrecioIgnoreCase(
                        offer.nombre(), offer.tienda(), unit).stream().max(ProductService::compareUpdateDate)
                        .orElseGet(() -> products.findFirstByNombreIgnoreCaseAndTiendaIgnoreCase(
                                offer.nombre(), offer.tienda()).orElse(null)));
        boolean created = p == null;
        if (created) {
            p = new Product(offer.nombre(), offer.categoria(), offer.tienda(), offer.precio(), offer.imagen(), offer.url(), unit, key, "SCRAPING");
            p.setFechaActualizacion(LocalDateTime.now().withNano(0));
            p = products.saveAndFlush(p);
            addHistory(p, offer.precio());
            return new UpsertResult(true, true, true);
        }
        BigDecimal oldPrice = p.getPrecio();
        String oldUnit = normalizeUnit(p.getUnidadPrecio());
        boolean changed = oldPrice == null || oldPrice.compareTo(offer.precio()) != 0 || !oldUnit.equals(unit);
        boolean firstRealScrape = !"SCRAPING".equals(p.getOrigen());
        p.setNombre(offer.nombre());
        p.setClaveComparable(key);
        p.setCategoria(offer.categoria());
        p.setImagen(offer.imagen());
        p.setUrl(offer.url());
        p.setUnidadPrecio(unit);
        p.setOrigen("SCRAPING");
        p.setFechaActualizacion(LocalDateTime.now().withNano(0));
        p.setPrecio(offer.precio());
        p = products.saveAndFlush(p);
        List<PriceHistory> prior = history.findByProducto_IdOrderByRegistradoEnAsc(p.getId());
        LocalDateTime lastDate = prior.isEmpty() ? null : prior.get(prior.size() - 1).getRegistradoEn();
        boolean add = prior.isEmpty() || changed || firstRealScrape || lastDate == null || lastDate.toLocalDate().isBefore(LocalDate.now());
        if (add) addHistory(p, offer.precio());
        return new UpsertResult(false, changed, add);
    }

    private static int compareUpdateDate(Product left, Product right) {
        Comparator<Product> byUpdate = Comparator
                .comparing(Product::getFechaActualizacion, Comparator.nullsFirst(Comparator.naturalOrder()))
                .thenComparing(Product::getId, Comparator.nullsFirst(Comparator.naturalOrder()));
        return byUpdate.compare(left, right);
    }

    @Transactional
    public int updateImage(String key, String image) {
        List<Product> rows = products.findByClaveComparable(key);
        rows.forEach(p -> p.setImagen(image));
        products.saveAll(rows);
        return rows.size();
    }

    @Transactional
    public void initializeCatalog() {
        List<Product> legacy = new ArrayList<>();
        for (Product p : products.findAll()) {
            if (!TIENDAS.contains(p.getTienda())) continue;
            if (p.getOrigen() == null || !ORIGENES_VALIDOS.contains(p.getOrigen())) {
                legacy.add(p);
                continue;
            }
            boolean changed = false;
            String key = ProductComparisonKey.fromName(p.getNombre());
            if (!key.equals(p.getClaveComparable())) { p.setClaveComparable(key); changed = true; }
            if (p.getUnidadPrecio() == null || p.getUnidadPrecio().isBlank()) { p.setUnidadPrecio("UN"); changed = true; }
            if (changed) products.save(p);
        }
        if (!legacy.isEmpty()) products.deleteAll(legacy);

        for (Product p : products.findAll()) {
            if (TIENDAS.contains(p.getTienda()) && ORIGENES_VALIDOS.contains(p.getOrigen())
                    && history.findByProducto_IdOrderByRegistradoEnAsc(p.getId()).isEmpty()) addHistory(p, p.getPrecio());
        }
    }

    private boolean isCatalogRecord(Product p) {
        if (p == null || !TIENDAS.contains(p.getTienda()) || !ORIGENES_VALIDOS.contains(p.getOrigen())) return false;
        if (p.getPrecio() == null || p.getPrecio().signum() <= 0) return false;
        if (p.getImagen() == null || !p.getImagen().startsWith("https://")) return false;
        String image = p.getImagen().toLowerCase(Locale.ROOT);
        if (image.contains("placeholder") || image.contains("no-image") || image.contains("sin-imagen") || image.contains("unsplash")) return false;
        return isOfficialProductUrl(p.getUrl(), p.getTienda());
    }

    private void validateRealSource(Product p) {
        if (p == null || p.getImagen() == null || !p.getImagen().startsWith("https://"))
            throw new IllegalArgumentException("El producto debe tener una fotografía real en HTTPS");
        String image = p.getImagen().toLowerCase(Locale.ROOT);
        if (image.contains("placeholder") || image.contains("no-image") || image.contains("sin-imagen") || image.contains("unsplash"))
            throw new IllegalArgumentException("No se permiten imágenes de ejemplo o de relleno");
        if (!isOfficialProductUrl(p.getUrl(), p.getTienda()))
            throw new IllegalArgumentException("El enlace debe dirigir a la ficha de un producto de Plaza Vea, Tottus o Metro");
    }

    private boolean isOfficialProductUrl(String value, String store) {
        if (value == null || value.isBlank()) return false;
        try {
            URI uri = URI.create(value);
            String host = uri.getHost() == null ? "" : uri.getHost().toLowerCase(Locale.ROOT);
            String path = uri.getPath() == null ? "" : uri.getPath().toLowerCase(Locale.ROOT);
            if (!"https".equalsIgnoreCase(uri.getScheme())) return false;
            boolean officialHost = switch (store == null ? "" : store) {
                case "Plaza Vea" -> host.equals("plazavea.com.pe") || host.endsWith(".plazavea.com.pe");
                case "Tottus" -> host.equals("tottus.com.pe") || host.endsWith(".tottus.com.pe");
                case "Metro" -> host.equals("metro.pe") || host.endsWith(".metro.pe");
                default -> false;
            };
            if (!officialHost) return false;
            if ("Tottus".equals(store)) return path.contains("/articulo/") || path.contains("/product/");
            return path.endsWith("/p") || path.endsWith("/p/");
        } catch (Exception e) {
            return false;
        }
    }

    private void addHistory(Product p, BigDecimal price) {
        LocalDateTime date = LocalDateTime.now().withNano(0);
        List<PriceHistory> rows = history.findByProducto_IdOrderByRegistradoEnAsc(p.getId());
        if (!rows.isEmpty() && !date.isAfter(rows.get(rows.size() - 1).getRegistradoEn())) date = rows.get(rows.size() - 1).getRegistradoEn().plusSeconds(1);
        history.save(new PriceHistory(p, price, date));
    }

    private static String normalizeUnit(String unit) {
        if (unit == null || unit.isBlank()) return "UN";
        String value = unit.trim().toUpperCase();
        return value.equals("KG") || value.equals("KILO") || value.equals("KILOGRAMO") ? "KG" : "UN";
    }

    private record GroupKey(String key, String unit) {}
    public record UpsertResult(boolean created, boolean priceChanged, boolean historyAdded) {}
}
