package com.tigtech.misslaura.catalog.application;

import com.tigtech.misslaura.catalog.domain.ServiceImportPreview;
import com.tigtech.misslaura.catalog.domain.ServiceImportRow;
import com.tigtech.misslaura.catalog.domain.SpreadsheetData;
import com.tigtech.misslaura.shared.domain.ApplicationException;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ServiceImportMapperTest {

    private static final List<String> HEADERS = List.of("name", "categoria", "preco", "duracao_minutos", "descricao", "sinal", "cor", "ativo", "ordem");

    private static SpreadsheetData sheet(List<String> headers, List<String>... rows) {
        List<SpreadsheetData.Row> data = new ArrayList<>();
        for (int i = 0; i < rows.length; i++) {
            data.add(new SpreadsheetData.Row(i + 2, rows[i]));
        }
        return new SpreadsheetData(headers, data);
    }

    @SafeVarargs
    private static ServiceImportPreview map(Set<String> existing, List<String>... rows) {
        return ServiceImportMapper.map(sheet(HEADERS, rows), existing);
    }

    @Test
    void aSeededStyleRowMapsToTheServiceFields() {
        ServiceImportRow row = map(Set.of(), List.of("Knotless - Medium, Small", "Knotless", "450", "240",
                "Synthetic hair extensions (curly and regular) included. Length: Medium. Size: Small.", "100", "#a8578f", "sim", "10")).rows().get(0);

        assertThat(row.valid()).isTrue();
        assertThat(row.rowNumber()).isEqualTo(2);
        assertThat(row.name()).isEqualTo("Knotless - Medium, Small");
        assertThat(row.slug()).isEqualTo("knotless-medium-small");
        assertThat(row.priceCents()).isEqualTo(45000);
        assertThat(row.depositCents()).isEqualTo(10000);
        assertThat(row.durationMinutes()).isEqualTo(240);
        assertThat(row.color()).isEqualTo("#a8578f");
        assertThat(row.currency()).isEqualTo("PLN");
        assertThat(row.active()).isTrue();
        assertThat(row.sortOrder()).isEqualTo(10);
        assertThat(row.description()).isEqualTo("Synthetic hair extensions (curly and regular) included. Length: Medium. Size: Small.");
    }

    @Test
    void optionalCellsGetTheServiceDefaults() {
        ServiceImportRow row = map(Set.of(), List.of("Plain", "", "", "60", "", "", "", "", "")).rows().get(0);

        assertThat(row.valid()).isTrue();
        assertThat(row.priceCents()).isZero();
        assertThat(row.depositCents()).isZero();
        assertThat(row.color()).isEqualTo("#c2410c");
        assertThat(row.active()).isTrue();
        assertThat(row.sortOrder()).isNull();
        assertThat(row.description()).isNull();
    }

    @Test
    void theCategoryIsFoldedIntoTheDescriptionUnlessTheNameStartsWithIt() {
        assertThat(ServiceImportMapper.description("Long hair.", "Extras", "Scalp massage")).isEqualTo("Long hair. Categoria: Extras.");
        assertThat(ServiceImportMapper.description("", "Extras", "Scalp massage")).isEqualTo("Categoria: Extras.");
        assertThat(ServiceImportMapper.description("Long hair.", "Knotless", "Knotless - Long, Small")).isEqualTo("Long hair.");
        assertThat(ServiceImportMapper.description("", "", "X")).isNull();
    }

    @Test
    void theColorComesFromTheStyleWhenTheCellIsEmpty() {
        var preview = map(Set.of(),
                List.of("Boho - Long, Small", "", "100", "60", "", "", "", "", ""),
                List.of("Plait", "Twists", "100", "60", "", "", "", "", ""),
                List.of("Other", "Unknown", "100", "60", "", "", "A1B2C3", "", ""));

        assertThat(preview.rows()).extracting(ServiceImportRow::color).containsExactly("#d97706", "#0891b2", "#a1b2c3");
    }

    @Test
    void invalidRowsListTheirProblems() {
        var preview = map(Set.of(),
                List.of("", "", "abc", "0", "", "", "red", "talvez", "x"),
                List.of("Ok", "", "100", "60", "", "200", "", "", ""));

        assertThat(preview.invalidCount()).isEqualTo(2);
        assertThat(preview.rows().get(0).errors()).anyMatch(e -> e.startsWith("Service name is required"))
                .anyMatch(e -> e.startsWith("Price is not valid"))
                .anyMatch(e -> e.startsWith("Duration must be between"))
                .anyMatch(e -> e.startsWith("Color is not valid"))
                .anyMatch(e -> e.startsWith("Active is not valid"))
                .anyMatch(e -> e.startsWith("Order is not valid"));
        assertThat(preview.rows().get(1).errors()).containsExactly("The deposit cannot be higher than the price.");
    }

    @Test
    void slugsThatExistOrRepeatInTheFileAreReported() {
        var preview = map(Set.of("taken"),
                List.of("Taken", "", "10", "30", "", "", "", "", ""),
                List.of("Fresh", "", "10", "30", "", "", "", "", ""),
                List.of("fresh", "", "10", "30", "", "", "", "", ""));

        assertThat(preview.rows().get(0).errors()).containsExactly("A service already uses the slug 'taken'.");
        assertThat(preview.rows().get(1).valid()).isTrue();
        assertThat(preview.rows().get(2).errors()).containsExactly("Slug 'fresh' is repeated in the file (already used on row 3).");
    }

    @Test
    void headersAreMatchedLooselyAndUnknownColumnsAreReported() {
        var data = sheet(List.of("Nome", "Duração (min)", "Preço (PLN)", "Depósito", "Observações"), List.of("Corte", "1h30", "1.234,50 zł", "100", "x"));
        var preview = ServiceImportMapper.map(data, Set.of());

        assertThat(preview.ignoredColumns()).containsExactly("Observações");
        ServiceImportRow row = preview.rows().get(0);
        assertThat(row.durationMinutes()).isEqualTo(90);
        assertThat(row.priceCents()).isEqualTo(123450);
        assertThat(row.depositCents()).isEqualTo(10000);
    }

    @Test
    void missingRequiredColumnsStopTheWholeFile() {
        assertThatThrownBy(() -> ServiceImportMapper.map(sheet(List.of("name", "preco")), Set.of()))
                .isInstanceOf(ApplicationException.class).hasMessageContaining("duracao_minutos");
    }

    @Test
    void parsesMoneyInCommonSpreadsheetFormats() {
        assertThat(ServiceImportMapper.parseCents("450")).isEqualByComparingTo(BigDecimal.valueOf(45000));
        assertThat(ServiceImportMapper.parseCents("450,50")).isEqualByComparingTo(BigDecimal.valueOf(45050));
        assertThat(ServiceImportMapper.parseCents("450.5")).isEqualByComparingTo(BigDecimal.valueOf(45050));
        assertThat(ServiceImportMapper.parseCents("1 234,50 zł")).isEqualByComparingTo(BigDecimal.valueOf(123450));
        assertThat(ServiceImportMapper.parseCents("1.234,50")).isEqualByComparingTo(BigDecimal.valueOf(123450));
        assertThat(ServiceImportMapper.parseCents("1,234.50")).isEqualByComparingTo(BigDecimal.valueOf(123450));
        assertThat(ServiceImportMapper.parseCents("1.500")).isEqualByComparingTo(BigDecimal.valueOf(150000));
        assertThat(ServiceImportMapper.parseCents("-5")).isEqualByComparingTo(BigDecimal.valueOf(-500));
        assertThat(ServiceImportMapper.parseCents("abc")).isNull();
        assertThat(ServiceImportMapper.parseCents("")).isNull();
    }

    @Test
    void parsesDurations() {
        assertThat(ServiceImportMapper.parseMinutes("90")).isEqualTo(90);
        assertThat(ServiceImportMapper.parseMinutes("90.0")).isEqualTo(90);
        assertThat(ServiceImportMapper.parseMinutes("90 min")).isEqualTo(90);
        assertThat(ServiceImportMapper.parseMinutes("2h")).isEqualTo(120);
        assertThat(ServiceImportMapper.parseMinutes("1h30")).isEqualTo(90);
        assertThat(ServiceImportMapper.parseMinutes("1 h 30 min")).isEqualTo(90);
        assertThat(ServiceImportMapper.parseMinutes("1:30")).isEqualTo(90);
        assertThat(ServiceImportMapper.parseMinutes("1,5h")).isEqualTo(90);
        assertThat(ServiceImportMapper.parseMinutes("1h75")).isNull();
        assertThat(ServiceImportMapper.parseMinutes("long")).isNull();
    }
}
