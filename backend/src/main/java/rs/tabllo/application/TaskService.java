package rs.tabllo.application;

import static rs.tabllo.application.Views.*;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import rs.tabllo.domain.*;
import rs.tabllo.domain.command.*;
import rs.tabllo.domain.strategy.TaskPermissionStrategy;
import rs.tabllo.infrastructure.*;

@Service
@Transactional(readOnly = true)
public class TaskService {
  private final TaskRepository tasks;
  private final TaskListRepository lists;
  private final MembershipRepository members;
  private final TableService tables;
  private final ApplicationEventPublisher events;

  public TaskService(
      TaskRepository tasks,
      TaskListRepository lists,
      MembershipRepository members,
      TableService tables,
      ApplicationEventPublisher events) {
    this.tasks = tasks;
    this.lists = lists;
    this.members = members;
    this.tables = tables;
    this.events = events;
  }

  private Task load(Long tableId, Long taskId) {
    return tasks
        .findByIdAndTableId(taskId, tableId)
        .orElseThrow(() -> new DomainException(404, "Zadatak ne postoji na ovoj tabli."));
  }

  public TaskView current(Long tableId, Long taskId, Long actor) {
    tables.membership(tableId, actor);
    return TaskView.of(load(tableId, taskId));
  }

  @Transactional
  public TaskView create(
      Long tableId, Long actor, String title, Long assigneeId, Priority priority) {
    tables.requireCreator(tableId, actor);
    requireParticipant(tableId, assigneeId);
    var list = lists.findByTableIdAndPhase(tableId, Phase.TODO).orElseThrow();
    var t = tasks.saveAndFlush(new Task(tableId, list, title.strip(), assigneeId, priority));
    var view = TaskView.of(t);
    events.publishEvent(new TaskChanged(tableId, view));
    return view;
  }

  private void requireParticipant(Long tableId, Long assigneeId) {
    if (!members.existsByTableIdAndUserId(tableId, assigneeId))
      throw new DomainException(422, "Odgovorna osoba mora pripadati tabli.");
  }

  public TaskCommand moveCommand(Long tableId, Phase phase) {
    return new MoveTaskCommand(
        lists
            .findByTableIdAndPhase(tableId, phase)
            .orElseThrow(() -> new DomainException(422, "Lista ne postoji.")));
  }

  @Transactional
  public TaskView execute(
      Long tableId, Long taskId, Long actor, long expectedVersion, TaskCommand command) {
    var membership = tables.membership(tableId, actor);
    var task = load(tableId, taskId);
    TaskPermissionStrategy.forRole(membership.getRole()).check(actor, task, command);
    if (task.getVersion() != expectedVersion) throw new TaskConflict(TaskView.of(task));
    if (command instanceof ReassignTaskCommand reassign)
      requireParticipant(tableId, reassign.assigneeId());
    command.execute(task);
    tasks.flush(); // Hibernate UPDATE ... WHERE id=? AND version=? detects simultaneous writers.
    var view = TaskView.of(task);
    events.publishEvent(new TaskChanged(tableId, view));
    return view;
  }
}
