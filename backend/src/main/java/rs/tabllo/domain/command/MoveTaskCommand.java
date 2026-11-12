package rs.tabllo.domain.command;

import rs.tabllo.domain.*;

public record MoveTaskCommand(TaskList target) implements TaskCommand {
  public void execute(Task task) {
    task.moveTo(target);
  }
}
