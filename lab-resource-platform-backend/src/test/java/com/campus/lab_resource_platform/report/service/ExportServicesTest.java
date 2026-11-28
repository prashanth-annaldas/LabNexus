package com.campus.lab_resource_platform.report.service;

import com.campus.lab_resource_platform.report.dto.ReportDataResponse;
import com.campus.lab_resource_platform.report.dto.ReportType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

public class ExportServicesTest {

    private ReportPdfExportService pdfExportService;
    private ReportExcelExportService excelExportService;
    private ReportDataResponse sampleReport;

    @BeforeEach
    void setUp() {
        pdfExportService = new ReportPdfExportService();
        excelExportService = new ReportExcelExportService();

        sampleReport = ReportDataResponse.builder()
                .reportTitle("Equipment Utilization Analytics Report")
                .reportType(ReportType.EQUIPMENT_UTILIZATION)
                .generatedAt(Instant.now())
                .generatedBy("Lab Manager John")
                .institutionName("Premier University of Technology")
                .filterPeriodSummary("01-Nov-2026 to 28-Nov-2026")
                .summaryKpis(List.of(
                        ReportDataResponse.KpiSummaryCardDto.builder().label("Total Equipment").value("25").subtitle("Units").status("NEUTRAL").build(),
                        ReportDataResponse.KpiSummaryCardDto.builder().label("Overall Utilization").value("78.4%").subtitle("Active").status("POSITIVE").build()
                ))
                .tableHeaders(List.of("ID", "Name", "Category", "Status", "Hours", "Utilization %"))
                .rows(List.of(
                        Map.of("ID", 1L, "Name", "Spectrophotometer", "Category", "Chemistry", "Status", "AVAILABLE", "Hours", 120.5, "Utilization %", 82.3),
                        Map.of("ID", 2L, "Name", "Autoclave", "Category", "Biology", "Status", "IN_USE", "Hours", 95.0, "Utilization %", 65.0)
                ))
                .build();
    }

    @Test
    void testPdfExport_GeneratesValidPdfBytes() {
        byte[] pdfBytes = pdfExportService.exportToPdf(sampleReport);

        assertNotNull(pdfBytes);
        assertTrue(pdfBytes.length > 500, "PDF byte array should have content");
        // PDF magic bytes: %PDF-
        String header = new String(pdfBytes, 0, 5);
        assertEquals("%PDF-", header);
    }

    @Test
    void testExcelExport_GeneratesValidXlsxBytes() {
        byte[] excelBytes = excelExportService.exportToExcel(sampleReport);

        assertNotNull(excelBytes);
        assertTrue(excelBytes.length > 500, "Excel byte array should have content");
        // ZIP magic bytes for .xlsx: PK (0x50, 0x4B)
        assertEquals((byte) 0x50, excelBytes[0]);
        assertEquals((byte) 0x4B, excelBytes[1]);
    }
}
