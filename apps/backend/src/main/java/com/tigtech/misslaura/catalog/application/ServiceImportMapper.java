package com.tigtech.misslaura.catalog.application;

import com.tigtech.misslaura.catalog.domain.ServiceImportPreview;
import com.tigtech.misslaura.catalog.domain.ServiceImportRow;
import com.tigtech.misslaura.catalog.domain.SpreadsheetData;
import com.tigtech.misslaura.shared.domain.ApplicationException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Turns spreadsheet cells into service rows and says what is wrong with each one.
 * Columns (Portuguese names first, English and Polish aliases accepted): name, categoria, preco,
 * duracao_minutos, descricao, sinal, cor, ativo, ordem, and optionally slug and moeda.
 * The service rules (lengths, ranges, slug and color format) are the ones in {@link CatalogService};
 * the messages are in English; the panel shows them in the chosen language.
 */
final class ServiceImportMapper {

    static final String NAME = "name";
    static final String CATEGORIA = "categoria";
    static final String PRECO = "preco";
    static final String DURACAO = "duracao_minutos";
    static final String DESCRICAO = "descricao";
    static final String SINAL = "sinal";
    static final String COR = "cor";
    static final String ATIVO = "ativo";
    static final String ORDEM = "ordem";
    static final String SLUG = "slug";
    static final String MOEDA = "moeda";

    private static final Map<String, String> ALIASES = aliases();

    /** Style colours of the seeded catalogue, used when a row has no color of its own. */
    private static final Map<String, String> STYLE_COLORS = Map.of(
            "knotless", "#a8578f",
            "boho", "#d97706",
            "twist", "#0891b2",
            "cornrows", "#16a34a");

    private static final Set<String> YES = Set.of("sim", "s", "yes", "y", "true", "1", "ativo", "ativa", "tak", "x", "verdadeiro");
    private static final Set<String> NO = Set.of("nao", "n", "no", "false", "0", "inativo", "inativa", "nie", "falso");

    private static final Pattern PLAIN_NUMBER = Pattern.compile("^(\\d+)(?:[.,]0+)?$");
    private static final Pattern MINUTES = Pattern.compile("^(\\d+)\\s*(?:minutos?|mins?|minutes?|m)$");
    private static final Pattern HOURS = Pattern.compile("^(\\d+)\\s*(?:h|hr|hrs|horas?|hours?)(?:\\s*(\\d{1,2})\\s*(?:minutos?|mins?|m)?)?$");
    private static final Pattern DECIMAL_HOURS = Pattern.compile("^(\\d+[.,]\\d+)\\s*(?:h|hr|hrs|horas?|hours?)$");
    private static final Pattern CLOCK = Pattern.compile("^(\\d+):(\\d{2})$");

    private ServiceImportMapper() {
    }

    static ServiceImportPreview map(SpreadsheetData data, Set<String> existingSlugs) {
        Map<String, Integer> columns = new LinkedHashMap<>();
        List<String> ignored = new ArrayList<>();
        for (int i = 0; i < data.headers().size(); i++) {
            String raw = data.headers().get(i) == null ? "" : data.headers().get(i).strip();
            if (raw.isEmpty()) {
                continue;
            }
            String canonical = ALIASES.get(headerKey(raw));
            if (canonical == null || columns.containsKey(canonical)) {
                ignored.add(raw);
            } else {
                columns.put(canonical, i);
            }
        }
        List<String> missing = new ArrayList<>();
        if (!columns.containsKey(NAME)) {
            missing.add(NAME);
        }
        if (!columns.containsKey(DURACAO)) {
            missing.add(DURACAO);
        }
        if (!missing.isEmpty()) {
            throw ApplicationException.badRequest("The first row is missing required columns: " + String.join(", ", missing)
                    + ". Download the template to see the format.");
        }

        List<ServiceImportRow> rows = new ArrayList<>();
        Map<String, Integer> claimedSlugs = new HashMap<>();
        for (SpreadsheetData.Row row : data.rows()) {
            ServiceImportRow mapped = mapRow(row, columns, existingSlugs, claimedSlugs);
            if (mapped.valid()) {
                claimedSlugs.put(mapped.slug(), mapped.rowNumber());
            }
            rows.add(mapped);
        }
        return new ServiceImportPreview(List.copyOf(rows), List.copyOf(ignored));
    }

