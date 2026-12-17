package com.tigtech.misslaura.catalog.domain;

import java.util.List;

/** The text cells of an uploaded spreadsheet: the header row and the non-blank rows under it. */
public record SpreadsheetData(List<String> headers, List<Row> rows) {

    /** One data row; {@code number} is its position in the file, counting the header as row 1. */
    public record Row(int number, List<String> cells) {

        public String cell(int index) {
            if (index < 0 || index >= cells.size() || cells.get(index) == null) {
                return "";
            }
            return cells.get(index).replace('\u00A0', ' ').strip();
        }
    }
}
