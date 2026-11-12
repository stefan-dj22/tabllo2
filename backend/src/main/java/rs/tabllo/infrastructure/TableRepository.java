package rs.tabllo.infrastructure;
import java.util.*;
import org.springframework.data.jpa.repository.JpaRepository;
import rs.tabllo.domain.*;
public interface TableRepository extends JpaRepository<Table, Long> {
    
}
