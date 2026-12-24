package in.fabritrack.repo;
import in.fabritrack.model.ErpExpense;
import org.springframework.data.jpa.repository.JpaRepository;
import java.time.LocalDate;
import java.util.List;
public interface ErpExpenseRepository extends JpaRepository<ErpExpense,Long> {
 List<ErpExpense> findByExpenseDateBetweenOrderByExpenseDateAsc(LocalDate from, LocalDate to);
}