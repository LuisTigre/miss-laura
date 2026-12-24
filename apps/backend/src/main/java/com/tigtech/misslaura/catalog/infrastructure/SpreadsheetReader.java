package com.tigtech.misslaura.catalog.infrastructure;

import com.tigtech.misslaura.catalog.domain.SpreadsheetData;
import com.tigtech.misslaura.shared.domain.ApplicationException;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVRecord;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.DateUtil;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.springframework.stereotype.Component;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.StringReader;
import java.math.BigDecimal;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.Charset;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Reads an uploaded CSV or XLSX file into plain text cells. Meaning is given to the cells elsewhere. */
@Component
public class SpreadsheetReader {

    /** A hard stop for oversized sheets, counted in rows that are not blank. */
    public static final int MAX_ROWS = 1000;
    private static final int MAX_COLUMNS = 40;
    private static final Charset WINDOWS_1250 = Charset.forName("windows-1250");

    public SpreadsheetData read(String filename, byte[] content) {
        String name = filename == null ? "" : filename.toLowerCase(Locale.ROOT);
        if (name.endsWith(".csv")) {
            return readCsv(content);
        }
        if (name.endsWith(".xlsx")) {
            return readXlsx(content);
        }
        throw ApplicationException.badRequest("Unsupported format. Send a .csv or .xlsx file.");
    }

    private SpreadsheetData readCsv(byte[] content) {
        String text = decode(content);
        if (text.startsWith("\uFEFF")) {
            text = text.substring(1);
        }
        List<List<String>> table = new ArrayList<>();
        try (CSVParser parser = CSVFormat.DEFAULT.builder().setDelimiter(detectDelimiter(text)).setIgnoreEmptyLines(false).get()
                .parse(new StringReader(text))) {
            for (CSVRecord record : parser) {
                List<String> cells = new ArrayList<>();
                for (int i = 0; i < record.size() && i < MAX_COLUMNS; i++) {
                    cells.add(record.get(i));
                }
                table.add(cells);
            }
        } catch (IOException | RuntimeException e) {
            throw ApplicationException.badRequest("Could not read the CSV. Check the quotes and separators.");
        }
        return toData(table);
    }

    private SpreadsheetData readXlsx(byte[] content) {
        if (content.length < 4 || content[0] != 'P' || content[1] != 'K') {
            throw ApplicationException.badRequest("The file is not a valid .xlsx.");
        }
        List<List<String>> table = new ArrayList<>();
        try (Workbook workbook = WorkbookFactory.create(new ByteArrayInputStream(content))) {
            if (workbook.getNumberOfSheets() == 0) {
                throw ApplicationException.badRequest("The spreadsheet is empty.");
            }
            Sheet sheet = workbook.getSheetAt(0);
            int scanLimit = MAX_ROWS * 5;
            int last = Math.min(sheet.getLastRowNum(), scanLimit);
            for (int r = sheet.getFirstRowNum(); r <= last; r++) {
                Row row = sheet.getRow(r);
                while (table.size() < r) {
                    table.add(List.of());
                }
                table.add(rowCells(row));
            }
            // Rows past the scan window must not be dropped silently.
            for (int r = scanLimit + 1; r <= sheet.getLastRowNum(); r++) {
                if (!isBlank(rowCells(sheet.getRow(r)))) {
                    throw ApplicationException.badRequest("The spreadsheet has data past row " + (scanLimit + 1)
                            + ". Remove the extra rows or split the file.");
                }
            }
        } catch (ApplicationException e) {
            throw e;
        } catch (IOException | RuntimeException e) {
            throw ApplicationException.badRequest("Could not read the .xlsx file.");
        }
        return toData(table);
    }


    private static List<String> rowCells(Row row) {
        List<String> cells = new ArrayList<>();
        if (row != null) {
            int width = Math.min(row.getLastCellNum(), MAX_COLUMNS);
            for (int c = 0; c < width; c++) {
                cells.add(cellText(row.getCell(c)));
            }
        }
        return cells;
    }

    private static String cellText(Cell cell) {
        if (cell == null) {
            return "";
        }
        CellType type = cell.getCellType() == CellType.FORMULA ? cell.getCachedFormulaResultType() : cell.getCellType();
        return switch (type) {
            case STRING -> cell.getStringCellValue();
            case NUMERIC -> DateUtil.isCellDateFormatted(cell)
                    ? String.valueOf(cell.getLocalDateTimeCellValue())
                    : BigDecimal.valueOf(cell.getNumericCellValue()).stripTrailingZeros().toPlainString();
            case BOOLEAN -> String.valueOf(cell.getBooleanCellValue());
            default -> "";
        };
    }

    /** The first non-blank row is the header; blank rows below it are dropped. */
    private static SpreadsheetData toData(List<List<String>> table) {
        int headerIndex = -1;
        for (int i = 0; i < table.size(); i++) {
            if (!isBlank(table.get(i))) {
                headerIndex = i;
                break;
            }
        }
        if (headerIndex < 0) {
            throw ApplicationException.badRequest("The spreadsheet is empty.");
        }
        List<SpreadsheetData.Row> rows = new ArrayList<>();
        for (int i = headerIndex + 1; i < table.size(); i++) {
            if (isBlank(table.get(i))) {
                continue;
            }
            if (rows.size() >= MAX_ROWS) {
                throw ApplicationException.badRequest("The spreadsheet has more than " + MAX_ROWS + " rows. Split it into smaller files.");
            }
            rows.add(new SpreadsheetData.Row(i + 1, table.get(i)));
        }
        return new SpreadsheetData(table.get(headerIndex), rows);
    }

    private static boolean isBlank(List<String> cells) {
        return cells.stream().allMatch(c -> c == null || c.isBlank());
    }

    /** UTF-8 first; Excel in Poland saves CSV as Windows-1250, so that is the fallback. */
    private static String decode(byte[] content) {
        try {
            return StandardCharsets.UTF_8.newDecoder()
                    .onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT)
                    .decode(ByteBuffer.wrap(content)).toString();
        } catch (CharacterCodingException e) {
            return new String(content, WINDOWS_1250);
        }
    }

    /** Excel with a Polish or Portuguese locale writes ";" between cells; other tools write "," or a tab. */
    static char detectDelimiter(String text) {
        int end = 0;
        boolean quoted = false;
        int semicolons = 0;
        int commas = 0;
        int tabs = 0;
        for (; end < text.length(); end++) {
            char c = text.charAt(end);
            if (c == '"') {
                quoted = !quoted;
            } else if (!quoted) {
                if (c == '\n') {
                    if (semicolons + commas + tabs > 0) {
                        break;
                    }
                } else if (c == ';') {
                    semicolons++;
                } else if (c == ',') {
                    commas++;
                } else if (c == '\t') {
                    tabs++;
                }
            }
        }
        if (semicolons >= commas && semicolons >= tabs && semicolons > 0) {
            return ';';
        }
        return tabs > commas ? '\t' : ',';
    }
}
