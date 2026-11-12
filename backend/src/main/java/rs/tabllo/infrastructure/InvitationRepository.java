package rs.tabllo.infrastructure;

import java.util.*;
import org.springframework.data.jpa.repository.JpaRepository;
import rs.tabllo.domain.*;

public interface InvitationRepository extends JpaRepository<Invitation, Long> {
  List<Invitation> findByRecipientIdAndStatus(Long recipientId, Invitation.Status status);

  boolean existsByTableIdAndRecipientIdAndStatus(
      Long tableId, Long recipientId, Invitation.Status status);

  @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
  @org.springframework.data.jpa.repository.Query("select i from Invitation i where i.id = :id")
  Optional<Invitation> lockById(@org.springframework.data.repository.query.Param("id") Long id);
}
