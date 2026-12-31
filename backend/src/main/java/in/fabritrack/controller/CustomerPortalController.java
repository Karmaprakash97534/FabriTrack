package in.fabritrack.controller;

import in.fabritrack.model.*;
import in.fabritrack.repo.*;
import in.fabritrack.service.PasswordResetEmailService;
import org.springframework.transaction.annotation.Transactional;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.HexFormat;
import org.springframework.http.HttpStatus;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import jakarta.servlet.http.HttpSession;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.time.format.DateTimeFormatter;
import com.lowagie.text.Document;
import com.lowagie.text.Font;
import com.lowagie.text.FontFactory;
import com.lowagie.text.Paragraph;
import com.lowagie.text.Element;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import org.springframework.http.HttpHeaders;
import java.util.*;
import java.nio.charset.StandardCharsets;

@RestController
@RequestMapping("/api/customer")
public class CustomerPortalController {
    private static final String SESSION_CUSTOMER_ID = "FABRITRACK_CUSTOMER_ID";
    private final CustomerRepository customers;
    private final EnquiryRepository enquiries;
    private final ProjectRepository projects;
    private final QuotationRepository quotations;
    private final ProjectUpdateRepository projectUpdates;
    private final CustomerFeedbackRepository feedback;
    private final PaymentRepository payments;
    private final PasswordEncoder passwordEncoder;
    private final PasswordResetTokenRepository passwordResetTokens;
    private final PasswordResetEmailService passwordResetEmailService;
    private static final SecureRandom RESET_RANDOM = new SecureRandom();

    @Autowired
    public CustomerPortalController(CustomerRepository customers, EnquiryRepository enquiries,
            ProjectRepository projects, QuotationRepository quotations, ProjectUpdateRepository projectUpdates, CustomerFeedbackRepository feedback, PaymentRepository payments, PasswordEncoder passwordEncoder,
            PasswordResetTokenRepository passwordResetTokens, PasswordResetEmailService passwordResetEmailService) {
        this.customers = customers; this.enquiries = enquiries; this.projects = projects;
        this.quotations = quotations; this.projectUpdates=projectUpdates; this.feedback=feedback; this.payments=payments; this.passwordEncoder = passwordEncoder;
        this.passwordResetTokens = passwordResetTokens; this.passwordResetEmailService = passwordResetEmailService;
    }

