package rs.tabllo.domain.strategy;

import rs.tabllo.domain.Task;
import rs.tabllo.domain.command.TaskCommand;

public final class CreatorPermission implements TaskPermissionStrategy {
  public void check(Long actorId, Task task, TaskCommand command) {
    /* Creator may execute all task commands. */
  }
}
