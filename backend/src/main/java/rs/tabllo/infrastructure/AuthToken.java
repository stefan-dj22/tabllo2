package rs.tabllo.infrastructure;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@jakarta.persistence.Table(name = "auth_tokens")
public class AuthToken {
  @Id private String digest;
  private Long userId;
  private Instant expiresAt;

  protected AuthToken() {}

  public AuthToken(String digest, Long userId, Instant expiresAt) {
    this.digest = digest;
    this.userId = userId;
    this.expiresAt = expiresAt;
  }

  public Long getUserId() {
    return userId;
  }

  public Instant getExpiresAt() {
    return expiresAt;
  }
}
