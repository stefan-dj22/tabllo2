package rs.tabllo.domain.command;

import rs.tabllo.domain.Task;

public interface TaskCommand {
  void execute(Task task);
}
