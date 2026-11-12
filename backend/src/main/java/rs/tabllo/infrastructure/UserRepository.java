package rs.tabllo.infrastructure;
import java.util.*;
import org.springframework.data.jpa.repository.JpaRepository;
import rs.tabllo.domain.*;
public interface UserRepository extends JpaRepository<AppUser, Long> {
    Optional<AppUser> findByEmail(String email);
    List<AppUser> findByDirectoryVisibleTrueOrderByNameAsc();
}
