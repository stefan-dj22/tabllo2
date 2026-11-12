package rs.tabllo.domain;

import jakarta.persistence.*;
import rs.tabllo.domain.state.TaskState;

@Entity
@jakarta.persistence.Table(name = "tasks")
public class Task {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  private Long tableId;

  @ManyToOne(fetch = FetchType.EAGER, optional = false)
  @JoinColumn(name = "list_id")
  private TaskList list;

  private String title;
  private Long assigneeId;

  @Enumerated(EnumType.STRING)
  private Priority priority;

  @Version private long version;

  protected Task() {}

  public Task(Long tableId, TaskList list, String title, Long assigneeId, Priority priority) {
    if (!tableId.equals(list.getTableId()) || list.getPhase() != Phase.TODO)
      throw new DomainException(422, "Novi zadatak mora biti u To Do listi svoje table.");
    this.tableId = tableId;
    this.list = list;
    this.title = title;
    this.assigneeId = assigneeId;
    this.priority = priority;
  }

  public void moveTo(TaskList target) {
    if (!tableId.equals(target.getTableId()))
      throw new DomainException(422, "Lista pripada drugoj tabli.");
    TaskState.forPhase(list.getPhase()).checkTransition(target.getPhase());
    list = target;
  }

  public void changePriority(Priority priority) {
    if (this.priority == priority) throw new DomainException(422, "Prioritet je već postavljen.");
    this.priority = priority;
  }

  public void reassign(Long userId) {
    if (assigneeId.equals(userId)) throw new DomainException(422, "Osoba je već zadužena.");
    assigneeId = userId;
  }

  public Long getId() {
    return id;
  }

  public Long getTableId() {
    return tableId;
  }

  public TaskList getList() {
    return list;
  }

  public Phase getPhase() {
    return list.getPhase();
  }

  public String getTitle() {
    return title;
  }

  public Long getAssigneeId() {
    return assigneeId;
  }

  public Priority getPriority() {
    return priority;
  }

  public long getVersion() {
    return version;
  }
}
