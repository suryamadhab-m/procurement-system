package com.vidzai.procurement.controller;

import com.vidzai.procurement.dto.ApiResponse;
import com.vidzai.procurement.dto.BudgetUtilizationReportResponse;
import com.vidzai.procurement.dto.SpendReportResponse;
import com.vidzai.procurement.dto.SupplierPerformanceReportResponse;
import com.vidzai.procurement.service.ReportService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.io.IOException;
import java.time.LocalDate;
import java.util.Locale;

@RestController
@RequestMapping("/api/reports")
@Tag(name = "Reports", description = "Procurement spend, supplier performance, and budget utilization reports")
public class ReportController {

    private final ReportService reportService;

    public ReportController(ReportService reportService) {
        this.reportService = reportService;
    }

    @GetMapping("/spend")
    @Operation(summary = "Spend by department, category, supplier, or month for an inclusive date range")
    public ResponseEntity<ApiResponse<SpendReportResponse>> spend(
            @RequestHeader("X-User-Id") Long userId,
            @RequestParam("groupBy") String groupBy,
            @RequestParam(name = "from", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(name = "to", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        SpendReportResponse report = reportService.spend(groupBy, from, to, userId);
        return ResponseEntity.ok(ApiResponse.success("Spend report generated", report));
    }

    @GetMapping("/supplier-performance")
    @Operation(summary = "Supplier scorecards aggregated from submitted evaluations")
    public ResponseEntity<ApiResponse<SupplierPerformanceReportResponse>> supplierPerformance(
            @RequestHeader("X-User-Id") Long userId) {
        return ResponseEntity.ok(ApiResponse.success(
                "Supplier performance report generated", reportService.supplierPerformance(userId)));
    }

    @GetMapping("/budget-utilization")
    @Operation(summary = "Current fiscal-year allocated, committed, consumed, and available budgets")
    public ResponseEntity<ApiResponse<BudgetUtilizationReportResponse>> budgetUtilization(
            @RequestHeader("X-User-Id") Long userId) {
        return ResponseEntity.ok(ApiResponse.success(
                "Budget utilization report generated", reportService.budgetUtilization(userId)));
    }

    @GetMapping("/{type}/export")
    @Operation(summary = "Download a procurement report as PDF or XLSX")
    public ResponseEntity<byte[]> export(
            @RequestHeader("X-User-Id") Long userId,
            @PathVariable("type") String type,
            @RequestParam("format") String format,
            @RequestParam(name = "groupBy", required = false) String groupBy,
            @RequestParam(name = "from", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(name = "to", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) throws IOException {
        String normalizedFormat = format.trim().toLowerCase(Locale.ROOT);
        byte[] report = reportService.export(type, format, groupBy, from, to, userId);
        MediaType contentType = normalizedFormat.equals("pdf")
                ? MediaType.APPLICATION_PDF
                : MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
        String filename = "procurement-" + type.toLowerCase(Locale.ROOT) + "." + normalizedFormat;
        return ResponseEntity.ok()
                .contentType(contentType)
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename(filename).build().toString())
                .body(report);
    }
}
