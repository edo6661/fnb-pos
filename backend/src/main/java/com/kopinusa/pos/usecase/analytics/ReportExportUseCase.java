package com.kopinusa.pos.usecase.analytics;

import com.kopinusa.pos.domain.calculator.ProfitAnalyticsCalculator;
import com.kopinusa.pos.domain.calculator.ProfitAnalyticsCalculator.BranchBreakdown;
import com.kopinusa.pos.domain.calculator.ProfitAnalyticsCalculator.DailyProfitPoint;
import com.kopinusa.pos.domain.calculator.ProfitAnalyticsCalculator.DashboardSummaryData;
import com.kopinusa.pos.domain.calculator.ProfitAnalyticsCalculator.KpiMetrics;
import com.kopinusa.pos.domain.calculator.ProfitAnalyticsCalculator.MenuPerformance;
import com.kopinusa.pos.domain.model.Order;
import com.kopinusa.pos.usecase.analytics.DashboardAnalyticsUseCase.ReportBundle;
import com.lowagie.text.Document;
import com.lowagie.text.Element;
import com.lowagie.text.Font;
import com.lowagie.text.FontFactory;
import com.lowagie.text.PageSize;
import com.lowagie.text.Paragraph;
import com.lowagie.text.Phrase;
import com.lowagie.text.Rectangle;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import org.apache.poi.ss.usermodel.BorderStyle;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.DataFormat;
import org.apache.poi.ss.usermodel.FillPatternType;
import org.apache.poi.ss.usermodel.IndexedColors;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Service;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.text.NumberFormat;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

@Service
public class ReportExportUseCase {

    private static final DateTimeFormatter WIB_DATE_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd");
    private static final DateTimeFormatter WIB_DATETIME_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm 'WIB'");
    private static final Locale ID_LOCALE = Locale.forLanguageTag("id-ID");

    private final DashboardAnalyticsUseCase dashboardAnalyticsUseCase;

    public ReportExportUseCase(DashboardAnalyticsUseCase dashboardAnalyticsUseCase) {
        this.dashboardAnalyticsUseCase = dashboardAnalyticsUseCase;
    }

    public byte[] exportExcel(UUID branchId, LocalDate fromDate, LocalDate toDate, Integer days) {
        ReportBundle bundle = dashboardAnalyticsUseCase.loadBundle(branchId, fromDate, toDate, days);
        DashboardSummaryData summary = bundle.summary();

        try (Workbook wb = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            DataFormat fmt = wb.createDataFormat();

            CellStyle titleStyle = wb.createCellStyle();
            org.apache.poi.ss.usermodel.Font titleFont = wb.createFont();
            titleFont.setBold(true);
            titleFont.setFontHeightInPoints((short) 13);
            titleStyle.setFont(titleFont);

            CellStyle headerStyle = wb.createCellStyle();
            org.apache.poi.ss.usermodel.Font headerFont = wb.createFont();
            headerFont.setBold(true);
            headerFont.setColor(IndexedColors.WHITE.getIndex());
            headerStyle.setFont(headerFont);
            headerStyle.setFillForegroundColor(IndexedColors.GREY_80_PERCENT.getIndex());
            headerStyle.setFillPattern(FillPatternType.SOLID_FOREGROUND);
            headerStyle.setBorderBottom(BorderStyle.THIN);

            CellStyle idrStyle = wb.createCellStyle();
            idrStyle.setDataFormat(fmt.getFormat("#,##0"));

            CellStyle percentStyle = wb.createCellStyle();
            percentStyle.setDataFormat(fmt.getFormat("0.0\"%\""));

            writeSummarySheet(wb, summary, titleStyle, headerStyle, idrStyle, percentStyle);
            writeDailyTrendSheet(wb, summary.dailyTrend(), headerStyle, idrStyle, percentStyle);
            writeTransactionsSheet(wb, bundle, headerStyle, idrStyle);

            wb.write(out);
            return out.toByteArray();
        } catch (IOException ex) {
            throw new IllegalStateException("Failed to generate Excel profit report", ex);
        }
    }

