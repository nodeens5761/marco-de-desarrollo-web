package pe.agromarketperu.model;

import java.math.BigDecimal;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Construye una clave estable para reconocer el mismo producto aunque cada
 * supermercado ordene las palabras o describa el envase de forma diferente.
 * Conserva marca, variante, cantidad y numero de unidades para evitar comparar
 * presentaciones que no son equivalentes.
 */
public final class ProductComparisonKey {
    private static final Map<String, String> NAMES = Map.ofEntries(
        Map.entry("arroz-costeno-5kg", "Arroz Costeño 5 kg"),
        Map.entry("arroz-superior-costeno-5kg", "Arroz Superior Costeño 5 kg"),
        Map.entry("arroz-costeno-anejo-5kg", "Arroz Costeño Extra Añejo 5 kg"),
        Map.entry("aceite-primor-900ml", "Aceite Primor 900 ml"),
        Map.entry("aceite-primor-1800ml", "Aceite Primor 1.8 L"),
        Map.entry("aceite-primor-1000ml", "Aceite Primor 1 L"),
        Map.entry("aceite-primor-premium-900ml", "Aceite Primor Premium 900 ml"),
        Map.entry("aceite-primor-premium-1000ml", "Aceite Primor Premium 1 L"),
        Map.entry("aceite-primor-premium-1800ml", "Aceite Primor Premium 1.8 L"),
        Map.entry("leche-gloria-sixpack-390g", "Leche Gloria evaporada sixpack 390 g"),
        Map.entry("leche-gloria-sixpack-170g", "Leche Gloria sixpack 170 g"),
        Map.entry("leche-gloria-light-sixpack-390g", "Leche Gloria light sixpack 390 g"),
        Map.entry("leche-gloria-light-sixpack-170g", "Leche Gloria light sixpack 170 g"),
        Map.entry("leche-gloria-zero-lacto-sixpack-390g", "Leche Gloria zero lacto sixpack 390 g"),
        Map.entry("leche-gloria-zero-lacto-sixpack-170g", "Leche Gloria zero lacto sixpack 170 g"),
        Map.entry("leche-gloria-slim-triple-zero-pack3-946ml", "Leche Gloria Slim Triple Zero pack de 3 x 946 ml"),
        Map.entry("leche-gloria-ninos-sixpack-390g", "Leche Gloria niños sixpack 390 g"),
        Map.entry("leche-gloria-ninos-sixpack-170g", "Leche Gloria niños sixpack 170 g"),
        Map.entry("leche-gloria-quinua-sixpack-390g", "Leche Gloria con quinua sixpack 390 g"),
        Map.entry("leche-gloria-reconstituida-sixpack-390g", "Leche Gloria reconstituida sixpack 390 g"),
        Map.entry("leche-gloria-pack3-946ml", "Leche Gloria entera pack de 3 x 946 ml"),
        Map.entry("leche-gloria-light-pack3-946ml", "Leche Gloria light pack de 3 x 946 ml"),
        Map.entry("leche-gloria-zero-lacto-pack3-946ml", "Leche Gloria zero lacto pack de 3 x 946 ml"),
        Map.entry("leche-gloria-ninos-pack3-946ml", "Leche Gloria niños pack de 3 x 946 ml"),
        Map.entry("azucar-rubia-1kg", "Azúcar rubia 1 kg"),
        Map.entry("fideos-spaghetti-500g", "Fideos spaghetti 500 g"),
        Map.entry("lenteja-500g", "Lentejas 500 g"),
        Map.entry("atun-aceite-170g", "Atún en aceite 170 g"),
        Map.entry("papa-blanca-1kg", "Papa blanca 1 kg"),
        Map.entry("platano-seda-1kg", "Plátano de seda 1 kg"),
        Map.entry("huevos-15", "Huevos, paquete de 15"));

    private static final Pattern MEASURE = Pattern.compile(
            "(?i)(?<![a-z0-9])([0-9]+(?:[.,][0-9]+)?)\\s*(kilogramos?|kgs?|kg|gramos?|grs?|gr|g|mililitros?|ml|litros?|lts?|lt|l)(?![a-z])");
    private static final Pattern SIX_PACK = Pattern.compile("(?i)\\bsix[\\s-]?pack\\b");
    private static final Pattern PACK_COUNT = Pattern.compile("(?i)\\b(?:pack|tripack|multipack)\\s*(?:de|x|por)?\\s*(\\d+)\\b|\\b(\\d+)\\s*(?:pk|packs?)\\b");
    private static final Pattern MULTIPLIER_COUNT = Pattern.compile("(?i)\\b(\\d+)\\s*[x×]\\s*(?=[0-9]+(?:[.,][0-9]+)?\\s*(?:kg|kgs?|g|gr|grs?|ml|l|lt|lts?)\\b)");
    private static final Pattern UNIT_COUNT = Pattern.compile("(?i)\\b(\\d+)\\s*(?:und|uds?|unid(?:ad(?:es)?)?|piezas)\\b");

