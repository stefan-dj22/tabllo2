package rs.tabllo.domain;

import jakarta.persistence.*;

@Entity
@jakarta.persistence.Table(name = "invitations")
public class Invitation {
  public enum Status {
    PENDING,
    ACCEPTED,
    DECLINED
  }

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  private Long tableId;
  private Long senderId;
  private Long recipientId;

  @Enumerated(EnumType.STRING)
  private Status status;

  protected Invitation() {}

  public Invitation(Long tableId, Long senderId, Long recipientId) {
    this.tableId = tableId;
    this.senderId = senderId;
    this.recipientId = recipientId;
    status = Status.PENDING;
  }

  public Long getId() {
    return id;
  }

  public Long getTableId() {
    return tableId;
  }

  public Long getSenderId() {
    return senderId;
  }

  public Long getRecipientId() {
    return recipientId;
  }

  public Status getStatus() {
    return status;
  }

  public void respond(boolean accept) {
    if (status != Status.PENDING) throw new DomainException(409, "Poziv je već zatvoren.");
    status = accept ? Status.ACCEPTED : Status.DECLINED;
  }
}
