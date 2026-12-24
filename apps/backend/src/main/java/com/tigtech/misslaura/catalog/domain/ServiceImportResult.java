package com.tigtech.misslaura.catalog.domain;

import java.util.List;

/** The outcome of an import: the services that were created and the rows that were skipped, with the reason. */
public record ServiceImportResult(List<Created> created, List<ServiceImportRow> skipped, List<String> ignoredColumns) {

    public record Created(int rowNumber, ServiceView service) {
    }
}
