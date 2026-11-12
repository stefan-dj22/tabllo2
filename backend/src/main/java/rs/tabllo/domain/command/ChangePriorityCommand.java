package rs.tabllo.domain.command;

import rs.tabllo.domain.*;

public record ChangePriorityCommand(Priority priority) implements TaskCommand {
  public void execute(Task task) {
    task.changePriority(priority);
  }
}
