package in.fabritrack.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import in.fabritrack.model.Customer;
import in.fabritrack.model.Payment;
import in.fabritrack.model.Quotation;
import in.fabritrack.repo.CustomerRepository;
import in.fabritrack.repo.PaymentRepository;
import in.fabritrack.repo.QuotationRepository;
import java.math.BigDecimal;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;

@SpringBootTest(properties = {
    "ADMIN_PASSWORD=test-admin-password",
    "spring.security.oauth2.client.registration.google.client-id=test-client-id",
    "spring.security.oauth2.client.registration.google.client-secret=test-client-secret",
    "spring.datasource.url=jdbc:h2:mem:payment-concurrency;DB_CLOSE_DELAY=-1;LOCK_TIMEOUT=10000",
    "spring.jpa.hibernate.ddl-auto=create-drop",
    "fabritrack.aws.s3.enabled=false"
})
class ApiControllerPaymentConcurrencyIntegrationTest {

    @Autowired
    private ApiController apiController;

    @Autowired
    private QuotationRepository quotations;

    @Autowired
    private PaymentRepository payments;

    @Autowired
    private CustomerRepository customers;

    @Autowired
    private PlatformTransactionManager transactionManager;

    private TransactionTemplate transactions;

    @BeforeEach
    void setUpTransactionTemplate() {
        transactions = new TransactionTemplate(transactionManager);
        transactions.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }

    @Test
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    void concurrentPaymentsCannotExceedQuotationTotal() throws Exception {
        Long quotationId = transactions.execute(status -> {
            Quotation quotation = new Quotation();
            quotation.customerName = "Concurrent Payment Customer";
            quotation.workDescription = "Payment race test";
            quotation.quantity = 1;
            quotation.unitRate = new BigDecimal("100.00");
            quotation.totalAmount = new BigDecimal("100.00");
            return quotations.saveAndFlush(quotation).id;
        });

        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService executor = Executors.newFixedThreadPool(2);

        try {
            Future<PaymentAttempt> first = executor.submit(() -> attemptPayment(quotationId, ready, start));
            Future<PaymentAttempt> second = executor.submit(() -> attemptPayment(quotationId, ready, start));

            assertTrue(ready.await(5, TimeUnit.SECONDS), "Both payment requests should be ready");
            start.countDown();

            PaymentAttempt firstResult = first.get(10, TimeUnit.SECONDS);
            PaymentAttempt secondResult = second.get(10, TimeUnit.SECONDS);

            long successfulPayments = java.util.stream.Stream.of(firstResult, secondResult)
                .filter(result -> result.payment() != null)
                .count();
            long rejectedPayments = java.util.stream.Stream.of(firstResult, secondResult)
                .filter(result -> result.statusCode() == 409)
                .count();

            assertEquals(1, successfulPayments,
                "Only one concurrent payment should fit within the quotation balance");
            assertEquals(1, rejectedPayments,
                "The other concurrent payment should be rejected as exceeding the balance");
            assertEquals(new BigDecimal("60.00"),
                payments.findByQuotationId(quotationId).stream()
                    .map(payment -> payment.amount)
                    .reduce(BigDecimal.ZERO, BigDecimal::add));
            assertEquals(1, payments.findByQuotationId(quotationId).size());
        } finally {
            start.countDown();
            executor.shutdownNow();
            assertTrue(executor.awaitTermination(5, TimeUnit.SECONDS),
                "Payment concurrency test executor should shut down");
        }
    }

