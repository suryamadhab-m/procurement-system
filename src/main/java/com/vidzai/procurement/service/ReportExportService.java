package com.vidzai.procurement.service;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.FillPatternType;
import org.apache.poi.ss.usermodel.IndexedColors;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Service;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

@Service
public class ReportExportService {

    public byte[] export(String title, List<String> headers, List<List<Object>> rows, String format)
            throws IOException {
        return switch (format) {
            case "pdf" -> exportPdf(title, headers, rows);
            case "xlsx" -> exportXlsx(title, headers, rows);
            default -> throw new IllegalArgumentException("Unsupported export format: " + format);
        };
    }

    private byte[] exportXlsx(String title, List<String> headers, List<List<Object>> rows) throws IOException {
        try (Workbook workbook = new XSSFWorkbook(); ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            Sheet sheet = workbook.createSheet("Report");
            Row titleRow = sheet.createRow(0);
            titleRow.createCell(0).setCellValue(title);

            CellStyle headerStyle = workbook.createCellStyle();
            headerStyle.setFillForegroundColor(IndexedColors.GREY_25_PERCENT.getIndex());
            headerStyle.setFillPattern(FillPatternType.SOLID_FOREGROUND);
            headerStyle.setWrapText(true);
            org.apache.poi.ss.usermodel.Font headerFont = workbook.createFont();
            headerFont.setBold(true);
            headerStyle.setFont(headerFont);

            Row headerRow = sheet.createRow(2);
            for (int column = 0; column < headers.size(); column++) {
                Cell cell = headerRow.createCell(column);
                cell.setCellValue(headers.get(column));
                cell.setCellStyle(headerStyle);
            }

            for (int rowIndex = 0; rowIndex < rows.size(); rowIndex++) {
                Row row = sheet.createRow(rowIndex + 3);
                List<Object> values = rows.get(rowIndex);
                for (int column = 0; column < headers.size(); column++) {
                    Object value = column < values.size() ? values.get(column) : null;
                    writeCell(row.createCell(column), value);
                }
            }
            for (int column = 0; column < headers.size(); column++) {
                sheet.autoSizeColumn(column);
            }
            workbook.write(output);
            return output.toByteArray();
        }
    }

    private void writeCell(Cell cell, Object value) {
        if (value == null) {
            return;
        }
        if (value instanceof Number number) {
            cell.setCellValue(number.doubleValue());
        } else if (value instanceof Boolean bool) {
            cell.setCellValue(bool);
        } else {
            cell.setCellValue(value.toString());
        }
    }

    private byte[] exportPdf(String title, List<String> headers, List<List<Object>> rows) throws IOException {
        List<String> lines = new ArrayList<>();
        addWrapped(lines, title);
        lines.add("");
        addWrapped(lines, String.join(" | ", headers));
        lines.add("-".repeat(Math.min(110, Math.max(20, headers.stream().mapToInt(String::length).sum()))));
        for (List<Object> row : rows) {
            addWrapped(lines, String.join(" | ", row.stream()
                    .map(value -> value == null ? "" : value.toString())
                    .toList()));
        }
        if (rows.isEmpty()) {
            lines.add("No records found.");
        }

        try (PDDocument document = new PDDocument(); ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            for (int start = 0; start < lines.size(); start += 48) {
                PDPage page = new PDPage(PDRectangle.LETTER);
                document.addPage(page);
                try (PDPageContentStream content = new PDPageContentStream(document, page)) {
                    content.beginText();
                    content.setFont(PDType1Font.HELVETICA, 9);
                    content.setLeading(14);
                    content.newLineAtOffset(40, page.getMediaBox().getHeight() - 45);
                    int end = Math.min(start + 48, lines.size());
                    for (String line : lines.subList(start, end)) {
                        content.showText(ascii(line));
                        content.newLine();
                    }
                    content.endText();
                }
            }
            document.save(output);
            return output.toByteArray();
        }
    }

    private String ascii(String value) {
        return value.replaceAll("[^\\x20-\\x7E]", "?");
    }

    private void addWrapped(List<String> lines, String value) {
        String remaining = value;
        while (remaining.length() > 115) {
            int split = remaining.lastIndexOf(' ', 115);
            if (split <= 0) {
                split = 115;
            }
            lines.add(remaining.substring(0, split));
            remaining = remaining.substring(split).stripLeading();
        }
        lines.add(remaining);
    }
}
