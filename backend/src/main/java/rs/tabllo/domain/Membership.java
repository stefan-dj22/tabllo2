package rs.tabllo.domain;

import jakarta.persistence.*;

@Entity
@jakarta.persistence.Table(name = "memberships")
public class Membership {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  private Long tableId;
  private Long userId;

  @Enumerated(EnumType.STRING)
  private Role role;

  protected Membership() {}

  public Membership(Long tableId, Long userId, Role role) {
    this.tableId = tableId;
    this.userId = userId;
    this.role = role;
  }

  public Long getTableId() {
    return tableId;
  }

  public Long getUserId() {
    return userId;
  }

  public Role getRole() {
    return role;
  }
}
