package rs.tabllo.domain;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import rs.tabllo.domain.command.*;
import rs.tabllo.domain.state.TaskState;
import rs.tabllo.domain.strategy.*;

class TaskRulesTest {
  private Task task() {
    return new Task(1L, new TaskList(1L, Phase.TODO, 0), "Test", 2L, Priority.MEDIUM);
  }

  @ParameterizedTest
  @CsvSource({
    "TODO,IN_PROGRESS,true",
    "IN_PROGRESS,TODO,true",
    "IN_PROGRESS,DONE,true",
    "DONE,IN_PROGRESS,true",
    "TODO,DONE,false",
    "DONE,TODO,false",
    "TODO,TODO,false",
    "IN_PROGRESS,IN_PROGRESS,false",
    "DONE,DONE,false"
  })
  void everyTransition(Phase from, Phase to, boolean allowed) {
    if (allowed) assertDoesNotThrow(() -> TaskState.forPhase(from).checkTransition(to));
    else assertThrows(DomainException.class, () -> TaskState.forPhase(from).checkTransition(to));
  }

  @Test
  void strategiesCheckTheSameTask() {
    var t = task();
    var move = new MoveTaskCommand(new TaskList(1L, Phase.IN_PROGRESS, 1));
    assertDoesNotThrow(() -> new CreatorPermission().check(1L, t, move));
    assertDoesNotThrow(() -> new MemberPermission().check(2L, t, move));
    assertThrows(DomainException.class, () -> new MemberPermission().check(3L, t, move));
    var priority = new ChangePriorityCommand(Priority.HIGH);
    assertDoesNotThrow(() -> new CreatorPermission().check(1L, t, priority));
    assertThrows(DomainException.class, () -> new MemberPermission().check(2L, t, priority));
    assertThrows(
        DomainException.class,
        () -> new MemberPermission().check(2L, t, new ReassignTaskCommand(3L)));
  }

  @Test
  void executableCommandsDelegateToTask() {
    var t = task();
    TaskCommand move = new MoveTaskCommand(new TaskList(1L, Phase.IN_PROGRESS, 1));
    move.execute(t);
    assertEquals(Phase.IN_PROGRESS, t.getPhase());
    TaskCommand priority = new ChangePriorityCommand(Priority.HIGH);
    priority.execute(t);
    assertEquals(Priority.HIGH, t.getPriority());
    new ReassignTaskCommand(1L).execute(t);
    assertEquals(1L, t.getAssigneeId());
    new MoveTaskCommand(new TaskList(1L, Phase.DONE, 2)).execute(t);
    assertThrows(
        DomainException.class,
        () -> new MoveTaskCommand(new TaskList(1L, Phase.TODO, 0)).execute(t));
  }

  @Test
  void listMustBelongToTableAndCreationStartsInTodo() {
    assertThrows(
        DomainException.class, () -> task().moveTo(new TaskList(2L, Phase.IN_PROGRESS, 1)));
    assertThrows(
        DomainException.class,
        () -> new Task(1L, new TaskList(1L, Phase.DONE, 2), "Bad", 2L, Priority.LOW));
  }

  @Test
  void invitationCanBeAnsweredOnlyOnce() {
    var i = new Invitation(1L, 1L, 2L);
    i.respond(true);
    assertEquals(Invitation.Status.ACCEPTED, i.getStatus());
    assertThrows(DomainException.class, () -> i.respond(true));
  }
}
