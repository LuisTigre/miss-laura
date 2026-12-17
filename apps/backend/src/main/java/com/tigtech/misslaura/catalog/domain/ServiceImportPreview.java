package com.tigtech.misslaura.catalog.domain;

import java.util.List;

/** What an uploaded spreadsheet would import: every row with its problems, and the columns that were not recognised. */
public record ServiceImportPreview(List<ServiceImportRow> rows, List<String> ignoredColumns) {

    public long validCount() {
        return rows.stream().filter(ServiceImportRow::valid).count();
    }

    public long invalidCount() {
        return rows.size() - validCount();
    }
}
