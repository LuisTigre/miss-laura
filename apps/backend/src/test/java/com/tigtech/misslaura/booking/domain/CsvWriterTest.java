package com.tigtech.misslaura.booking.domain;

import org.junit.jupiter.api.Test;

import java.util.Arrays;

import static org.assertj.core.api.Assertions.assertThat;

class CsvWriterTest {

    @Test
    void rowsEndWithCrLfAndEmptyCellsStayEmpty() {
        String csv = new CsvWriter().row(Arrays.asList("Name", null, "x")).toString();

        assertThat(csv).isEqualTo("Name,,x\r\n");
    }

    @Test
    void commasQuotesAndNewlinesAreQuoted() {
        assertThat(CsvWriter.cell("Mensah, Ama")).isEqualTo("\"Mensah, Ama\"");
        assertThat(CsvWriter.cell("say \"hi\"")).isEqualTo("\"say \"\"hi\"\"\"");
        assertThat(CsvWriter.cell("a\nb")).isEqualTo("\"a\nb\"");
    }

    @Test
    void aPhoneNumberKeepsItsPlus() {
        assertThat(CsvWriter.cell("+48 600 100 200")).isEqualTo("+48 600 100 200");
        assertThat(CsvWriter.cell("+48 (600) 100-200")).isEqualTo("+48 (600) 100-200");
    }

    @Test
    void textThatAspreadsheetWouldRunAsAFormulaIsDefused() {
        assertThat(CsvWriter.cell("=HYPERLINK(\"http://x\")")).startsWith("\"'=HYPERLINK");
        assertThat(CsvWriter.cell("@cmd")).isEqualTo("'@cmd");
        assertThat(CsvWriter.cell("+cmd|' /C calc'!A0")).startsWith("'+cmd");
        assertThat(CsvWriter.cell("-1+1")).isEqualTo("'-1+1");
        assertThat(CsvWriter.cell("ama@example.com")).isEqualTo("ama@example.com");
    }
}
