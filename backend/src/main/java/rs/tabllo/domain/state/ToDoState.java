package rs.tabllo.domain.state;

import rs.tabllo.domain.Phase;

public final class ToDoState implements TaskState {
  public boolean allows(Phase target) {
    return target == Phase.IN_PROGRESS;
  }
}
