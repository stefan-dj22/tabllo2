package rs.tabllo.api;

import static rs.tabllo.application.Views.*;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.security.Principal;
import java.util.List;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.web.bind.annotation.*;
import rs.tabllo.application.*;
import rs.tabllo.domain.*;
import rs.tabllo.domain.command.*;

@RestController
@RequestMapping("/api")
public class ApiController {
  private final AuthService auth;
  private final TableService tables;
  private final TaskService tasks;

  public ApiController(AuthService auth, TableService tables, TaskService tasks) {
    this.auth = auth;
    this.tables = tables;
    this.tasks = tasks;
  }

  private Long actor(Principal p) {
    return Long.valueOf(p.getName());
  }

  public record Credentials(
      @NotBlank @Email @Size(max = 254) String email, @NotBlank @Size(max = 100) String password) {}

  public record TableInput(@NotBlank @Size(max = 100) String name) {}

  public record Visibility(boolean visible) {}

  public record InviteInput(Long userId, @Email @Size(max = 254) String email) {}

  public record ResponseInput(boolean accept) {}

  public record CreateTask(
      @NotBlank @Size(max = 200) String title, @NotNull Long assigneeId, Priority priority) {}

  public record CommandInput(
      @NotBlank String type,
      @NotNull @PositiveOrZero Long version,
      Phase phase,
      Priority priority,
      Long assigneeId) {}

  @PostMapping("/auth/login")
  public AuthService.Login login(@Valid @RequestBody Credentials c) {
    return auth.login(c.email(), c.password());
  }

  @GetMapping("/auth/me")
  public UserView me(Principal p) {
    return auth.me(actor(p));
  }

  @PostMapping("/auth/logout")
  public void logout(@RequestHeader("Authorization") String bearer) {
    auth.logout(bearer);
  }

  @PutMapping("/me/visibility")
  public UserView visible(Principal p, @RequestBody Visibility v) {
    return tables.visibility(actor(p), v.visible());
  }

  @GetMapping("/directory")
  public List<UserView> directory(Principal p) {
    return tables.directory(actor(p));
  }

  @GetMapping("/tables")
  public List<TableSummary> home(Principal p) {
    return tables.home(actor(p));
  }

  @PostMapping("/tables")
  public TableSummary create(Principal p, @Valid @RequestBody TableInput input) {
    return tables.create(input.name(), actor(p));
  }

  @GetMapping("/tables/{id}")
  public TableView table(Principal p, @PathVariable Long id) {
    return tables.view(id, actor(p));
  }

  @GetMapping("/invitations")
  public List<InvitationView> pending(Principal p) {
    return tables.pending(actor(p));
  }

  @PostMapping("/tables/{id}/invitations")
  public void invite(Principal p, @PathVariable Long id, @Valid @RequestBody InviteInput input) {
    tables.invite(id, actor(p), input.userId(), input.email());
  }

  @PostMapping("/invitations/{id}/response")
  public void respond(Principal p, @PathVariable Long id, @RequestBody ResponseInput input) {
    tables.respond(id, actor(p), input.accept());
  }

  @PostMapping("/tables/{id}/tasks")
  public TaskView createTask(
      Principal p, @PathVariable Long id, @Valid @RequestBody CreateTask input) {
    return tasks.create(
        id,
        actor(p),
        input.title(),
        input.assigneeId(),
        input.priority() == null ? Priority.MEDIUM : input.priority());
  }

  @PostMapping("/tables/{tableId}/tasks/{taskId}/commands")
  public TaskView command(
      Principal p,
      @PathVariable Long tableId,
      @PathVariable Long taskId,
      @Valid @RequestBody CommandInput input) {
    tables.membership(tableId, actor(p));
    TaskCommand command =
        switch (input.type()) {
          case "MOVE" -> tasks.moveCommand(tableId, required(input.phase()));
          case "PRIORITY" -> new ChangePriorityCommand(required(input.priority()));
          case "ASSIGN" -> new ReassignTaskCommand(required(input.assigneeId()));
          default -> throw new DomainException(400, "Nepoznata komanda.");
        };
    try {
      return tasks.execute(tableId, taskId, actor(p), input.version(), command);
    } catch (OptimisticLockingFailureException ex) {
      // The failed service transaction has rolled back; this reads a fresh committed snapshot.
      throw new TaskConflict(tasks.current(tableId, taskId, actor(p)));
    }
  }

  private static <T> T required(T value) {
    if (value == null) throw new DomainException(400, "Nedostaje vrednost komande.");
    return value;
  }
}
