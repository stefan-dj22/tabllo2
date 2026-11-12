package rs.tabllo.domain.state;
import rs.tabllo.domain.*;
public interface TaskState {
    boolean allows(Phase target);
    default void checkTransition(Phase target) {
        if (!allows(target)) throw new DomainException(422, "Dozvoljeni su samo susedni prelazi.");
    }
    static TaskState forPhase(Phase phase) {
        return switch (phase) {
            case TODO -> new ToDoState();
            case IN_PROGRESS -> new InProgressState();
            case DONE -> new DoneState();
        };
    }
}
