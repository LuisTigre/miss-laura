package com.tigtech.misslaura.catalog.domain;

import java.util.ArrayList;
import java.util.List;

/**
 * One spreadsheet row read as a service. Fields are null when the cell was missing or unreadable;
 * {@code errors} (Portuguese, shown in the import screen) is empty for a row that can be imported.
 */
public record ServiceImportRow(
        int rowNumber,
        String name,
        String slug,
        String description,
        Integer durationMinutes,
        Integer priceCents,
        Integer depositCents,
        String currency,
        String color,
        Boolean active,
        Integer sortOrder,
        List<String> errors
) {

    public boolean valid() {
        return errors.isEmpty();
    }

    public ServiceImportRow withError(String error) {
        List<String> all = new ArrayList<>(errors);
        all.add(error);
        return new ServiceImportRow(rowNumber, name, slug, description, durationMinutes, priceCents, depositCents,
                currency, color, active, sortOrder, List.copyOf(all));
    }
}
