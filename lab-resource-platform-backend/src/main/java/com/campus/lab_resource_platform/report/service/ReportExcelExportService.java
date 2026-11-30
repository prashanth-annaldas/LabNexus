package com.campus.lab_resource_platform.report.service;

import com.campus.lab_resource_platform.report.dto.ReportDataResponse;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.ss.util.CellRangeAddress;
import org.apache.poi.xssf.usermodel.XSSFCellStyle;
import org.apache.poi.xssf.usermodel.XSSFColor;
import org.apache.poi.xssf.usermodel.XSSFFont;
import org.apache.poi.xssf.usermodel.XSSFSheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Service;

import java.io.ByteArrayOutputStream;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;

@Service
public class ReportExcelExportService {

    private static final ZoneId PLATFORM_ZONE = ZoneId.of("Asia/Kolkata");
    private static final DateTimeFormatter FORMATTER = DateTimeFormatter.ofPattern("dd-MMM-yyyy HH:mm:ss");

    public byte[] exportToExcel(ReportDataResponse reportData) {
        try (XSSFWorkbook workbook = new XSSFWorkbook();
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {

            XSSFSheet sheet = workbook.createSheet("Report Data");
            sheet.setDisplayGridlines(true);

            // Palette colors
            byte[] navyRgb = new byte[]{(byte) 30, (byte) 58, (byte) 102};
            byte[] lightBlueRgb = new byte[]{(byte) 241, (byte) 245, (byte) 249};
            byte[] zebraRgb = new byte[]{(byte) 248, (byte) 250, (byte) 252};
            byte[] borderGray = new byte[]{(byte) 226, (byte) 232, (byte) 240};

            XSSFColor navyColor = new XSSFColor(navyRgb, null);
            XSSFColor lightBlueColor = new XSSFColor(lightBlueRgb, null);
            XSSFColor zebraColor = new XSSFColor(zebraRgb, null);
            XSSFColor borderColor = new XSSFColor(borderGray, null);

            // 1. Fonts
            XSSFFont titleFont = workbook.createFont();
            titleFont.setFontName("Calibri");
            titleFont.setFontHeightInPoints((short) 16);
            titleFont.setBold(true);
            titleFont.setColor(IndexedColors.WHITE.getIndex());

            XSSFFont subFont = workbook.createFont();
            subFont.setFontName("Calibri");
            subFont.setFontHeightInPoints((short) 10);
            subFont.setItalic(true);

            XSSFFont thFont = workbook.createFont();
            thFont.setFontName("Calibri");
            thFont.setFontHeightInPoints((short) 11);
            thFont.setBold(true);
            thFont.setColor(IndexedColors.WHITE.getIndex());

            XSSFFont tdFont = workbook.createFont();
            tdFont.setFontName("Calibri");
            tdFont.setFontHeightInPoints((short) 10);

            XSSFFont kpiValFont = workbook.createFont();
            kpiValFont.setFontName("Calibri");
            kpiValFont.setFontHeightInPoints((short) 13);
            kpiValFont.setBold(true);

            XSSFFont kpiLblFont = workbook.createFont();
            kpiLblFont.setFontName("Calibri");
            kpiLblFont.setFontHeightInPoints((short) 9);
            kpiLblFont.setColor(IndexedColors.GREY_50_PERCENT.getIndex());

            // 2. Cell Styles
            XSSFCellStyle titleStyle = workbook.createCellStyle();
            titleStyle.setFillForegroundColor(navyColor);
            titleStyle.setFillPattern(FillPatternType.SOLID_FOREGROUND);
            titleStyle.setFont(titleFont);
            titleStyle.setAlignment(HorizontalAlignment.LEFT);
            titleStyle.setVerticalAlignment(VerticalAlignment.CENTER);

            XSSFCellStyle thStyle = workbook.createCellStyle();
            thStyle.setFillForegroundColor(navyColor);
            thStyle.setFillPattern(FillPatternType.SOLID_FOREGROUND);
            thStyle.setFont(thFont);
            thStyle.setAlignment(HorizontalAlignment.CENTER);
            thStyle.setVerticalAlignment(VerticalAlignment.CENTER);
            thStyle.setBorderTop(BorderStyle.THIN);
            thStyle.setBorderBottom(BorderStyle.THIN);
            thStyle.setBorderLeft(BorderStyle.THIN);
            thStyle.setBorderRight(BorderStyle.THIN);

            XSSFCellStyle tdStyle = workbook.createCellStyle();
            tdStyle.setFont(tdFont);
            tdStyle.setVerticalAlignment(VerticalAlignment.CENTER);
            tdStyle.setBorderTop(BorderStyle.THIN);
            tdStyle.setBorderBottom(BorderStyle.THIN);
            tdStyle.setBorderLeft(BorderStyle.THIN);
            tdStyle.setBorderRight(BorderStyle.THIN);
            tdStyle.setBottomBorderColor(borderColor);

            XSSFCellStyle tdZebraStyle = workbook.createCellStyle();
            tdZebraStyle.cloneStyleFrom(tdStyle);
            tdZebraStyle.setFillForegroundColor(zebraColor);
            tdZebraStyle.setFillPattern(FillPatternType.SOLID_FOREGROUND);

            XSSFCellStyle kpiValStyle = workbook.createCellStyle();
            kpiValStyle.setFillForegroundColor(lightBlueColor);
            kpiValStyle.setFillPattern(FillPatternType.SOLID_FOREGROUND);
            kpiValStyle.setFont(kpiValFont);
            kpiValStyle.setAlignment(HorizontalAlignment.CENTER);
            kpiValStyle.setVerticalAlignment(VerticalAlignment.CENTER);
            kpiValStyle.setBorderTop(BorderStyle.THIN);
            kpiValStyle.setBorderLeft(BorderStyle.THIN);
            kpiValStyle.setBorderRight(BorderStyle.THIN);

            XSSFCellStyle kpiLblStyle = workbook.createCellStyle();
            kpiLblStyle.setFillForegroundColor(lightBlueColor);
            kpiLblStyle.setFillPattern(FillPatternType.SOLID_FOREGROUND);
            kpiLblStyle.setFont(kpiLblFont);
            kpiLblStyle.setAlignment(HorizontalAlignment.CENTER);
            kpiLblStyle.setVerticalAlignment(VerticalAlignment.CENTER);
            kpiLblStyle.setBorderBottom(BorderStyle.THIN);
            kpiLblStyle.setBorderLeft(BorderStyle.THIN);
            kpiLblStyle.setBorderRight(BorderStyle.THIN);

            int colCount = reportData.getTableHeaders() != null ? Math.max(reportData.getTableHeaders().size(), 6) : 6;

            int rowIdx = 0;

            // Row 0: Title Banner
            Row titleRow = sheet.createRow(rowIdx++);
            titleRow.setHeightInPoints(34);
            Cell titleCell = titleRow.createCell(0);
            titleCell.setCellValue(reportData.getReportTitle());
            titleCell.setCellStyle(titleStyle);
            for (int c = 1; c < colCount; c++) {
                Cell empty = titleRow.createCell(c);
                empty.setCellStyle(titleStyle);
            }
            sheet.addMergedRegion(new CellRangeAddress(0, 0, 0, colCount - 1));

            // Row 1: Subtitle
            Row subRow = sheet.createRow(rowIdx++);
            subRow.createCell(0).setCellValue("Institution: " + reportData.getInstitutionName()
                    + "  |  Period: " + reportData.getFilterPeriodSummary()
                    + "  |  Generated: " + (reportData.getGeneratedAt() != null ? FORMATTER.format(reportData.getGeneratedAt().atZone(PLATFORM_ZONE)) : "-")
                    + "  |  By: " + reportData.getGeneratedBy());

            rowIdx++; // Blank row

            // KPI Row
            if (reportData.getSummaryKpis() != null && !reportData.getSummaryKpis().isEmpty()) {
                Row kpiValRow = sheet.createRow(rowIdx++);
                kpiValRow.setHeightInPoints(22);
                Row kpiLblRow = sheet.createRow(rowIdx++);
                kpiLblRow.setHeightInPoints(18);

                int kpiCol = 0;
                for (ReportDataResponse.KpiSummaryCardDto kpi : reportData.getSummaryKpis()) {
                    Cell cVal = kpiValRow.createCell(kpiCol);
                    cVal.setCellValue(kpi.getValue());
                    cVal.setCellStyle(kpiValStyle);

                    Cell cLbl = kpiLblRow.createCell(kpiCol);
                    cLbl.setCellValue(kpi.getLabel());
                    cLbl.setCellStyle(kpiLblStyle);

                    kpiCol++;
                }
                rowIdx++; // Blank row
            }

            // Tabular Header Row
            List<String> headers = reportData.getTableHeaders();
            if (headers != null && !headers.isEmpty()) {
                Row thRow = sheet.createRow(rowIdx++);
                thRow.setHeightInPoints(26);
                for (int i = 0; i < headers.size(); i++) {
                    Cell cell = thRow.createCell(i);
                    cell.setCellValue(headers.get(i));
                    cell.setCellStyle(thStyle);
                }

                // Data Rows
                List<Map<String, Object>> dataRows = reportData.getRows();
                if (dataRows != null) {
                    int dIdx = 0;
                    for (Map<String, Object> r : dataRows) {
                        Row dataRow = sheet.createRow(rowIdx++);
                        dataRow.setHeightInPoints(20);
                        XSSFCellStyle currentStyle = (dIdx % 2 == 1) ? tdZebraStyle : tdStyle;

                        int cIdx = 0;
                        for (Object val : r.values()) {
                            Cell cell = dataRow.createCell(cIdx++);
                            cell.setCellStyle(currentStyle);
                            if (val == null) {
                                cell.setCellValue("-");
                            } else if (val instanceof Number) {
                                cell.setCellValue(((Number) val).doubleValue());
                            } else if (val instanceof Boolean) {
                                cell.setCellValue((Boolean) val ? "Yes" : "No");
                            } else {
                                cell.setCellValue(val.toString());
                            }
                        }
                        dIdx++;
                    }
                }

                // Auto-fit columns with safety caps
                for (int i = 0; i < headers.size(); i++) {
                    sheet.autoSizeColumn(i);
                    int currentWidth = sheet.getColumnWidth(i);
                    int cappedWidth = Math.min(Math.max(currentWidth + 1024, 3500), 12000);
                    sheet.setColumnWidth(i, cappedWidth);
                }
            }

            workbook.write(out);
            return out.toByteArray();
        } catch (Exception e) {
            throw new RuntimeException("Failed to generate Excel analytics report: " + e.getMessage(), e);
        }
    }
}
