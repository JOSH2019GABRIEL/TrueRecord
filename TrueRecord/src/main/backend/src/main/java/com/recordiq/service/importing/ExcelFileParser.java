package com.recordiq.service.importing;

import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

public final class ExcelFileParser {

    private ExcelFileParser() {
    }

    /** Always reads the first sheet - Phase 1 does not yet support multi-sheet selection. */
    public static ParsedFile parse(byte[] fileBytes) throws IOException {
        DataFormatter formatter = new DataFormatter();
        try (Workbook workbook = WorkbookFactory.create(new ByteArrayInputStream(fileBytes))) {
            Sheet sheet = workbook.getSheetAt(0);
            if (sheet == null || sheet.getPhysicalNumberOfRows() == 0) {
                return new ParsedFile(List.of(), List.of(), null);
            }

            int firstRowNum = sheet.getFirstRowNum();
            Row headerRow = sheet.getRow(firstRowNum);
            List<String> headers = new ArrayList<>();
            int lastCol = headerRow.getLastCellNum();
            for (int c = 0; c < lastCol; c++) {
                Cell cell = headerRow.getCell(c);
                headers.add(cell == null ? "" : formatter.formatCellValue(cell).trim());
            }

            List<List<String>> rows = new ArrayList<>();
            for (int r = firstRowNum + 1; r <= sheet.getLastRowNum(); r++) {
                Row row = sheet.getRow(r);
                if (row == null) {
                    continue; // skip fully blank rows rather than emitting a row of empty strings
                }
                boolean allBlank = true;
                List<String> values = new ArrayList<>();
                for (int c = 0; c < lastCol; c++) {
                    Cell cell = row.getCell(c, org.apache.poi.ss.usermodel.Row.MissingCellPolicy.RETURN_BLANK_AS_NULL);
                    String value = cell == null ? "" : formatter.formatCellValue(cell);
                    if (cell != null && cell.getCellType() != CellType.BLANK && !value.isBlank()) {
                        allBlank = false;
                    }
                    values.add(value);
                }
                if (!allBlank) {
                    rows.add(values);
                }
            }

            return new ParsedFile(headers, rows, null);
        }
    }
}
