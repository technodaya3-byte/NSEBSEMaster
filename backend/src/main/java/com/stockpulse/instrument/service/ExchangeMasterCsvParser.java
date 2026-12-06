package com.stockpulse.instrument.service;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import org.springframework.stereotype.Component;

/**
 * Parses the official listed-equity master files published by NSE and BSE
 * (uploaded by admins; the platform never scrapes exchange websites).
 *
 * Supported headers (column order independent):
 * - NSE securities master: SYMBOL, NAME OF COMPANY, SERIES, DATE OF LISTING, ..., ISIN NUMBER, ...
 * - BSE equity master (Equity.csv): SC_CODE, SC_NAME, SC_GROUP, SC_TYPE, SC_ISIN, ...
 */
@Component
public class ExchangeMasterCsvParser {

    private static final Pattern ISIN_PATTERN = Pattern.compile("^[A-Z]{2}[A-Z0-9]{9}[0-9]$");
    private static final List<String> EQUITY_SERIES = List.of("EQ", "BE", "BZ");

    public record Row(String symbol, String name, String isin) {
    }

    public List<Row> parse(String csvContent) {
        List<Row> rows = new ArrayList<>();
        if (csvContent == null || csvContent.isBlank()) {
            return rows;
        }
        String[] lines = csvContent.split("\\r?\\n");
        if (lines.length < 2) {
            return rows;
        }
        List<String> headers = parseCsvLine(lines[0]).stream()
                .map(header -> header.trim().toUpperCase())
                .toList();
        Integer symbolIdx = findColumn(headers, "SYMBOL", "SC_CODE");
        Integer nameIdx = findColumn(headers, "NAME OF COMPANY", "SC_NAME", "COMPANY NAME", "NAME");
        Integer isinIdx = findColumn(headers, "ISIN NUMBER", "ISIN", "SC_ISIN");
        Integer seriesIdx = findColumn(headers, "SERIES", "SC_TYPE");
        if (symbolIdx == null || nameIdx == null || isinIdx == null) {
            throw new IllegalArgumentException(
                    "Unrecognized master file: expected ISIN, company name and symbol columns");
        }
        for (int i = 1; i < lines.length; i++) {
            if (lines[i].isBlank()) {
                continue;
            }
            List<String> fields = parseCsvLine(lines[i]);
            String symbol = value(fields, symbolIdx);
            String name = value(fields, nameIdx);
            String isin = value(fields, isinIdx);
            if (seriesIdx != null) {
                String series = value(fields, seriesIdx).toUpperCase();
                if (!series.isEmpty() && !EQUITY_SERIES.contains(series)) {
                    continue;
                }
            }
            if (symbol.isEmpty() || name.isEmpty() || !ISIN_PATTERN.matcher(isin).matches()) {
                continue;
            }
            rows.add(new Row(symbol, name, isin));
        }
        return rows;
    }

    private Integer findColumn(List<String> headers, String... candidates) {
        for (String candidate : candidates) {
            int idx = headers.indexOf(candidate);
            if (idx >= 0) {
                return idx;
            }
        }
        for (String candidate : candidates) {
            for (int i = 0; i < headers.size(); i++) {
                if (headers.get(i).contains(candidate)) {
                    return i;
                }
            }
        }
        return null;
    }

    private String value(List<String> fields, Integer idx) {
        if (idx == null || idx >= fields.size()) {
            return "";
        }
        return fields.get(idx).trim();
    }

    static List<String> parseCsvLine(String line) {
        List<String> fields = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        boolean inQuotes = false;
        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);
            if (inQuotes) {
                if (c == '"') {
                    if (i + 1 < line.length() && line.charAt(i + 1) == '"') {
                        current.append('"');
                        i++;
                    } else {
                        inQuotes = false;
                    }
                } else {
                    current.append(c);
                }
            } else if (c == '"') {
                inQuotes = true;
            } else if (c == ',') {
                fields.add(current.toString());
                current.setLength(0);
            } else {
                current.append(c);
            }
        }
        fields.add(current.toString());
        return fields;
    }
}
