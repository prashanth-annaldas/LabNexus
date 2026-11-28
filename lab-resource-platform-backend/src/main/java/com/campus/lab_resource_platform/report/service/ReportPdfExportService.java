package com.campus.lab_resource_platform.report.service;

import com.campus.lab_resource_platform.report.dto.ReportDataResponse;
import com.lowagie.text.*;
import com.lowagie.text.Font;
import com.lowagie.text.pdf.*;
import org.springframework.stereotype.Service;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;

@Service
public class ReportPdfExportService {

    private static final ZoneId PLATFORM_ZONE = ZoneId.of("Asia/Kolkata");
    private static final DateTimeFormatter FORMATTER = DateTimeFormatter.ofPattern("dd-MMM-yyyy HH:mm:ss");

    private static final Color PRIMARY_DARK = new Color(24, 43, 73);
    private static final Color SECONDARY_ACCENT = new Color(59, 130, 246);
    private static final Color TABLE_HEADER_BG = new Color(30, 58, 102);
    private static final Color TABLE_ROW_ALT = new Color(248, 250, 252);
    private static final Color BORDER_COLOR = new Color(226, 232, 240);
    private static final Color KPI_BG = new Color(241, 245, 249);

    private static final Font FONT_TITLE = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 16, PRIMARY_DARK);
    private static final Font FONT_SUBTITLE = FontFactory.getFont(FontFactory.HELVETICA, 10, Color.DARK_GRAY);
    private static final Font FONT_SECTION = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 12, PRIMARY_DARK);
    private static final Font FONT_TH = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 8, Color.WHITE);
    private static final Font FONT_TD = FontFactory.getFont(FontFactory.HELVETICA, 8, Color.BLACK);
    private static final Font FONT_KPI_VAL = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 12, PRIMARY_DARK);
    private static final Font FONT_KPI_LBL = FontFactory.getFont(FontFactory.HELVETICA, 7, Color.GRAY);
    private static final Font FONT_FOOTER = FontFactory.getFont(FontFactory.HELVETICA, 8, Color.GRAY);

    public byte[] exportToPdf(ReportDataResponse reportData) {
        try (ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            // Landscape A4 for wide analytics tables
            Document document = new Document(PageSize.A4.rotate(), 28, 28, 36, 36);
            PdfWriter writer = PdfWriter.getInstance(document, out);

            // Add page event for footer
            writer.setPageEvent(new PdfPageEventHelper() {
                @Override
                public void onEndPage(PdfWriter writer, Document document) {
                    PdfPTable footer = new PdfPTable(2);
                    try {
                        footer.setWidths(new int[]{70, 30});
                        footer.setTotalWidth(document.getPageSize().getWidth() - 56);
                        footer.getDefaultCell().setBorder(Rectangle.NO_BORDER);

                        PdfPCell cellLeft = new PdfPCell(new Phrase("Intelligent Laboratory Equipment Sharing Platform — " + reportData.getInstitutionName(), FONT_FOOTER));
                        cellLeft.setBorder(Rectangle.NO_BORDER);
                        footer.addCell(cellLeft);

                        PdfPCell cellRight = new PdfPCell(new Phrase("Page " + writer.getPageNumber(), FONT_FOOTER));
                        cellRight.setHorizontalAlignment(Element.ALIGN_RIGHT);
                        cellRight.setBorder(Rectangle.NO_BORDER);
                        footer.addCell(cellRight);

                        footer.writeSelectedRows(0, -1, 28, 24, writer.getDirectContent());
                    } catch (Exception e) {
                        // ignore footer errors
                    }
                }
            });

            document.open();

            // 1. Report Header Banner
            PdfPTable headerTable = new PdfPTable(2);
            headerTable.setWidthPercentage(100);
            headerTable.setWidths(new int[]{70, 30});

            PdfPCell leftHeader = new PdfPCell();
            leftHeader.setBorder(Rectangle.NO_BORDER);
            leftHeader.addElement(new Paragraph(reportData.getReportTitle(), FONT_TITLE));
            leftHeader.addElement(new Paragraph("Institution: " + reportData.getInstitutionName() + " | Reporting Window: " + reportData.getFilterPeriodSummary(), FONT_SUBTITLE));
            headerTable.addCell(leftHeader);

            PdfPCell rightHeader = new PdfPCell();
            rightHeader.setBorder(Rectangle.NO_BORDER);
            rightHeader.setHorizontalAlignment(Element.ALIGN_RIGHT);
            Paragraph metaPara = new Paragraph("Generated: " + (reportData.getGeneratedAt() != null ? FORMATTER.format(reportData.getGeneratedAt().atZone(PLATFORM_ZONE)) : "-") + "\nBy: " + reportData.getGeneratedBy(), FONT_SUBTITLE);
            metaPara.setAlignment(Element.ALIGN_RIGHT);
            rightHeader.addElement(metaPara);
            headerTable.addCell(rightHeader);

            document.add(headerTable);
            document.add(new Paragraph(" "));

            // 2. Summary KPI Cards
            if (reportData.getSummaryKpis() != null && !reportData.getSummaryKpis().isEmpty()) {
                int kpiCount = reportData.getSummaryKpis().size();
                PdfPTable kpiTable = new PdfPTable(kpiCount);
                kpiTable.setWidthPercentage(100);

                for (ReportDataResponse.KpiSummaryCardDto kpi : reportData.getSummaryKpis()) {
                    PdfPCell kpiCell = new PdfPCell();
                    kpiCell.setBackgroundColor(KPI_BG);
                    kpiCell.setBorderColor(BORDER_COLOR);
                    kpiCell.setBorderWidth(1f);
                    kpiCell.setPadding(8f);

                    Paragraph pVal = new Paragraph(kpi.getValue(), FONT_KPI_VAL);
                    pVal.setAlignment(Element.ALIGN_CENTER);
                    kpiCell.addElement(pVal);

                    Paragraph pLbl = new Paragraph(kpi.getLabel(), FONT_KPI_LBL);
                    pLbl.setAlignment(Element.ALIGN_CENTER);
                    kpiCell.addElement(pLbl);

                    kpiTable.addCell(kpiCell);
                }
                document.add(kpiTable);
                document.add(new Paragraph(" "));
            }

            // 3. Tabular Data Section
            List<String> headers = reportData.getTableHeaders();
            List<Map<String, Object>> rows = reportData.getRows();

            if (headers != null && !headers.isEmpty()) {
                PdfPTable dataTable = new PdfPTable(headers.size());
                dataTable.setWidthPercentage(100);
                dataTable.setHeaderRows(1);

                // Add Table Headers
                for (String h : headers) {
                    PdfPCell th = new PdfPCell(new Phrase(h, FONT_TH));
                    th.setBackgroundColor(TABLE_HEADER_BG);
                    th.setPadding(6f);
                    th.setHorizontalAlignment(Element.ALIGN_CENTER);
                    th.setVerticalAlignment(Element.ALIGN_MIDDLE);
                    th.setBorderColor(Color.GRAY);
                    dataTable.addCell(th);
                }

                // Add Rows
                int rowIndex = 0;
                for (Map<String, Object> row : rows) {
                    Color bg = (rowIndex % 2 == 1) ? TABLE_ROW_ALT : Color.WHITE;
                    for (Object val : row.values()) {
                        String text = val != null ? val.toString() : "-";
                        PdfPCell td = new PdfPCell(new Phrase(text, FONT_TD));
                        td.setBackgroundColor(bg);
                        td.setPadding(5f);
                        td.setBorderColor(BORDER_COLOR);
                        td.setVerticalAlignment(Element.ALIGN_MIDDLE);
                        dataTable.addCell(td);
                    }
                    rowIndex++;
                }

                document.add(dataTable);
            }

            document.close();
            return out.toByteArray();
        } catch (Exception e) {
            throw new RuntimeException("Failed to generate PDF analytics report: " + e.getMessage(), e);
        }
    }
}