    private static final Set<String> STOP_WORDS = Set.of(
            "de", "del", "la", "las", "el", "los", "en", "con", "para", "por", "y", "x",
            "sabor", "contenido", "neto", "aprox", "aproximado", "presentacion", "unidad",
            "unidades", "und", "uds", "unid", "botella", "botellon", "botellita", "lata",
            "bolsa", "bolsas", "caja", "cajas", "empaque", "empaques", "envase", "envases",
            "botellas", "latas", "paquete", "paquetes", "pote", "potes", "frasco", "frascos",
            "doypack", "galonera", "sixpack", "multipack", "pack", "pk", "litro", "litros", "kilo", "kilos",
            "kilogramo", "kilogramos", "gramo", "gramos", "mililitro", "mililitros");

    private ProductComparisonKey() {}

    public static String fromName(String name) {
        String s = normalize(name);
        if (s.isBlank()) return "producto-sin-nombre";

        // Reglas explícitas para productos que aparecen con variaciones frecuentes en tiendas.
        if (s.contains("arroz") && s.contains("costeno") && s.contains("superior") && hasMeasure(s, "5kg")) return "arroz-superior-costeno-5kg";
        if (s.contains("arroz") && s.contains("costeno") && s.contains("anejo") && hasMeasure(s, "5kg")) return "arroz-costeno-anejo-5kg";
        if (s.contains("arroz") && s.contains("costeno") && !s.contains("superior") && !s.contains("anejo") && hasMeasure(s, "5kg")) return "arroz-costeno-5kg";

        if (s.contains("aceite") && s.contains("primor")) {
            boolean premium = s.contains("premium");
            String size = measureSuffix(s);
            if (size.contains("1800ml")) return premium ? "aceite-primor-premium-1800ml" : "aceite-primor-1800ml";
            if (size.contains("900ml")) return premium ? "aceite-primor-premium-900ml" : "aceite-primor-900ml";
            if (size.contains("1000ml")) return premium ? "aceite-primor-premium-1000ml" : "aceite-primor-1000ml";
        }

        if (s.contains("gloria") && (s.contains("leche") || (s.contains("uht") && !s.contains("queso") && !s.contains("yogurt")))) {
            boolean sixpack = SIX_PACK.matcher(s).find() || packCount(s) == 6;
            boolean ninos = s.contains("ninos");
            boolean zeroLacto = s.contains("zero lacto") || s.contains("sin lactosa");
            boolean light = s.contains("light");
            boolean slimTripleZero = s.contains("slim triple zero");
            boolean quinua = s.contains("quinua") || s.contains("kiwicha") || s.contains("cani hua") || s.contains("canihua");
            boolean reconstituida = s.contains("reconstituida");
            String size = measureSuffix(s);
            if (sixpack) {
                boolean g170 = size.contains("170g");
                boolean g390 = size.contains("390g");
                if (ninos) return g170 ? "leche-gloria-ninos-sixpack-170g" : g390 ? "leche-gloria-ninos-sixpack-390g" : "leche-gloria-ninos-sixpack";
                if (zeroLacto) return g170 ? "leche-gloria-zero-lacto-sixpack-170g" : g390 ? "leche-gloria-zero-lacto-sixpack-390g" : "leche-gloria-zero-lacto-sixpack";
                if (light) return g170 ? "leche-gloria-light-sixpack-170g" : g390 ? "leche-gloria-light-sixpack-390g" : "leche-gloria-light-sixpack";
                if (quinua) return "leche-gloria-quinua-sixpack-390g";
                if (reconstituida) return "leche-gloria-reconstituida-sixpack-390g";
                if (g170) return "leche-gloria-sixpack-170g";
                if (g390) return "leche-gloria-sixpack-390g";
                return "leche-gloria-sixpack";
            }
            if ((packCount(s) == 3 || s.contains("tripack") || s.contains("3 cajas")) && size.contains("946ml")) {
                if (slimTripleZero) return "leche-gloria-slim-triple-zero-pack3-946ml";
                if (ninos) return "leche-gloria-ninos-pack3-946ml";
                if (zeroLacto) return "leche-gloria-zero-lacto-pack3-946ml";
                if (light) return "leche-gloria-light-pack3-946ml";
                return "leche-gloria-pack3-946ml";
            }
            if (s.contains("uht") && s.contains("entera")) {
                int count = packCount(s);
                return "leche-gloria-uht-entera-" + (size.isBlank() ? "sin-tamano" : size)
                        + (count > 1 ? "-pack" + count : "");
            }
        }

        if (s.contains("azucar") && s.contains("rubia") && hasMeasure(s, "1kg")) return "azucar-rubia-1kg";
        if ((s.contains("spaghetti") || s.contains("espagueti") || s.contains("spaguetti")) && hasMeasure(s, "500g")) return "fideos-spaghetti-500g";
        if (s.contains("lenteja") && hasMeasure(s, "500g")) return "lenteja-500g";
        if (s.contains("atun") && hasMeasure(s, "170g") && s.contains("aceite")) return "atun-aceite-170g";
        if (s.contains("papa") && hasMeasure(s, "1kg")) return "papa-blanca-1kg";
        if (s.contains("platano") && hasMeasure(s, "1kg") && (s.contains("seda") || !s.contains("bellaco"))) return "platano-seda-1kg";
        if (s.contains("huevo") && (s.matches(".*\\b15\\b.*") || s.contains("quincena"))) return "huevos-15";

        return genericKey(s);
    }