    // Backwards-compatible constructor for existing focused controller unit tests.
    public CustomerPortalController(CustomerRepository customers, EnquiryRepository enquiries,
            ProjectRepository projects, QuotationRepository quotations, ProjectUpdateRepository projectUpdates,
            CustomerFeedbackRepository feedback, PaymentRepository payments, PasswordEncoder passwordEncoder) {
        this(customers, enquiries, projects, quotations, projectUpdates, feedback, payments,
                passwordEncoder, null, null);
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public Map<String,Object> register(@RequestBody Map<String,String> body, HttpSession session, HttpServletRequest request) {
        if (body == null)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Registration details are required");
        String name = clean(body.get("fullName"));
        String email = clean(body.get("email")).toLowerCase(Locale.ROOT);
        String phone = clean(body.get("phone"));
        String password = body.get("password");
        if (name.isBlank() || email.isBlank() || phone.isBlank() || password == null)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Name, email, phone and password are required");
        if (name.length() > 120 || email.length() > 180 || phone.length() > 25)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Name, email or phone exceeds the allowed length");
        if (!email.matches("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$"))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Enter a valid email address");
        if (password.length() < 8)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Password must contain at least 8 characters");
        if (password.length() > 72 || password.getBytes(StandardCharsets.UTF_8).length > 72)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Password must not exceed 72 UTF-8 bytes");
        if (customers.existsByEmailIgnoreCase(email))
            throw new ResponseStatusException(HttpStatus.CONFLICT, "An account with this email already exists");
        Customer customer = new Customer();
        customer.fullName = name; customer.email = email; customer.phone = phone;
        customer.passwordHash = passwordEncoder.encode(password);
        customers.save(customer);
        request.changeSessionId();
        session.setAttribute(SESSION_CUSTOMER_ID, customer.id);
        return customerView(customer);
    }

    @PostMapping("/login")
    public Map<String,Object> login(@RequestBody Map<String,String> body, HttpSession session, HttpServletRequest request) {
        if (body == null)
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid email or password");
        String email = clean(body.get("email")).toLowerCase(Locale.ROOT);
        String password = body.get("password");
        if (email.length() > 180 || password == null || password.length() > 72
                || password.getBytes(StandardCharsets.UTF_8).length > 72)
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid email or password");
        Customer customer = customers.findByEmailIgnoreCase(email)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid email or password"));
        if (password == null || !passwordEncoder.matches(password, customer.passwordHash))
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid email or password");
        request.changeSessionId();
        session.setAttribute(SESSION_CUSTOMER_ID, customer.id);
        return customerView(customer);
    }

    @PostMapping("/forgot-password")
    @Transactional
    public Map<String,String> forgotPassword(@RequestBody Map<String,String> body) {
        String email = clean(body == null ? null : body.get("email")).toLowerCase(Locale.ROOT);
        // Always return the same response to prevent account enumeration.
        if (email.matches("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$") && email.length() <= 180) {
            customers.findByEmailIgnoreCase(email).ifPresent(customer -> {
                passwordResetTokens.deleteByCustomerId(customer.id);
                byte[] bytes = new byte[32];
                RESET_RANDOM.nextBytes(bytes);
                String rawToken = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
                PasswordResetToken token = new PasswordResetToken();
                token.customerId = customer.id;
                token.tokenHash = sha256(rawToken);
                token.expiresAt = LocalDateTime.now().plusMinutes(30);
                passwordResetTokens.save(token);
                try {
                    passwordResetEmailService.send(customer.email, rawToken);
                } catch (RuntimeException mailFailure) {
                    passwordResetTokens.delete(token);
                    // Do not reveal whether the address belongs to an account.
                    org.slf4j.LoggerFactory.getLogger(CustomerPortalController.class)
                        .error("Password reset email could not be sent; verify SMTP configuration.");
                }
            });
        }
        return Map.of("message", "If an account exists for that email, password reset instructions will be sent.");
    }

    @PostMapping("/reset-password")
    @Transactional
    public Map<String,String> resetPassword(@RequestBody Map<String,String> body, HttpServletRequest request) {
        String rawToken = clean(body == null ? null : body.get("token"));
        String password = body == null ? null : body.get("password");
        if (rawToken.isBlank() || rawToken.length() > 100 || password == null
                || password.length() < 8 || password.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                "Invalid reset link or password. Password must be 8-72 UTF-8 bytes.");
        }
        PasswordResetToken token = passwordResetTokens.findByTokenHashAndUsedAtIsNull(sha256(rawToken))
            .filter(t -> t.expiresAt != null && t.expiresAt.isAfter(LocalDateTime.now()))
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST,
                "This password reset link is invalid or expired. Request a new link."));
        Customer customer = customers.findById(token.customerId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid password reset link."));
        customer.passwordHash = passwordEncoder.encode(password);
        customers.save(customer);
        token.usedAt = LocalDateTime.now();
        passwordResetTokens.save(token);
        passwordResetTokens.deleteByCustomerId(customer.id);
        jakarta.servlet.http.HttpSession existingSession = request.getSession(false);
        if (existingSession != null) existingSession.invalidate();
        return Map.of("message", "Password reset successfully. Please sign in with your new password.");
    }

    private String sha256(String value) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                .digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (java.security.NoSuchAlgorithmException impossible) {
            throw new IllegalStateException("SHA-256 is unavailable", impossible);
        }
    }

    @PostMapping("/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void logout(HttpSession session) { session.invalidate(); }

    @GetMapping("/me")
    public Map<String,Object> me(HttpSession session) { return customerView(currentCustomer(session)); }

    @PutMapping("/profile")
    public Map<String,Object> updateProfile(@RequestBody Map<String,String> body, HttpSession session) {
        Customer customer = currentCustomer(session);
        if (body == null)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Profile details are required");
        String name = clean(body.get("fullName"));
        String phone = clean(body.get("phone"));
        if (name.isBlank() || phone.isBlank())
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Name and phone are required");
        if (name.length() > 120 || phone.length() > 25)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Name or phone is too long");
        customer.fullName = name; customer.phone = phone;
        customers.save(customer);
        return customerView(customer);
    }

    @GetMapping("/enquiries")
    public List<Enquiry> myEnquiries(HttpSession session) {
        Customer customer = currentCustomer(session);
        return enquiries.findByCustomerIdOrderByCreatedAtDesc(customer.id);
    }

    @GetMapping("/projects")
    public List<Project> myProjects(HttpSession session) {
        return projects.findByCustomerIdOrderByIdDesc(currentCustomer(session).id);
    }

    @GetMapping("/quotations")
    public List<Quotation> myQuotations(HttpSession session) {
        return quotations.findByCustomerIdOrderByCreatedAtDesc(currentCustomer(session).id);
    }

    @PostMapping("/quotations/{id}/decision")
    public Quotation decideOnQuotation(@PathVariable Long id, @RequestBody Map<String,String> body,
            HttpSession session) {
        Customer customer = currentCustomer(session);
        Quotation quotation = quotations.findById(id).orElseThrow(
            () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Quotation not found"));
        if (!Objects.equals(quotation.customerId, customer.id))
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Quotation not found");

        if (body == null || blank(body.get("decision")))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                "Decision must be APPROVED or REJECTED");
        String decision = clean(body.get("decision")).toUpperCase(Locale.ROOT);
        if (!Set.of("APPROVED", "REJECTED").contains(decision))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                "Decision must be APPROVED or REJECTED");
        if (!"SENT".equalsIgnoreCase(quotation.status))
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                "Only sent quotations can be approved or rejected");

        quotation.status = decision;
        return quotations.save(quotation);
    }


    @GetMapping("/payments")
    public List<Map<String,Object>> myPayments(HttpSession session) {
        Customer customer = currentCustomer(session);
        List<Quotation> ownQuotes = quotations.findByCustomerIdOrderByCreatedAtDesc(customer.id);
        List<Map<String,Object>> result = new ArrayList<>();
        for (Quotation quote : ownQuotes) {
            List<Payment> quotePayments = payments.findByQuotationId(quote.id);
            java.math.BigDecimal paid = quotePayments.stream().map(p -> p.amount)
                    .reduce(java.math.BigDecimal.ZERO, java.math.BigDecimal::add);
            java.math.BigDecimal total = quote.totalAmount == null ? java.math.BigDecimal.ZERO : quote.totalAmount;
            Map<String,Object> row = new LinkedHashMap<>();
            row.put("quotationId", quote.id);
            row.put("workDescription", quote.workDescription);
            row.put("totalAmount", total);
            row.put("paidAmount", paid);
            row.put("outstandingAmount", total.subtract(paid).max(java.math.BigDecimal.ZERO));
            row.put("payments", quotePayments.stream()
                    .sorted(Comparator.comparing((Payment p) -> p.paidAt, Comparator.nullsLast(Comparator.reverseOrder())))
                    .map(p -> {
                        Map<String,Object> item = new LinkedHashMap<>();
                        item.put("amount", p.amount); item.put("method", p.method);
                        item.put("reference", p.reference); item.put("paidAt", p.paidAt);
                        return item;
                    }).toList());
            result.add(row);
        }
        return result;
    }

    @GetMapping(value = "/quotations/{id}/pdf", produces = "application/pdf")
    public void downloadMyQuotation(@PathVariable Long id, HttpSession session, HttpServletResponse response) throws IOException {
        Customer customer = currentCustomer(session);
        Quotation q = quotations.findById(id).orElseThrow(
            () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Quotation not found"));
        if (!Objects.equals(q.customerId, customer.id))
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Quotation not found");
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
            PdfPTable table = new PdfPTable(2);
            table.setWidthPercentage(100);
            addPdfRow(table, "Customer", q.customerName, bold, normal);
            addPdfRow(table, "Work description", q.workDescription, bold, normal);
            addPdfRow(table, "Material", q.material, bold, normal);
            addPdfRow(table, "Quantity", String.valueOf(q.quantity), bold, normal);
            addPdfRow(table, "Unit rate", "INR " + q.unitRate, bold, normal);
            addPdfRow(table, "Total amount", "INR " + q.totalAmount, bold, normal);
            addPdfRow(table, "Status", q.status, bold, normal);
            document.add(table);
            document.add(new Paragraph("Final scope, taxes, delivery and payment terms are subject to written confirmation.", normal));
        } finally {
            if (document.isOpen()) document.close();
        }
    }

    private void addPdfRow(PdfPTable table, String label, String value, Font bold, Font normal) {
        table.addCell(new com.lowagie.text.Phrase(label == null ? "" : label, bold));
        table.addCell(new com.lowagie.text.Phrase(value == null ? "" : value, normal));
    }

    @PostMapping("/enquiries")
    @ResponseStatus(HttpStatus.CREATED)
    public Enquiry createEnquiry(@RequestBody Enquiry input, HttpSession session) {
        Customer customer = currentCustomer(session);
        if (input == null)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Enquiry details are required");
        if (blank(input.workType))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Work type is required");
        if (input.workType.length() > 100 || lengthExceeds(input.material, 80)
                || lengthExceeds(input.dimensions, 120) || lengthExceeds(input.location, 180)
                || lengthExceeds(input.notes, 2000))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "One or more enquiry fields exceed the allowed length");
        if (input.quantity != null && (input.quantity < 1 || input.quantity > 10000))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Quantity must be between 1 and 10000");
        Enquiry enquiry = new Enquiry();
        enquiry.customerId = customer.id; enquiry.customerName = customer.fullName; enquiry.phone = customer.phone;
        enquiry.workType = input.workType.trim(); enquiry.material = input.material; enquiry.dimensions = input.dimensions;
        enquiry.quantity = input.quantity == null || input.quantity < 1 ? 1 : input.quantity;
        enquiry.location = input.location; enquiry.installationRequired = input.installationRequired;
        enquiry.notes = input.notes; enquiry.status = "NEW";
        return enquiries.save(enquiry);
    }


    @GetMapping("/projects/{id}/updates")
    public List<ProjectUpdate> myProjectUpdates(@PathVariable Long id, HttpSession session) {
        Customer customer=currentCustomer(session);
        Project project=projects.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,"Project not found"));
        if(!Objects.equals(project.customerId,customer.id)) throw new ResponseStatusException(HttpStatus.NOT_FOUND,"Project not found");
        return projectUpdates.findByProjectIdOrderByCreatedAtDesc(id);
    }

    @GetMapping("/feedback")
    public List<CustomerFeedback> myFeedback(HttpSession session) {
        return feedback.findByCustomerIdOrderByCreatedAtDesc(currentCustomer(session).id);
    }

    @PostMapping("/feedback")
    @ResponseStatus(HttpStatus.CREATED)
    public CustomerFeedback submitFeedback(@RequestBody Map<String,Object> body, HttpSession session) {
        Customer customer=currentCustomer(session);
        if (body == null)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Feedback details are required");
        Object projectValue=body.get("projectId"), ratingValue=body.get("rating");
        if(!(projectValue instanceof Number) || !(ratingValue instanceof Number))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Project and rating are required");
        long projectId;
        int rating;
        try {
            java.math.BigDecimal projectNumber = new java.math.BigDecimal(projectValue.toString());
            java.math.BigDecimal ratingNumber = new java.math.BigDecimal(ratingValue.toString());
            projectId = projectNumber.longValueExact();
            rating = ratingNumber.intValueExact();
        } catch (NumberFormatException | ArithmeticException ex) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                "Project ID and rating must be whole numbers");
        }
        if(projectId < 1)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Project ID must be positive");
        if(rating<1 || rating>5)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Rating must be between 1 and 5");
        Object commentsValue = body.get("comments");
        if (commentsValue != null && !(commentsValue instanceof String))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Comments must be text");
        String comments = commentsValue == null ? "" : ((String) commentsValue).trim();
        if (comments.length() > 1500)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Feedback is too long");
        Project project=projects.findById(projectId).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,"Project not found"));
        if(!Objects.equals(project.customerId,customer.id)) throw new ResponseStatusException(HttpStatus.NOT_FOUND,"Project not found");
        if(!"COMPLETED".equalsIgnoreCase(project.status)) throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Feedback is available after project completion");
        if(feedback.existsByCustomerIdAndProjectId(customer.id,projectId))
            throw new ResponseStatusException(HttpStatus.CONFLICT,"Feedback already submitted for this project");
        CustomerFeedback item=new CustomerFeedback(); item.customerId=customer.id; item.projectId=projectId;
        item.rating=rating; item.comments=comments;
        return feedback.save(item);
    }

    private Customer currentCustomer(HttpSession session) {
        Object id = session.getAttribute(SESSION_CUSTOMER_ID);
        if (!(id instanceof Long customerId))
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Please sign in to your customer account");
        return customers.findById(customerId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Customer account not found"));
    }
    private Map<String,Object> customerView(Customer customer) {
        Map<String,Object> view = new LinkedHashMap<>();
        view.put("id", customer.id); view.put("fullName", customer.fullName);
        view.put("email", customer.email); view.put("phone", customer.phone);
        return view;
    }
    private String clean(String value) { return value == null ? "" : value.trim(); }
    private boolean blank(String value) { return value == null || value.trim().isEmpty(); }
    private boolean lengthExceeds(String value, int maximum) {
        return value != null && value.length() > maximum;
    }
}