    private static ServiceImportRow mapRow(SpreadsheetData.Row row, Map<String, Integer> columns, Set<String> existingSlugs,
                                           Map<String, Integer> claimedSlugs) {
        List<String> errors = new ArrayList<>();

        String name = cell(row, columns, NAME);
        if (name.isEmpty()) {
            errors.add("Service name is required.");
        } else if (name.length() > 120) {
            errors.add("Name is longer than 120 characters.");
        }
        String categoria = cell(row, columns, CATEGORIA);

        Integer duration = null;
        String durationText = cell(row, columns, DURACAO);
        if (durationText.isEmpty()) {
            errors.add("Duration is required.");
        } else {
            duration = parseMinutes(durationText);
            if (duration == null) {
                errors.add("Duration is not valid: '" + durationText + "'. Use minutes, for example 90 or 1h30.");
            } else if (duration < 1 || duration > 24 * 60) {
                errors.add("Duration must be between 1 and 1440 minutes.");
                duration = null;
            }
        }

        Integer price = money(row, columns, PRECO, "Price", errors);
        Integer deposit = money(row, columns, SINAL, "Deposit", errors);
        if (price == null && cell(row, columns, PRECO).isEmpty()) {
            price = 0;
        }
        if (deposit == null && cell(row, columns, SINAL).isEmpty()) {
            deposit = 0;
        }
        if (price != null && deposit != null && deposit > price) {
            errors.add("The deposit cannot be higher than the price.");
        }

        String color = null;
        String colorText = cell(row, columns, COR);
        if (colorText.isEmpty()) {
            color = styleColor(categoria.isEmpty() ? styleOf(name) : categoria);
        } else if (colorText.matches("^#?[0-9a-fA-F]{6}$")) {
            color = (colorText.startsWith("#") ? colorText : "#" + colorText).toLowerCase(Locale.ROOT);
        } else {
            errors.add("Color is not valid: '" + colorText + "'. Use #RRGGBB, for example #a8578f.");
        }

        Boolean active = true;
        String activeText = cell(row, columns, ATIVO);
        if (!activeText.isEmpty()) {
            String key = fold(activeText);
            if (YES.contains(key)) {
                active = true;
            } else if (NO.contains(key)) {
                active = false;
            } else {
                active = null;
                errors.add("Active is not valid: '" + activeText + "'. Use yes or no.");
            }
        }

        Integer sortOrder = null;
        String orderText = cell(row, columns, ORDEM);
        if (!orderText.isEmpty()) {
            Matcher m = PLAIN_NUMBER.matcher(orderText);
            if (m.matches() && m.group(1).length() <= 9) {
                sortOrder = Integer.parseInt(m.group(1));
            } else {
                errors.add("Order is not valid: '" + orderText + "'. Use a whole number, for example 10.");
            }
        }

        String currency = "PLN";
        String currencyText = cell(row, columns, MOEDA);
        if (!currencyText.isEmpty()) {
            if (currencyText.matches("^[A-Za-z]{3}$")) {
                currency = currencyText.toUpperCase(Locale.ROOT);
            } else {
                errors.add("Currency is not valid: '" + currencyText + "'. Use a 3-letter code, for example PLN.");
            }
        }

        String slug = cell(row, columns, SLUG);
        if (slug.isEmpty()) {
            slug = null;
            if (!name.isEmpty()) {
                try {
                    slug = CatalogService.slugify(name);
                } catch (ApplicationException e) {
                    errors.add("Could not make a link name from the service name; fill in the slug column.");
                }
            }
        } else if (!CatalogService.SLUG.matcher(slug).matches() || slug.length() > 80) {
            errors.add("Slug is not valid: '" + slug + "'. Use lowercase letters, digits and hyphens (80 at most).");
            slug = null;
        }
        if (slug != null) {
            if (existingSlugs.contains(slug)) {
                errors.add("A service already uses the slug '" + slug + "'.");
            } else if (claimedSlugs.containsKey(slug)) {
                errors.add("Slug '" + slug + "' is repeated in the file (already used on row " + claimedSlugs.get(slug) + ").");
            }
        }

        return new ServiceImportRow(row.number(), name.isEmpty() ? null : name, slug, description(cell(row, columns, DESCRICAO), categoria, name),
                duration, price, deposit, currency, color, active, sortOrder, List.copyOf(errors));
    }

    /** The category is folded into the description (there is no category column), unless the name already starts with it. */
    static String description(String description, String categoria, String name) {
        String result = description == null ? "" : description.strip();
        if (!categoria.isEmpty() && !fold(name).startsWith(fold(categoria))) {
            String note = "Categoria: " + categoria + ".";
            result = result.isEmpty() ? note : result + " " + note;
        }
        return result.isEmpty() ? null : result;
    }

    private static Integer money(SpreadsheetData.Row row, Map<String, Integer> columns, String key, String label, List<String> errors) {
        String text = cell(row, columns, key);
        if (text.isEmpty()) {
            return null;
        }
        BigDecimal cents = parseCents(text);
        if (cents == null) {
            errors.add(label + " is not valid: '" + text + "'.");
            return null;
        }
        if (cents.signum() < 0) {
            errors.add(label + " cannot be negative.");
            return null;
        }
        if (cents.compareTo(BigDecimal.valueOf(Integer.MAX_VALUE)) > 0) {
            errors.add(label + " is too high.");
            return null;
        }
        return cents.intValueExact();
    }

