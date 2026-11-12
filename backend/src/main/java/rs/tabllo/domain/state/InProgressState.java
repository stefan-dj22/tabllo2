package rs.tabllo.domain.state;

import rs.tabllo.domain.Phase;

public final class InProgressState implements TaskState {
  public boolean allows(Phase target) {
    return target == Phase.TODO || target == Phase.DONE;
  }
}
