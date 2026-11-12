package rs.tabllo.infrastructure;
import java.util.*;
import org.springframework.data.jpa.repository.JpaRepository;
import rs.tabllo.domain.*;
public interface TaskListRepository extends JpaRepository<TaskList, Long> {
    List<TaskList> findByTableIdOrderByPosition(Long tableId);
    Optional<TaskList> findByTableIdAndPhase(Long tableId, Phase phase);
}
