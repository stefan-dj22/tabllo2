package rs.tabllo.application;

import java.util.List;
import rs.tabllo.domain.*;

public final class Views {
  private Views() {}

  public record UserView(Long id, String email, String name, boolean directoryVisible) {
    public static UserView of(AppUser u) {
      return new UserView(u.getId(), u.getEmail(), u.getName(), u.isDirectoryVisible());
    }
  }

  public record Participant(Long id, String name, Role role) {}

  public record TableSummary(Long id, String name, Role role) {}

  public record ListView(Long id, Phase phase, int position) {}

  public record TaskView(
      Long id,
      Long tableId,
      Long listId,
      String title,
      Long assigneeId,
      Priority priority,
      Phase phase,
      long version) {
    public static TaskView of(Task t) {
      return new TaskView(
          t.getId(),
          t.getTableId(),
          t.getList().getId(),
          t.getTitle(),
          t.getAssigneeId(),
          t.getPriority(),
          t.getPhase(),
          t.getVersion());
    }
  }

  public record TableView(
      Long id,
      String name,
      Role role,
      List<ListView> lists,
      List<Participant> participants,
      List<TaskView> tasks) {}

  public record InvitationView(Long id, Long tableId, String tableName, String senderName) {}

  public record TaskChanged(Long tableId, TaskView task) {}
}
