package in.fabritrack.repo;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import in.fabritrack.model.Quotation;
import java.math.BigDecimal;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

@DataJpaTest(properties = {
    "spring.datasource.url=jdbc:h2:mem:quotation-lock-test;DB_CLOSE_DELAY=-1;LOCK_TIMEOUT=10000",
    "spring.jpa.hibernate.ddl-auto=create-drop"
})
class QuotationRepositoryLockIntegrationTest {

    @Autowired
    private QuotationRepository quotations;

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
    void secondTransactionWaitsUntilFirstTransactionReleasesQuotationLock() throws Exception {
        Long quotationId = transactions.execute(status -> {
            Quotation quotation = new Quotation();
            quotation.customerName = "Lock Test Customer";
            quotation.workDescription = "Concurrency test";
            quotation.quantity = 1;
            quotation.unitRate = new BigDecimal("100.00");
            quotation.totalAmount = new BigDecimal("100.00");
            return quotations.saveAndFlush(quotation).id;
        });

        CountDownLatch firstTransactionLocked = new CountDownLatch(1);
        CountDownLatch releaseFirstTransaction = new CountDownLatch(1);
        CountDownLatch secondTransactionStarted = new CountDownLatch(1);
        CountDownLatch secondTransactionLocked = new CountDownLatch(1);
        ExecutorService executor = Executors.newFixedThreadPool(2);

        try {
            Future<?> first = executor.submit(() -> transactions.execute(status -> {
                assertTrue(quotations.findByIdForUpdate(quotationId).isPresent());
                firstTransactionLocked.countDown();
                await(releaseFirstTransaction);
                return null;
            }));

            assertTrue(firstTransactionLocked.await(5, TimeUnit.SECONDS),
                "First transaction should acquire the quotation lock");

            Future<?> second = executor.submit(() -> transactions.execute(status -> {
                secondTransactionStarted.countDown();
                assertTrue(quotations.findByIdForUpdate(quotationId).isPresent());
                secondTransactionLocked.countDown();
                return null;
            }));

            assertTrue(secondTransactionStarted.await(5, TimeUnit.SECONDS),
                "Second transaction should start");
            assertFalse(secondTransactionLocked.await(300, TimeUnit.MILLISECONDS),
                "Second transaction must wait while the first transaction owns the lock");

            releaseFirstTransaction.countDown();
            first.get(5, TimeUnit.SECONDS);
            second.get(5, TimeUnit.SECONDS);
            assertTrue(secondTransactionLocked.await(1, TimeUnit.SECONDS),
                "Second transaction should acquire the lock after the first commits");
        } finally {
            releaseFirstTransaction.countDown();
            executor.shutdownNow();
            assertTrue(executor.awaitTermination(5, TimeUnit.SECONDS),
                "Concurrency test executor should shut down");
        }
    }

    private static void await(CountDownLatch latch) {
        try {
            if (!latch.await(5, TimeUnit.SECONDS)) {
                throw new AssertionError("Timed out waiting to release the first transaction");
            }
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new AssertionError("Interrupted while waiting for transaction release", exception);
        }
    }
}
