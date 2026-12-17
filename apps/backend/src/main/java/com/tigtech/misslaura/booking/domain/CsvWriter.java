package com.tigtech.misslaura.booking.domain;

import java.util.List;
import java.util.regex.Pattern;

/** Writes CSV that opens safely in a spreadsheet: quoted where needed, and no cell that a spreadsheet would run as a formula. */
public final class CsvWriter {

    private static final Pattern PHONE_LIKE = Pattern.compile("^[+-]?[0-9][0-9 ()-]*$");

    private final StringBuilder out = new StringBuilder();

    public CsvWriter row(List<String> cells) {
        for (int i = 0; i < cells.size(); i++) {
            if (i > 0) {
                out.append(',');
            }
            out.append(cell(cells.get(i)));
        }
        out.append("\r\n");
        return this;
    }

    @Override
    public String toString() {
        return out.toString();
    }

    static String cell(String raw) {
        if (raw == null || raw.isEmpty()) {
            return "";
        }
        String value = looksLikeFormula(raw) ? "'" + raw : raw;
        boolean quote = value.indexOf(',') >= 0 || value.indexOf('"') >= 0 || value.indexOf('\n') >= 0 || value.indexOf('\r') >= 0;
        return quote ? '"' + value.replace("\"", "\"\"") + '"' : value;
    }

    /** A phone number such as +48 600 100 200 starts like a formula but is plain data, so it is left alone. */
    private static boolean looksLikeFormula(String value) {
        char first = value.charAt(0);
        if (first == '=' || first == '@' || first == '\t' || first == '\r') {
            return true;
        }
        return (first == '+' || first == '-') && !PHONE_LIKE.matcher(value).matches();
    }
}
