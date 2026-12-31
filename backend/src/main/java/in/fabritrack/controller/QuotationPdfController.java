package in.fabritrack.controller;

import com.lowagie.text.Document;
import com.lowagie.text.Font;
import com.lowagie.text.FontFactory;
import com.lowagie.text.Paragraph;
import com.lowagie.text.Element;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import in.fabritrack.model.Quotation;
import in.fabritrack.repo.QuotationRepository;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;

import java.io.IOException;
import java.time.format.DateTimeFormatter;

@RestController
@RequestMapping("/api/quotations")
public class QuotationPdfController {
    private final QuotationRepository quotations;

    public QuotationPdfController(QuotationRepository quotations) {
        this.quotations = quotations;
    }

    @GetMapping(value = "/{id}/pdf", produces = "application/pdf")
    public void downloadPdf(@PathVariable Long id, HttpServletResponse response) throws IOException {
        Quotation q = quotations.findById(id).orElseThrow(
            () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Quotation not found"));

        response.setContentType("application/pdf");
        response.setHeader(HttpHeaders.CONTENT_DISPOSITION,
            "attachment; filename=FabriTrack-Quotation-" + id + ".pdf");

        Document document = new Document();
        try {
            PdfWriter.getInstance(document, response.getOutputStream());
            document.open();

            Font heading = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 20);
            Font normal = FontFactory.getFont(FontFactory.HELVETICA, 11);
            Font bold = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 11);

            Paragraph title = new Paragraph("FabriTrack - Quotation", heading);
            title.setAlignment(Element.ALIGN_CENTER);
            document.add(title);
            document.add(new Paragraph("Quotation No: " + q.id, normal));
            document.add(new Paragraph("Date: " + (q.createdAt == null ? "N/A" :
                q.createdAt.format(DateTimeFormatter.ofPattern("dd-MM-yyyy HH:mm"))), normal));
            document.add(new Paragraph(" "));

            PdfPTable table = new PdfPTable(2);
            table.setWidthPercentage(100);
            table.setWidths(new float[]{1.2f, 2.8f});
            addRow(table, "Customer", q.customerName, bold, normal);
            addRow(table, "Vendor", q.supplierName, bold, normal);
            addRow(table, "Enquiry reference", q.enquiryId == null ? "N/A" : String.valueOf(q.enquiryId), bold, normal);
            addRow(table, "Work description", q.workDescription, bold, normal);
            addRow(table, "Material", q.material, bold, normal);
            addRow(table, "Quantity", String.valueOf(q.quantity), bold, normal);
            addRow(table, "Unit rate", "INR " + q.unitRate, bold, normal);
            addRow(table, "Total amount", "INR " + q.totalAmount, bold, normal);
            addRow(table, "Lead time (days)", q.leadTimeDays == null ? "Not specified" : String.valueOf(q.leadTimeDays), bold, normal);
            addRow(table, "Valid until", q.validUntil == null ? "Not specified" : q.validUntil.toString(), bold, normal);
            addRow(table, "Terms", q.terms, bold, normal);
            addRow(table, "Status", q.status, bold, normal);
            document.add(table);
            document.add(new Paragraph(" "));
            document.add(new Paragraph("Thank you for your enquiry.", normal));
            document.add(new Paragraph("Final scope, taxes, delivery and payment terms are subject to written confirmation.", normal));
        } finally {
            if (document.isOpen()) document.close();
        }
    }

    private void addRow(PdfPTable table, String label, String value, Font bold, Font normal) {
        table.addCell(new com.lowagie.text.Phrase(label == null ? "" : label, bold));
        table.addCell(new com.lowagie.text.Phrase(value == null ? "" : value, normal));
    }
}
