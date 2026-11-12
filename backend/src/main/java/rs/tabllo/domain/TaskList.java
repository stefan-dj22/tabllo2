package rs.tabllo.domain;

import jakarta.persistence.*;

@Entity
@jakarta.persistence.Table(name = "task_lists")
public class TaskList {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  private Long tableId;

  @Enumerated(EnumType.STRING)
  private Phase phase;

  private int position;

  protected TaskList() {}

  public TaskList(Long tableId, Phase phase, int position) {
    this.tableId = tableId;
    this.phase = phase;
    this.position = position;
  }

  public Long getId() {
    return id;
  }

  public Long getTableId() {
    return tableId;
  }

  public Phase getPhase() {
    return phase;
  }

  public int getPosition() {
    return position;
  }
}
