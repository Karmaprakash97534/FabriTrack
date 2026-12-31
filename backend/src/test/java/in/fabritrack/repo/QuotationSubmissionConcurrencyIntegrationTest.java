package in.fabritrack.repo;

import in.fabritrack.model.EnquiryAssignment;
import in.fabritrack.model.Quotation;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

import static org.junit.jupiter.api.Assertions.*;

@DataJpaTest
class QuotationSubmissionConcurrencyIntegrationTest {
    private static final List<String> ACTIVE_STATUSES = List.of("DRAFT", "SENT", "APPROVED");

    @Autowired EnquiryAssignmentRepository assignments;
    @Autowired QuotationRepository quotations;
    @Autowired PlatformTransactionManager transactionManager;

    private ExecutorService executor;

    @AfterEach
    void shutDownExecutor() {
        if (executor != null) executor.shutdownNow();
    }

    @Test
    void concurrentSubmissionsForSameAssignmentCreateOnlyOneDraft() throws Exception {
        TransactionTemplate tx = new TransactionTemplate(transactionManager);
        tx.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        tx.executeWithoutResult(status -> {
            EnquiryAssignment assignment = new EnquiryAssignment();
            assignment.enquiryId = 4200L;
            assignment.supplierId = 1700L;
            assignment.status = "ASSIGNED";
            assignments.saveAndFlush(assignment);
        });

        CountDownLatch firstHasLock = new CountDownLatch(1);
        CountDownLatch secondIsStarting = new CountDownLatch(1);
        CountDownLatch releaseFirst = new CountDownLatch(1);
        executor = Executors.newFixedThreadPool(2);

        Future<Boolean> first = executor.submit(() ->
            submitWithinTransaction(tx, "first submission", true,
                firstHasLock, secondIsStarting, releaseFirst));
        assertTrue(firstHasLock.await(5, TimeUnit.SECONDS), "first transaction should acquire assignment lock");

        Future<Boolean> second = executor.submit(() ->
            submitWithinTransaction(tx, "second submission", false,
                firstHasLock, secondIsStarting, releaseFirst));
        assertTrue(secondIsStarting.await(5, TimeUnit.SECONDS), "second transaction should start");
        Thread.sleep(150);
        assertFalse(second.isDone(), "second transaction must wait for the first transaction's row lock");

        releaseFirst.countDown();
        assertTrue(first.get(5, TimeUnit.SECONDS), "first transaction should insert the quotation");
        assertFalse(second.get(5, TimeUnit.SECONDS), "second transaction should observe the committed active quotation");

        Long activeCount = tx.execute(status ->
            quotations.findAll().stream()
                .filter(q -> q.enquiryId.equals(4200L) && q.supplierId.equals(1700L)
                    && ACTIVE_STATUSES.contains(q.status))
                .count());
        assertEquals(1L, activeCount);
    }

    private boolean submitWithinTransaction(TransactionTemplate tx, String description,
            boolean holdLock, CountDownLatch firstHasLock,
            CountDownLatch secondIsStarting, CountDownLatch releaseFirst) {
        if (!holdLock) secondIsStarting.countDown();
        return tx.execute(status -> {
            assertTrue(assignments.findAssignedForUpdate(4200L, 1700L, "ASSIGNED").isPresent());
            if (holdLock) {
                firstHasLock.countDown();
                try {
                    if (!releaseFirst.await(5, TimeUnit.SECONDS)) {
                        throw new IllegalStateException("timed out waiting to release first transaction");
                    }
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    throw new IllegalStateException("concurrency test interrupted", e);
                }
            }
            boolean duplicate = quotations.existsByEnquiryIdAndSupplierIdAndStatusIn(
                4200L, 1700L, ACTIVE_STATUSES);
            if (duplicate) return false;

            Quotation quote = new Quotation();
            quote.enquiryId = 4200L;
            quote.supplierId = 1700L;
            quote.customerId = 900L;
            quote.customerName = "Concurrency test buyer";
            quote.supplierName = "Concurrency test vendor";
            quote.workDescription = description;
            quote.quantity = 1;
            quote.unitRate = new BigDecimal("100.00");
            quote.totalAmount = new BigDecimal("100.00");
            quote.leadTimeDays = 1;
            quote.status = "DRAFT";
            quote.createdAt = LocalDateTime.now();
            quotations.saveAndFlush(quote);
            return true;
        });
    }
}
