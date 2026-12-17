package com.tigtech.misslaura.catalog.api;

import com.tigtech.misslaura.catalog.application.ServiceImportService;
import com.tigtech.misslaura.catalog.domain.ServiceImportPreview;
import com.tigtech.misslaura.catalog.domain.ServiceImportResult;
import com.tigtech.misslaura.catalog.domain.ServiceImportRow;
import com.tigtech.misslaura.shared.domain.ApplicationException;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/owner/services/import")
@Tag(name = "Owner: services import")
public class OwnerServiceImportController {

    private final ServiceImportService importer;

    public OwnerServiceImportController(ServiceImportService importer) {
        this.importer = importer;
    }

    public record ImportRowResponse(
            int rowNumber,
            boolean valid,
            List<String> errors,
            String name,
            String slug,
            String description,
            Integer durationMinutes,
            Integer priceCents,
            Integer depositCents,
            String currency,
            String color,
            Boolean active,
            Integer sortOrder
    ) {
        static ImportRowResponse from(ServiceImportRow r) {
            return new ImportRowResponse(r.rowNumber(), r.valid(), r.errors(), r.name(), r.slug(), r.description(), r.durationMinutes(),
                    r.priceCents(), r.depositCents(), r.currency(), r.color(), r.active(), r.sortOrder());
        }
    }

    public record ImportPreviewResponse(int totalRows, int validRows, int invalidRows, List<String> ignoredColumns, List<ImportRowResponse> rows) {
        static ImportPreviewResponse from(ServiceImportPreview p) {
            return new ImportPreviewResponse(p.rows().size(), (int) p.validCount(), (int) p.invalidCount(), p.ignoredColumns(),
                    p.rows().stream().map(ImportRowResponse::from).toList());
        }
    }

    public record CreatedRow(int rowNumber, UUID id, String name, String slug) {
    }

    public record ImportResultResponse(int createdCount, int skippedCount, List<String> ignoredColumns, List<CreatedRow> created,
                                       List<ImportRowResponse> skipped) {
        static ImportResultResponse from(ServiceImportResult r) {
            return new ImportResultResponse(r.created().size(), r.skipped().size(), r.ignoredColumns(),
                    r.created().stream().map(c -> new CreatedRow(c.rowNumber(), c.service().id(), c.service().name(), c.service().slug())).toList(),
                    r.skipped().stream().map(ImportRowResponse::from).toList());
        }
    }

    @PostMapping(value = "/preview", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(summary = "Check a spreadsheet without saving anything",
            description = "Upload a .csv or .xlsx as the multipart field 'file'. Every row is returned with its parsed values and its errors.")
    public ImportPreviewResponse preview(@RequestPart("file") MultipartFile file) {
        return ImportPreviewResponse.from(importer.preview(file.getOriginalFilename(), content(file)));
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(summary = "Import services from a spreadsheet",
            description = "Same upload as the preview. Valid rows are created; invalid rows (and slugs that already exist, "
                    + "or repeat in the file) are skipped and listed with the reason.")
    public ImportResultResponse importServices(@RequestPart("file") MultipartFile file) {
        return ImportResultResponse.from(importer.importServices(file.getOriginalFilename(), content(file)));
    }

    @GetMapping("/template")
    @Operation(summary = "Download the CSV template", description = "Semicolon-separated, UTF-8, with example rows in the seeded format.")
    public ResponseEntity<byte[]> template() {
        return ResponseEntity.ok()
                .contentType(new MediaType("text", "csv", StandardCharsets.UTF_8))
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename("modelo-servicos.csv").build().toString())
                .body(importer.template());
    }

    private static byte[] content(MultipartFile file) {
        if (file.isEmpty()) {
            throw ApplicationException.badRequest("O ficheiro está vazio.");
        }
        try {
            return file.getBytes();
        } catch (IOException e) {
            throw ApplicationException.badRequest("Não foi possível ler o ficheiro.");
        }
    }
}
