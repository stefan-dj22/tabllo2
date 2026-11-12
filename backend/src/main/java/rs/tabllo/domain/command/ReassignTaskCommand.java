package rs.tabllo.domain.command;

import rs.tabllo.domain.Task;

public record ReassignTaskCommand(Long assigneeId) implements TaskCommand {
  public void execute(Task task) {
    task.reassign(assigneeId);
  }
}
