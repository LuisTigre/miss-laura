package com.tigtech.misslaura.catalog.application;

import com.tigtech.misslaura.catalog.domain.ServiceImportPreview;
import com.tigtech.misslaura.catalog.domain.ServiceImportResult;
import com.tigtech.misslaura.catalog.domain.ServiceImportRow;
import com.tigtech.misslaura.catalog.domain.ServiceView;
import com.tigtech.misslaura.catalog.infrastructure.SpreadsheetReader;
import com.tigtech.misslaura.shared.domain.ApplicationException;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * Imports services from an uploaded spreadsheet. Rows go through {@link CatalogService#create}, so they follow
 * the same rules as a service added by hand. Invalid rows are skipped and reported; the rest are created, each
 * in its own transaction, so one failure never undoes the others.
 */
@Service
public class ServiceImportService {

    /** Semicolons and a byte order mark, so Excel opens the accents and columns correctly. */
    private static final String TEMPLATE = "\uFEFF"
            + "name;categoria;preco;duracao_minutos;descricao;sinal;cor;ativo;ordem\r\n"
            + "\"Knotless - Medium, Small\";Knotless;450;240;\"Synthetic hair extensions (curly and regular) included. Length: Medium. Size: Small.\";100;#a8578f;sim;10\r\n"
            + "\"Boho - Long, Medium\";Boho;600;300;\"Synthetic hair extensions (curly and regular) included. Length: Long. Size: Medium.\";150;#d97706;sim;20\r\n"
            + "\"Twist - Short, Small\";Twist;350;180;\"Synthetic hair extensions (curly and regular) included. Length: Short. Size: Small.\";100;#0891b2;sim;30\r\n"
            + "\"Cornrows - Medium, Large\";Cornrows;250;120;\"Synthetic hair extensions (curly and regular) included. Length: Medium. Size: Large.\";0;#16a34a;sim;40\r\n";

    private final CatalogService catalog;
    private final SpreadsheetReader reader;

    public ServiceImportService(CatalogService catalog, SpreadsheetReader reader) {
        this.catalog = catalog;
        this.reader = reader;
    }

    public ServiceImportPreview preview(String filename, byte[] content) {
        return ServiceImportMapper.map(reader.read(filename, content), catalog.allSlugs());
    }

    public ServiceImportResult importServices(String filename, byte[] content) {
        ServiceImportPreview preview = preview(filename, content);
        List<ServiceImportRow> rows = placeBlankOrders(preview.rows());
        List<ServiceImportResult.Created> created = new ArrayList<>();
        List<ServiceImportRow> skipped = new ArrayList<>();
        for (ServiceImportRow row : rows) {
            if (!row.valid()) {
                skipped.add(row);
                continue;
            }
            try {
                ServiceView service = catalog.create(new ServiceCommand(row.name(), row.slug(), row.description(), row.durationMinutes(),
                        row.priceCents(), row.depositCents(), row.currency(), row.color(), row.active()), row.sortOrder());
                created.add(new ServiceImportResult.Created(row.rowNumber(), service));
            } catch (ApplicationException e) {
                skipped.add(row.withError(e.getMessage()));
            }
        }
        return new ServiceImportResult(List.copyOf(created), List.copyOf(skipped), preview.ignoredColumns());
    }

    /**
     * A blank ordem goes after every service already in the catalog and after every explicit order in this file,
     * so "empty = end of the list" stays true even when a later row sets a higher order.
     */
    private List<ServiceImportRow> placeBlankOrders(List<ServiceImportRow> rows) {
        int floor = catalog.maxSortOrder();
        for (ServiceImportRow row : rows) {
            if (row.valid() && row.sortOrder() != null) {
                floor = Math.max(floor, row.sortOrder());
            }
        }
        int next = floor;
        List<ServiceImportRow> placed = new ArrayList<>();
        for (ServiceImportRow row : rows) {
            if (row.valid() && row.sortOrder() == null) {
                next++;
                placed.add(row.withSortOrder(next));
            } else {
                placed.add(row);
            }
        }
        return placed;
    }

    public byte[] template() {
        return TEMPLATE.getBytes(StandardCharsets.UTF_8);
    }
}