    /** "450", "450,50", "450.50", "1.234,50", "450 zł", "PLN 450" -> cents. Null when it is not a number. */
    static BigDecimal parseCents(String raw) {
        String s = raw.replaceAll("[^0-9,.\\-]", "");
        if (!s.matches("-?[0-9][0-9,.]*")) {
            return null;
        }
        boolean negative = s.startsWith("-");
        if (negative) {
            s = s.substring(1);
        }
        int comma = s.lastIndexOf(',');
        int dot = s.lastIndexOf('.');
        if (comma >= 0 && dot >= 0) {
            char decimal = comma > dot ? ',' : '.';
            char thousands = decimal == ',' ? '.' : ',';
            s = s.replace(String.valueOf(thousands), "").replace(decimal, '.');
        } else if (comma >= 0 || dot >= 0) {
            char sep = comma >= 0 ? ',' : '.';
            int first = s.indexOf(sep);
            int last = s.lastIndexOf(sep);
            boolean groupedByThree = s.length() - last - 1 == 3 && !s.substring(0, first).equals("0");
            if (first != last || groupedByThree) {
                s = s.replace(String.valueOf(sep), "");
            } else {
                s = s.replace(sep, '.');
            }
        }
        try {
            BigDecimal value = new BigDecimal(s).movePointRight(2).setScale(0, RoundingMode.HALF_UP);
            return negative ? value.negate() : value;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /** "90", "90 min", "2h", "1h30", "1:30", "1,5h" -> minutes. Null when it is not a duration. */
    static Integer parseMinutes(String raw) {
        String s = fold(raw);
        Matcher m = PLAIN_NUMBER.matcher(s);
        if (m.matches()) {
            return toInt(m.group(1));
        }
        m = MINUTES.matcher(s);
        if (m.matches()) {
            return toInt(m.group(1));
        }
        m = HOURS.matcher(s);
        if (m.matches()) {
            Integer hours = toInt(m.group(1));
            Integer minutes = m.group(2) == null ? Integer.valueOf(0) : toInt(m.group(2));
            return hours == null || minutes == null || minutes > 59 ? null : hours * 60 + minutes;
        }
        m = CLOCK.matcher(s);
        if (m.matches()) {
            Integer hours = toInt(m.group(1));
            int minutes = Integer.parseInt(m.group(2));
            return hours == null || minutes > 59 ? null : hours * 60 + minutes;
        }
        m = DECIMAL_HOURS.matcher(s);
        if (m.matches()) {
            BigDecimal minutes = new BigDecimal(m.group(1).replace(',', '.')).multiply(BigDecimal.valueOf(60));
            return minutes.stripTrailingZeros().scale() <= 0 ? toInt(minutes.toBigInteger().toString()) : null;
        }
        return null;
    }

    private static Integer toInt(String digits) {
        return digits.length() > 6 ? null : Integer.valueOf(digits);
    }

    private static String styleOf(String name) {
        int dash = name.indexOf(" - ");
        return dash > 0 ? name.substring(0, dash) : name;
    }

    private static String styleColor(String style) {
        String first = fold(style).split("[^a-z0-9]+", 2)[0];
        for (Map.Entry<String, String> entry : STYLE_COLORS.entrySet()) {
            if (!first.isEmpty() && first.startsWith(entry.getKey())) {
                return entry.getValue();
            }
        }
        return CatalogService.DEFAULT_COLOR;
    }

    private static String cell(SpreadsheetData.Row row, Map<String, Integer> columns, String key) {
        Integer index = columns.get(key);
        return index == null ? "" : row.cell(index);
    }

    /** Lower case without accents: "Preço (PLN)" -> "preco (pln)". */
    private static String fold(String text) {
        String ascii = Normalizer.normalize(text.replace('ł', 'l').replace('Ł', 'L'), Normalizer.Form.NFD).replaceAll("\\p{M}", "");
        return ascii.toLowerCase(Locale.ROOT).strip();
    }

    private static String headerKey(String header) {
        String withoutNotes = header.replaceAll("\\(.*?\\)", " ");
        return fold(withoutNotes).replaceAll("[^a-z0-9]+", "_").replaceAll("^_+|_+$", "");
    }

    private static Map<String, String> aliases() {
        Map<String, String> map = new HashMap<>();
        alias(map, NAME, "name", "nome", "nazwa", "servico", "usluga");
        alias(map, CATEGORIA, "categoria", "category", "kategoria");
        alias(map, PRECO, "preco", "price", "cena", "valor");
        alias(map, DURACAO, "duracao_minutos", "duracao", "duracao_min", "minutos", "duration", "duration_minutes", "czas", "czas_trwania");
        alias(map, DESCRICAO, "descricao", "description", "opis");
        alias(map, SINAL, "sinal", "deposito", "deposit", "zaliczka");
        alias(map, COR, "cor", "color", "colour", "kolor");
        alias(map, ATIVO, "ativo", "active", "aktywna");
        alias(map, ORDEM, "ordem", "sort_order", "order", "kolejnosc");
        alias(map, SLUG, "slug");
        alias(map, MOEDA, "moeda", "currency", "waluta");
        return Map.copyOf(map);
    }

    private static void alias(Map<String, String> map, String canonical, String... names) {
        for (String name : names) {
            map.put(name, canonical);
        }
    }
}
