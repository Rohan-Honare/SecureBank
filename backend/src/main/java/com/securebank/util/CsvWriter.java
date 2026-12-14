package com.securebank.util;

import java.util.List;
import java.util.stream.Collectors;

public final class CsvWriter {
    private CsvWriter() {}

    public static String write(List<String> header, List<List<Object>> rows) {
        StringBuilder out = new StringBuilder(String.join(",", header)).append("\r\n");
        for (List<Object> row : rows) {
            out.append(row.stream().map(CsvWriter::cell).collect(Collectors.joining(","))).append("\r\n");
        }
        return out.toString();
    }

    /** Quotes every cell and neutralises spreadsheet formulas (CSV injection). */
    static String cell(Object value) {
        String text = value == null ? "" : value.toString();
        if (!text.isEmpty() && "=+-@\t\r".indexOf(text.charAt(0)) >= 0) text = "'" + text;
        return '"' + text.replace("\"", "\"\"") + '"';
    }
}
