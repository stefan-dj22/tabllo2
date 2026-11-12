package rs.tabllo.infrastructure;
import java.util.*;
import org.springframework.data.jpa.repository.JpaRepository;
import rs.tabllo.domain.*;
public interface TaskRepository extends JpaRepository<Task, Long> {
    List<Task> findByTableIdOrderById(Long tableId);
    Optional<Task> findByIdAndTableId(Long id, Long tableId);
}
