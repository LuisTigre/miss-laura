package com.tigtech.misslaura.booking.api;

import com.tigtech.misslaura.booking.application.ClientDirectoryService;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

import java.nio.charset.StandardCharsets;

final class CsvResponses {

    private static final String BOM = "\uFEFF";

    private CsvResponses() {
    }

    /** The file with a byte-order mark, so a spreadsheet opens names with accents correctly. */
    static ResponseEntity<byte[]> of(ClientDirectoryService.Export export) {
        return ResponseEntity.ok()
                .contentType(new MediaType("text", "csv", StandardCharsets.UTF_8))
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename(export.filename()).build().toString())
                .header(HttpHeaders.CACHE_CONTROL, "no-store")
                .body((BOM + export.csv()).getBytes(StandardCharsets.UTF_8));
    }
}
