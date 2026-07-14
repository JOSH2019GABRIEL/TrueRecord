package com.recordiq.service.importing;

import com.opencsv.CSVReader;
import com.opencsv.exceptions.CsvValidationException;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.List;

public final class CsvFileParser {

    private CsvFileParser() {
    }

    public static ParsedFile parse(byte[] fileBytes) throws IOException, CsvValidationException {
        EncodingDetector.Result encoding = EncodingDetector.detect(fileBytes);

        try (CSVReader reader = new CSVReader(new InputStreamReader(
                new ByteArrayInputStream(fileBytes, encoding.bomLengthBytes(), fileBytes.length - encoding.bomLengthBytes()),
                encoding.charset()))) {

            String[] headerRow = reader.readNext();
            if (headerRow == null) {
                return new ParsedFile(List.of(), List.of(), encoding.charset().name());
            }

            List<String> headers = new ArrayList<>();
            for (String h : headerRow) {
                headers.add(h == null ? "" : h.trim());
            }

            List<List<String>> rows = new ArrayList<>();
            String[] row;
            while ((row = reader.readNext()) != null) {
                List<String> rowValues = new ArrayList<>();
                for (String cell : row) {
                    rowValues.add(cell);
                }
                rows.add(rowValues);
            }

            return new ParsedFile(headers, rows, encoding.charset().name());
        }
    }
}