    private static String genericKey(String source) {
        String text = source;
        text = text.replace("cocacola", "coca cola").replace("coca-cola", "coca cola");
        text = text.replace("spaguetti", "spaghetti").replace("espagueti", "spaghetti");
        text = text.replaceAll("\\byogur(?:t|es)?s?\\b", "yogurt");
        text = text.replace("sin lactosa", "zero lacto");

        String pack = packCount(text) > 1 ? "pack" + packCount(text) : "";
        if (SIX_PACK.matcher(text).find()) pack = "pack6";
        Matcher unitCount = UNIT_COUNT.matcher(text);
        List<String> counts = new ArrayList<>();
        while (unitCount.find()) {
            int count = Integer.parseInt(unitCount.group(1));
            if (count > 1 && count != packCount(text)) counts.add("unidades" + count);
        }
        String countSuffix = counts.isEmpty() ? "" : String.join("-", counts);

        List<String> measures = extractMeasures(text);
        String withoutMeasures = MEASURE.matcher(text).replaceAll(" ");
        withoutMeasures = SIX_PACK.matcher(withoutMeasures).replaceAll(" ");
        withoutMeasures = PACK_COUNT.matcher(withoutMeasures).replaceAll(" ");
        withoutMeasures = MULTIPLIER_COUNT.matcher(withoutMeasures).replaceAll(" ");
        withoutMeasures = UNIT_COUNT.matcher(withoutMeasures).replaceAll(" ");
        withoutMeasures = withoutMeasures.replaceAll("(?i)\\b(?:pack|tripack|multipack|sixpack|pk)\\b", " ");

        // "Coca Cola original" y "Coca Cola" son la misma versión regular.
        if (withoutMeasures.contains("coca cola") || withoutMeasures.contains("inca kola")) {
            withoutMeasures = withoutMeasures.replaceAll("\\b(original|gaseosa|gaseosas|bebida|bebidas)\\b", " ");
            withoutMeasures = withoutMeasures.replaceAll("\\boriginal\\b", " ");
            boolean zero = withoutMeasures.contains("zero") || withoutMeasures.contains("sin azucar");
            if (zero) {
                withoutMeasures = withoutMeasures.replaceAll("\\bsin azucar\\b", " ");
                withoutMeasures = withoutMeasures.replaceAll("\\bazucar\\b", " ");
                if (!withoutMeasures.matches(".*\\bzero\\b.*")) withoutMeasures += " zero";
            }
        }

        TreeSet<String> tokens = new TreeSet<>();
        for (String raw : withoutMeasures.split("\\s+")) {
            String token = canonicalToken(raw.trim());
            if (token.isBlank() || STOP_WORDS.contains(token) || token.matches("\\d+")) continue;
            tokens.add(token);
        }

        List<String> parts = new ArrayList<>(tokens);
        Collections.sort(measures);
        parts.addAll(measures);
        if (!pack.isBlank()) parts.add(pack);
        if (!countSuffix.isBlank()) parts.add(countSuffix);
        if (parts.isEmpty()) return source.replaceAll("[^a-z0-9]+", "-").replaceAll("^-|-$", "");
        return String.join("-", parts).replaceAll("[^a-z0-9-]", "").replaceAll("-+", "-");
    }

