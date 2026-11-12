package rs.tabllo.domain.strategy;
import rs.tabllo.domain.*;
import rs.tabllo.domain.command.TaskCommand;
public interface TaskPermissionStrategy {
    void check(Long actorId, Task task, TaskCommand command);
    static TaskPermissionStrategy forRole(Role role) {
        return role == Role.CREATOR ? new CreatorPermission() : new MemberPermission();
    }
}