    public byte[] exportPdf(UUID branchId, LocalDate fromDate, LocalDate toDate, Integer days) {
        ReportBundle bundle = dashboardAnalyticsUseCase.loadBundle(branchId, fromDate, toDate, days);
        DashboardSummaryData summary = bundle.summary();

        try (ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Document doc = new Document(PageSize.A4, 34, 34, 28, 34);
            PdfWriter.getInstance(doc, out);
            doc.open();

            Color inkBlack = new Color(20, 20, 19);
            Color vermilion = new Color(201, 59, 43);
            Color mutedInk = new Color(104, 106, 115);
            Color rowTint = new Color(247, 247, 248);
            Color borderLight = new Color(225, 226, 230);

            Font titleFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 16, inkBlack);
            Font subtitleFont = FontFactory.getFont(FontFactory.HELVETICA, 9, mutedInk);
            Font sectionFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 11, vermilion);
            Font headerFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 8.5f, Color.WHITE);
            Font bodyFont = FontFactory.getFont(FontFactory.HELVETICA, 8.5f, inkBlack);
            Font boldBodyFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 8.5f, inkBlack);
            Font footerFont = FontFactory.getFont(FontFactory.HELVETICA, 8, mutedInk);

            // Top brand accent strip (#C93B2B Bistro Vermilion)
            PdfPTable accentBar = new PdfPTable(1);
            accentBar.setWidthPercentage(100);
            accentBar.setSpacingAfter(14);
            PdfPCell barCell = new PdfPCell(new Phrase(""));
            barCell.setFixedHeight(5f);
            barCell.setBackgroundColor(vermilion);
            barCell.setBorder(Rectangle.NO_BORDER);
            accentBar.addCell(barCell);
            doc.add(accentBar);

            Paragraph title = new Paragraph("KopiNusa — Sales & Profit Report (HPP)", titleFont);
            title.setSpacingAfter(4);
            doc.add(title);

            String generatedWib = ZonedDateTime.now(DashboardAnalyticsUseCase.WIB_ZONE).format(WIB_DATETIME_FMT);
            Paragraph meta = new Paragraph(
                    String.format("Scope: %s   |   Period: %s to %s (WIB)   |   Currency: IDR",
                            summary.branchName(),
                            summary.fromDate().format(WIB_DATE_FMT),
                            summary.toDate().format(WIB_DATE_FMT)),
                    subtitleFont
            );
            meta.setSpacingAfter(16);
            doc.add(meta);

            // KPI Summary
            doc.add(sectionTitle("1. Profit & Margin Summary", sectionFont));
            PdfPTable kpiTable = new PdfPTable(new float[]{2.6f, 1.9f});
            kpiTable.setWidthPercentage(100);
            kpiTable.setSpacingAfter(16);
            addPdfHeaderRow(kpiTable, headerFont, inkBlack,
                    new String[]{"Metric", "Value"},
                    new int[]{Element.ALIGN_LEFT, Element.ALIGN_RIGHT});
            KpiMetrics k = summary.kpis();
            addPdfKeyValueRow(kpiTable, boldBodyFont, bodyFont, "Total Revenue (Omzet)", formatIdr(k.totalRevenue()), false, rowTint, borderLight);
            addPdfKeyValueRow(kpiTable, boldBodyFont, bodyFont, "Net Sales (Before Service & PB1)", formatIdr(k.netSales()), true, rowTint, borderLight);
            addPdfKeyValueRow(kpiTable, boldBodyFont, bodyFont, "Service Charge & PB1 (10%)", formatIdr(k.totalServiceCharge() + k.totalTaxAmount()), false, rowTint, borderLight);
            addPdfKeyValueRow(kpiTable, boldBodyFont, bodyFont, "Total HPP (COGS)", formatIdr(k.totalHpp()), true, rowTint, borderLight);
            addPdfKeyValueRow(kpiTable, boldBodyFont, bodyFont, "Gross Profit (Laba Kotor)", formatIdr(k.grossProfit()), false, rowTint, borderLight);
            addPdfKeyValueRow(kpiTable, boldBodyFont, bodyFont, "Gross Margin (%)", String.format(Locale.US, "%.1f%%", k.grossMarginPercent()), true, rowTint, borderLight);
            addPdfKeyValueRow(kpiTable, boldBodyFont, bodyFont, "Total Paid Transactions", String.valueOf(k.totalTransactions()), false, rowTint, borderLight);
            addPdfKeyValueRow(kpiTable, boldBodyFont, bodyFont, "Average Order Value (AOV)", formatIdr(k.averageOrderValue()), true, rowTint, borderLight);
            doc.add(kpiTable);

            // Branch Breakdown
            doc.add(sectionTitle("2. Branch Breakdown", sectionFont));
            PdfPTable branchTable = new PdfPTable(new float[]{2.2f, 0.8f, 1.8f, 1.6f, 1.8f, 1f});
            branchTable.setWidthPercentage(100);
            branchTable.setSpacingAfter(16);
            addPdfHeaderRow(branchTable, headerFont, inkBlack,
                    new String[]{"Branch", "Tx", "Revenue", "HPP", "Gross Profit", "Margin"},
                    new int[]{Element.ALIGN_LEFT, Element.ALIGN_RIGHT, Element.ALIGN_RIGHT, Element.ALIGN_RIGHT, Element.ALIGN_RIGHT, Element.ALIGN_RIGHT});
            int branchIdx = 0;
            for (BranchBreakdown b : summary.branchBreakdown()) {
                Color bg = (branchIdx++ % 2 == 1) ? rowTint : Color.WHITE;
                addPdfCell(branchTable, b.branchName(), bodyFont, Element.ALIGN_LEFT, bg, borderLight);
                addPdfCell(branchTable, String.valueOf(b.transactions()), bodyFont, Element.ALIGN_RIGHT, bg, borderLight);
                addPdfCell(branchTable, formatIdr(b.revenue()), bodyFont, Element.ALIGN_RIGHT, bg, borderLight);
                addPdfCell(branchTable, formatIdr(b.hpp()), bodyFont, Element.ALIGN_RIGHT, bg, borderLight);
                addPdfCell(branchTable, formatIdr(b.grossProfit()), bodyFont, Element.ALIGN_RIGHT, bg, borderLight);
                addPdfCell(branchTable, String.format(Locale.US, "%.1f%%", b.grossMarginPercent()), bodyFont, Element.ALIGN_RIGHT, bg, borderLight);
            }
            doc.add(branchTable);

            // Top Menu Items
            if (!summary.topItems().isEmpty()) {
                doc.add(sectionTitle("3. Top Menu Performance", sectionFont));
                PdfPTable menuTable = new PdfPTable(new float[]{2.4f, 0.8f, 1.7f, 1.5f, 1.7f, 1f});
                menuTable.setWidthPercentage(100);
                menuTable.setSpacingAfter(14);
                addPdfHeaderRow(menuTable, headerFont, inkBlack,
                        new String[]{"Menu Item", "Qty", "Revenue", "HPP", "Gross Profit", "Margin"},
                        new int[]{Element.ALIGN_LEFT, Element.ALIGN_RIGHT, Element.ALIGN_RIGHT, Element.ALIGN_RIGHT, Element.ALIGN_RIGHT, Element.ALIGN_RIGHT});
                int itemIdx = 0;
                for (MenuPerformance item : summary.topItems()) {
                    Color bg = (itemIdx++ % 2 == 1) ? rowTint : Color.WHITE;
                    addPdfCell(menuTable, item.productName(), bodyFont, Element.ALIGN_LEFT, bg, borderLight);
                    addPdfCell(menuTable, String.valueOf(item.qtySold()), bodyFont, Element.ALIGN_RIGHT, bg, borderLight);
                    addPdfCell(menuTable, formatIdr(item.revenue()), bodyFont, Element.ALIGN_RIGHT, bg, borderLight);
                    addPdfCell(menuTable, formatIdr(item.hpp()), bodyFont, Element.ALIGN_RIGHT, bg, borderLight);
                    addPdfCell(menuTable, formatIdr(item.grossProfit()), bodyFont, Element.ALIGN_RIGHT, bg, borderLight);
                    addPdfCell(menuTable, String.format(Locale.US, "%.1f%%", item.marginPercent()), bodyFont, Element.ALIGN_RIGHT, bg, borderLight);
                }
                doc.add(menuTable);
            }

            // Clean footer timestamp (Asia/Jakarta WIB)
            PdfPTable footerTable = new PdfPTable(1);
            footerTable.setWidthPercentage(100);
            footerTable.setSpacingBefore(8);
            PdfPCell footerCell = new PdfPCell(new Phrase(
                    "Generated by KopiNusa F&B POS  •  " + generatedWib + " (Asia/Jakarta)  •  Whole-integer IDR",
                    footerFont));
            footerCell.setBorder(Rectangle.TOP);
            footerCell.setBorderColorTop(borderLight);
            footerCell.setPaddingTop(8);
            footerCell.setHorizontalAlignment(Element.ALIGN_RIGHT);
            footerTable.addCell(footerCell);
            doc.add(footerTable);

            doc.close();
            return out.toByteArray();
        } catch (IOException ex) {
            throw new IllegalStateException("Failed to generate PDF profit report", ex);
        }
    }

    private void writeSummarySheet(
            Workbook wb,
            DashboardSummaryData summary,
            CellStyle titleStyle,
            CellStyle headerStyle,
            CellStyle idrStyle,
            CellStyle percentStyle
    ) {
        Sheet sheet = wb.createSheet("Summary");
        int r = 0;

        Row titleRow = sheet.createRow(r++);
        Cell titleCell = titleRow.createCell(0);
        titleCell.setCellValue("KopiNusa — Sales & Profit Report (WIB)");
        titleCell.setCellStyle(titleStyle);

        Row metaRow = sheet.createRow(r++);
        metaRow.createCell(0).setCellValue("Branch Scope: " + summary.branchName());
        metaRow.createCell(1).setCellValue("Period (WIB): " + summary.fromDate() + " to " + summary.toDate());
        r++;

        Row kpiHeader = sheet.createRow(r++);
        createStyledCell(kpiHeader, 0, "Metric", headerStyle);
        createStyledCell(kpiHeader, 1, "Value", headerStyle);

        KpiMetrics k = summary.kpis();
        r = addIdrMetricRow(sheet, r, "Total Revenue (Omzet)", k.totalRevenue(), idrStyle);
        r = addIdrMetricRow(sheet, r, "Net Sales (Before Service & PB1)", k.netSales(), idrStyle);
        r = addIdrMetricRow(sheet, r, "Total HPP (COGS)", k.totalHpp(), idrStyle);
        r = addIdrMetricRow(sheet, r, "Gross Profit (Laba Kotor)", k.grossProfit(), idrStyle);

        Row marginRow = sheet.createRow(r++);
        marginRow.createCell(0).setCellValue("Gross Margin (%)");
        Cell mCell = marginRow.createCell(1);
        mCell.setCellValue(k.grossMarginPercent());
        mCell.setCellStyle(percentStyle);

        Row txRow = sheet.createRow(r++);
        txRow.createCell(0).setCellValue("Total Paid Transactions");
        txRow.createCell(1).setCellValue(k.totalTransactions());

        r = addIdrMetricRow(sheet, r, "Average Order Value (AOV)", k.averageOrderValue(), idrStyle);
        r++;

        Row brHeader = sheet.createRow(r++);
        String[] brCols = {"Branch Code", "Branch Name", "Transactions", "Revenue (IDR)", "HPP (IDR)", "Gross Profit (IDR)", "Margin (%)"};
        for (int c = 0; c < brCols.length; c++) {
            createStyledCell(brHeader, c, brCols[c], headerStyle);
        }

        for (BranchBreakdown b : summary.branchBreakdown()) {
            Row row = sheet.createRow(r++);
            row.createCell(0).setCellValue(b.branchCode());
            row.createCell(1).setCellValue(b.branchName());
            row.createCell(2).setCellValue(b.transactions());
            createIdrCell(row, 3, b.revenue(), idrStyle);
            createIdrCell(row, 4, b.hpp(), idrStyle);
            createIdrCell(row, 5, b.grossProfit(), idrStyle);
            Cell pCell = row.createCell(6);
            pCell.setCellValue(b.grossMarginPercent());
            pCell.setCellStyle(percentStyle);
        }

        for (int c = 0; c < 7; c++) {
            sheet.autoSizeColumn(c);
        }
    }

    private void writeDailyTrendSheet(
            Workbook wb,
            List<DailyProfitPoint> dailyTrend,
            CellStyle headerStyle,
            CellStyle idrStyle,
            CellStyle percentStyle
    ) {
        Sheet sheet = wb.createSheet("Daily Trend (WIB)");
        Row header = sheet.createRow(0);
        String[] cols = {"Date (WIB)", "Transactions", "Revenue (IDR)", "HPP (IDR)", "Gross Profit (IDR)", "Margin (%)"};
        for (int c = 0; c < cols.length; c++) {
            createStyledCell(header, c, cols[c], headerStyle);
        }

        int r = 1;
        for (DailyProfitPoint pt : dailyTrend) {
            Row row = sheet.createRow(r++);
            row.createCell(0).setCellValue(pt.date().format(WIB_DATE_FMT));
            row.createCell(1).setCellValue(pt.transactions());
            createIdrCell(row, 2, pt.revenue(), idrStyle);
            createIdrCell(row, 3, pt.hpp(), idrStyle);
            createIdrCell(row, 4, pt.grossProfit(), idrStyle);
            Cell pCell = row.createCell(5);
            pCell.setCellValue(ProfitAnalyticsCalculator.computeMarginPercent(pt.revenue(), pt.grossProfit()));
            pCell.setCellStyle(percentStyle);
        }

        for (int c = 0; c < cols.length; c++) {
            sheet.autoSizeColumn(c);
        }
    }

    private void writeTransactionsSheet(
            Workbook wb,
            ReportBundle bundle,
            CellStyle headerStyle,
            CellStyle idrStyle
    ) {
        Sheet sheet = wb.createSheet("Paid Transactions");
        Row header = sheet.createRow(0);
        String[] cols = {
                "Order Number", "Paid At (WIB)", "Branch", "Order Type",
                "Payment", "Subtotal (IDR)", "Discount (IDR)", "Service (IDR)",
                "PB1 10% (IDR)", "Grand Total (IDR)", "HPP (IDR)", "Gross Profit (IDR)"
        };
        for (int c = 0; c < cols.length; c++) {
            createStyledCell(header, c, cols[c], headerStyle);
        }

        int r = 1;
        for (Order o : bundle.paidOrders()) {
            Row row = sheet.createRow(r++);
            Instant ts = o.paidAt() != null ? o.paidAt() : o.createdAt();
            String paidWib = ts != null ? ts.atZone(DashboardAnalyticsUseCase.WIB_ZONE).format(WIB_DATETIME_FMT) : "-";
            long hpp = ProfitAnalyticsCalculator.computeOrderHpp(o);
            long gp = o.grandTotal() - hpp;

            row.createCell(0).setCellValue(o.orderNumber());
            row.createCell(1).setCellValue(paidWib);
            row.createCell(2).setCellValue(bundle.branchNamesById().getOrDefault(o.branchId(), o.branchId().toString()));
            row.createCell(3).setCellValue(o.orderType().name());
            row.createCell(4).setCellValue(o.paymentMethod() != null ? o.paymentMethod().name() : "-");
            createIdrCell(row, 5, o.subtotal(), idrStyle);
            createIdrCell(row, 6, o.discountAmount(), idrStyle);
            createIdrCell(row, 7, o.serviceCharge(), idrStyle);
            createIdrCell(row, 8, o.taxAmount(), idrStyle);
            createIdrCell(row, 9, o.grandTotal(), idrStyle);
            createIdrCell(row, 10, hpp, idrStyle);
            createIdrCell(row, 11, gp, idrStyle);
        }

        for (int c = 0; c < cols.length; c++) {
            sheet.autoSizeColumn(c);
        }
    }

    private static int addIdrMetricRow(Sheet sheet, int rowIdx, String label, long value, CellStyle idrStyle) {
        Row row = sheet.createRow(rowIdx);
        row.createCell(0).setCellValue(label);
        createIdrCell(row, 1, value, idrStyle);
        return rowIdx + 1;
    }

    private static void createStyledCell(Row row, int col, String value, CellStyle style) {
        Cell cell = row.createCell(col);
        cell.setCellValue(value);
        cell.setCellStyle(style);
    }

    private static void createIdrCell(Row row, int col, long value, CellStyle idrStyle) {
        Cell cell = row.createCell(col);
        cell.setCellValue(value);
        cell.setCellStyle(idrStyle);
    }

    private static Paragraph sectionTitle(String text, Font font) {
        Paragraph p = new Paragraph(text, font);
        p.setSpacingAfter(6);
        return p;
    }

    private static void addPdfHeaderRow(
            PdfPTable table,
            Font headerFont,
            Color headerBg,
            String[] headers,
            int[] alignments
    ) {
        for (int i = 0; i < headers.length; i++) {
            PdfPCell cell = new PdfPCell(new Phrase(headers[i], headerFont));
            cell.setBackgroundColor(headerBg);
            cell.setBorderColor(headerBg);
            cell.setHorizontalAlignment(alignments[i]);
            cell.setPaddingTop(7);
            cell.setPaddingBottom(7);
            cell.setPaddingLeft(8);
            cell.setPaddingRight(8);
            table.addCell(cell);
        }
    }

    private static void addPdfKeyValueRow(
            PdfPTable table,
            Font keyFont,
            Font valFont,
            String key,
            String value,
            boolean tinted,
            Color rowTint,
            Color borderLight
    ) {
        Color bg = tinted ? rowTint : Color.WHITE;
        addPdfCell(table, key, keyFont, Element.ALIGN_LEFT, bg, borderLight);
        addPdfCell(table, value, valFont, Element.ALIGN_RIGHT, bg, borderLight);
    }

    private static void addPdfCell(
            PdfPTable table,
            String text,
            Font font,
            int align,
            Color background,
            Color borderLight
    ) {
        PdfPCell cell = new PdfPCell(new Phrase(text, font));
        cell.setHorizontalAlignment(align);
        cell.setBackgroundColor(background);
        cell.setBorderColor(borderLight);
        cell.setPaddingTop(6);
        cell.setPaddingBottom(6);
        cell.setPaddingLeft(8);
        cell.setPaddingRight(8);
        table.addCell(cell);
    }

    private static String formatIdr(long amount) {
        NumberFormat nf = NumberFormat.getInstance(ID_LOCALE);
        return "Rp " + nf.format(amount);
    }
}
