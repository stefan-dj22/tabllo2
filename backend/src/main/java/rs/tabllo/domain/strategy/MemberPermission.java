package rs.tabllo.domain.strategy;
import rs.tabllo.domain.*;
import rs.tabllo.domain.command.*;
public final class MemberPermission implements TaskPermissionStrategy {
    public void check(Long actorId, Task task, TaskCommand command) {
        if (!(command instanceof MoveTaskCommand) || !actorId.equals(task.getAssigneeId()))
            throw new DomainException(403, "Member može da pomera samo svoj zadatak.");
    }
}