    private static String canonicalToken(String token) {
        return switch (token) {
            case "aceites" -> "aceite";
            case "leches" -> "leche";
            case "huevos" -> "huevo";
            case "fideos" -> "fideo";
            case "gaseosas" -> "gaseosa";
            case "bebidas" -> "bebida";
            case "detergentes" -> "detergente";
            case "galletas" -> "galleta";
            case "quesos" -> "queso";
            case "papas" -> "papa";
            case "tomates" -> "tomate";
            case "cebollas" -> "cebolla";
            case "manzanas" -> "manzana";
            case "naranjas" -> "naranja";
            case "limones" -> "limon";
            case "zanahorias" -> "zanahoria";
            case "platanos" -> "platano";
            case "fresas" -> "fresa";
            case "verduras" -> "verdura";
            case "frutas" -> "fruta";
            default -> token;
        };
    }

    private static List<String> extractMeasures(String value) {
        List<String> result = new ArrayList<>();
        Matcher matcher = MEASURE.matcher(value);
        while (matcher.find()) {
            BigDecimal amount;
            try {
                amount = new BigDecimal(matcher.group(1).replace(',', '.'));
            } catch (NumberFormatException e) {
                continue;
            }
            String unit = matcher.group(2).toLowerCase(Locale.ROOT);
            if (unit.startsWith("kg") || unit.startsWith("kilo")) {
                amount = amount.multiply(new BigDecimal("1000"));
                result.add("medida" + amount.stripTrailingZeros().toPlainString() + "g");
            } else if (unit.equals("g") || unit.equals("gr") || unit.equals("grs") || unit.startsWith("gram")) {
                result.add("medida" + amount.stripTrailingZeros().toPlainString() + "g");
            } else if (unit.equals("ml") || unit.startsWith("mililit")) {
                result.add("medida" + amount.stripTrailingZeros().toPlainString() + "ml");
            } else {
                amount = amount.multiply(new BigDecimal("1000"));
                result.add("medida" + amount.stripTrailingZeros().toPlainString() + "ml");
            }
        }
        return result;
    }

    private static String measureSuffix(String value) {
        return String.join("", extractMeasures(value));
    }

    private static boolean hasMeasure(String value, String measure) {
        Matcher matcher = Pattern.compile("(?i)^([0-9]+(?:[.,][0-9]+)?)(kg|g|ml|l)$").matcher(measure.replaceAll("\\s+", ""));
        if (!matcher.matches()) return false;
        BigDecimal amount;
        try { amount = new BigDecimal(matcher.group(1).replace(',', '.')); }
        catch (NumberFormatException e) { return false; }
        String unit = matcher.group(2).toLowerCase(Locale.ROOT);
        if (unit.equals("kg")) { amount = amount.multiply(new BigDecimal("1000")); unit = "g"; }
        else if (unit.equals("l")) { amount = amount.multiply(new BigDecimal("1000")); unit = "ml"; }
        String wanted = "medida" + amount.stripTrailingZeros().toPlainString() + unit;
        return extractMeasures(value).contains(wanted);
    }

    private static int packCount(String value) {
        if (SIX_PACK.matcher(value).find()) return 6;
        Matcher pack = PACK_COUNT.matcher(value);
        if (pack.find()) {
            String count = pack.group(1) != null ? pack.group(1) : pack.group(2);
            try { return Integer.parseInt(count); } catch (NumberFormatException ignored) { return 0; }
        }
        Matcher multiplier = MULTIPLIER_COUNT.matcher(value);
        if (multiplier.find()) {
            try { return Integer.parseInt(multiplier.group(1)); } catch (NumberFormatException ignored) { return 0; }
        }
        Matcher units = UNIT_COUNT.matcher(value);
        if (units.find()) {
            try { return Integer.parseInt(units.group(1)); } catch (NumberFormatException ignored) { return 0; }
        }
        return 0;
    }

    public static String displayName(String key, String fallback) {
        return NAMES.getOrDefault(key, fallback);
    }

    public static String normalize(String value) {
        String s = value == null ? "" : value.toLowerCase(Locale.ROOT);
        s = Normalizer.normalize(s, Normalizer.Form.NFD).replaceAll("\\p{M}", "");
        s = s.replaceAll("(?i)\\b(kilos?|kgs?)\\b", "kg").replaceAll("(?i)\\b(mililitros?)\\b", "ml");
        s = s.replaceAll("(?i)(\\d)\\s+(kg|ml|g|l)\\b", "$1$2");
        return s.replaceAll("[^a-z0-9., ]", " ").replaceAll("\\s+", " ").trim();
    }
}