    @Test
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    void concurrentQuotationUpdateAndPaymentPreserveOutstandingBalance() throws Exception {
        Long quotationId = transactions.execute(status -> {
            Customer customer = new Customer();
            customer.fullName = "Quotation Race Customer";
            customer.email = "quotation-race@example.test";
            customer.phone = "1234567890";
            customer.passwordHash = "test-password-hash";
            customer = customers.saveAndFlush(customer);

            Quotation quotation = new Quotation();
            quotation.customerId = customer.id;
            quotation.customerName = customer.fullName;
            quotation.workDescription = "Quotation update race test";
            quotation.quantity = 1;
            quotation.unitRate = new BigDecimal("100.00");
            quotation.totalAmount = new BigDecimal("100.00");
            return quotations.saveAndFlush(quotation).id;
        });

        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService executor = Executors.newFixedThreadPool(2);

        try {
            Future<OperationAttempt> update = executor.submit(() -> attemptQuotationUpdate(quotationId, ready, start));
            Future<PaymentAttempt> payment = executor.submit(() -> attemptPayment(quotationId, ready, start));

            assertTrue(ready.await(5, TimeUnit.SECONDS), "Both operations should be ready");
            start.countDown();

            OperationAttempt updateResult = update.get(10, TimeUnit.SECONDS);
            PaymentAttempt paymentResult = payment.get(10, TimeUnit.SECONDS);

            assertEquals(1, (updateResult.succeeded() ? 1 : 0) + (paymentResult.payment() != null ? 1 : 0),
                "Exactly one conflicting operation should succeed");
            assertEquals(1, (updateResult.statusCode() == 409 ? 1 : 0) + (paymentResult.statusCode() == 409 ? 1 : 0),
                "The operation that would violate the balance must be rejected");

            Quotation persisted = quotations.findById(quotationId).orElseThrow();
            BigDecimal totalPaid = payments.findByQuotationId(quotationId).stream()
                .map(item -> item.amount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
            assertTrue(totalPaid.compareTo(persisted.totalAmount) <= 0,
                "Recorded payments must never exceed the persisted quotation total");
            if (updateResult.succeeded()) {
                assertEquals(new BigDecimal("50.00"), persisted.totalAmount);
                assertEquals(BigDecimal.ZERO.setScale(2), totalPaid);
            } else {
                assertEquals(new BigDecimal("100.00"), persisted.totalAmount);
                assertEquals(new BigDecimal("60.00"), totalPaid);
            }
        } finally {
            start.countDown();
            executor.shutdownNow();
            assertTrue(executor.awaitTermination(5, TimeUnit.SECONDS),
                "Quotation race test executor should shut down");
        }
    }

    private OperationAttempt attemptQuotationUpdate(Long quotationId, CountDownLatch ready, CountDownLatch start) {
        ready.countDown();
        try {
            if (!start.await(5, TimeUnit.SECONDS)) {
                throw new AssertionError("Timed out waiting to start quotation update");
            }
            Quotation input = new Quotation();
            input.customerId = customers.findByEmailIgnoreCase("quotation-race@example.test")
                .orElseThrow().id;
            input.customerName = "Quotation Race Customer";
            input.workDescription = "Reduced quotation total";
            input.quantity = 1;
            input.unitRate = new BigDecimal("50.00");
            return new OperationAttempt(apiController.updateQuotation(quotationId, input) != null, 0);
        } catch (ResponseStatusException exception) {
            return new OperationAttempt(false, exception.getStatusCode().value());
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new AssertionError("Interrupted while starting quotation update", exception);
        }
    }

    private record OperationAttempt(boolean succeeded, int statusCode) {
    }

    private PaymentAttempt attemptPayment(Long quotationId, CountDownLatch ready, CountDownLatch start) {
        ready.countDown();
        try {
            if (!start.await(5, TimeUnit.SECONDS)) {
                throw new AssertionError("Timed out waiting to start concurrent payment request");
            }
            Payment input = new Payment();
            input.quotationId = quotationId;
            input.amount = new BigDecimal("60.00");
            input.method = "UPI";
            return new PaymentAttempt(apiController.recordPayment(input), 0);
        } catch (ResponseStatusException exception) {
            return new PaymentAttempt(null, exception.getStatusCode().value());
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new AssertionError("Interrupted while starting concurrent payment request", exception);
        }
    }

    private record PaymentAttempt(Payment payment, int statusCode) {
    }
}
