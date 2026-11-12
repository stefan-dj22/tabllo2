package rs.tabllo.infrastructure;
import java.util.*;
import org.springframework.data.jpa.repository.JpaRepository;
import rs.tabllo.domain.*;
public interface MembershipRepository extends JpaRepository<Membership, Long> {
    Optional<Membership> findByTableIdAndUserId(Long tableId, Long userId);
    List<Membership> findByUserId(Long userId);
    List<Membership> findByTableId(Long tableId);
    boolean existsByTableIdAndUserId(Long tableId, Long userId);
}
