package rs.tabllo.application;

import static rs.tabllo.application.Views.*;

import java.util.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import rs.tabllo.domain.*;
import rs.tabllo.infrastructure.*;

@Service
@Transactional(readOnly = true)
public class TableService {
  private final TableRepository tables;
  private final MembershipRepository memberships;
  private final TaskListRepository lists;
  private final TaskRepository tasks;
  private final UserRepository users;
  private final InvitationRepository invitations;

  public TableService(
      TableRepository tables,
      MembershipRepository memberships,
      TaskListRepository lists,
      TaskRepository tasks,
      UserRepository users,
      InvitationRepository invitations) {
    this.tables = tables;
    this.memberships = memberships;
    this.lists = lists;
    this.tasks = tasks;
    this.users = users;
    this.invitations = invitations;
  }

  public Membership membership(Long tableId, Long actor) {
    return memberships
        .findByTableIdAndUserId(tableId, actor)
        .orElseThrow(() -> new DomainException(403, "Nemate pristup ovoj tabli."));
  }

  public void requireCreator(Long tableId, Long actor) {
    if (membership(tableId, actor).getRole() != Role.CREATOR)
      throw new DomainException(403, "Radnja je dostupna samo Creator-u.");
  }

  public List<TableSummary> home(Long actor) {
    return memberships.findByUserId(actor).stream()
        .map(
            m -> {
              var t = tables.findById(m.getTableId()).orElseThrow();
              return new TableSummary(t.getId(), t.getName(), m.getRole());
            })
        .sorted(Comparator.comparing(TableSummary::id))
        .toList();
  }

  public TableView view(Long id, Long actor) {
    var m = membership(id, actor);
    var t = tables.findById(id).orElseThrow();
    var participants =
        memberships.findByTableId(id).stream()
            .map(
                member -> {
                  var u = users.findById(member.getUserId()).orElseThrow();
                  return new Participant(u.getId(), u.getName(), member.getRole());
                })
            .toList();
    return new TableView(
        id,
        t.getName(),
        m.getRole(),
        lists.findByTableIdOrderByPosition(id).stream()
            .map(l -> new ListView(l.getId(), l.getPhase(), l.getPosition()))
            .toList(),
        participants,
        tasks.findByTableIdOrderById(id).stream().map(TaskView::of).toList());
  }

  @Transactional
  public TableSummary create(String name, Long actor) {
    var t = tables.save(new rs.tabllo.domain.Table(name.strip(), actor));
    memberships.save(new Membership(t.getId(), actor, Role.CREATOR));
    for (var p : Phase.values()) lists.save(new TaskList(t.getId(), p, p.ordinal()));
    return new TableSummary(t.getId(), t.getName(), Role.CREATOR);
  }

  public List<UserView> directory(Long actor) {
    return users.findByDirectoryVisibleTrueOrderByNameAsc().stream()
        .filter(u -> !u.getId().equals(actor))
        .map(UserView::of)
        .toList();
  }

  @Transactional
  public UserView visibility(Long actor, boolean visible) {
    var u = users.findById(actor).orElseThrow();
    u.setDirectoryVisible(visible);
    return UserView.of(u);
  }

  public List<InvitationView> pending(Long actor) {
    return invitations.findByRecipientIdAndStatus(actor, Invitation.Status.PENDING).stream()
        .map(
            i ->
                new InvitationView(
                    i.getId(),
                    i.getTableId(),
                    tables.findById(i.getTableId()).orElseThrow().getName(),
                    users.findById(i.getSenderId()).orElseThrow().getName()))
        .toList();
  }

  @Transactional
  public void invite(Long tableId, Long actor, Long userId, String email) {
    requireCreator(tableId, actor);
    // Directory IDs must still be visible at submission time. Exact email is a separate explicit
    // path.
    AppUser target;
    if (userId != null && email == null) {
      target =
          users
              .findById(userId)
              .filter(AppUser::isDirectoryVisible)
              .orElseThrow(() -> new DomainException(404, "Uživatelj nije u imeniku."));
    } else if (email != null && userId == null) {
      target =
          users
              .findByEmail(email.strip().toLowerCase(Locale.ROOT))
              .orElseThrow(() -> new DomainException(404, "Nalog sa tom adresom ne postoji."));
    } else throw new DomainException(400, "Izaberite osobu ili unesite celu mejl adresu.");
    if (memberships.existsByTableIdAndUserId(tableId, target.getId()))
      throw new DomainException(409, "Osoba je već učesnik table.");
    if (invitations.existsByTableIdAndRecipientIdAndStatus(
        tableId, target.getId(), Invitation.Status.PENDING))
      throw new DomainException(409, "Poziv već čeka odgovor.");
    invitations.saveAndFlush(new Invitation(tableId, actor, target.getId()));
  }

  @Transactional
  public void respond(Long id, Long actor, boolean accept) {
    var invitation =
        invitations.lockById(id).orElseThrow(() -> new DomainException(404, "Poziv ne postoji."));
    if (!invitation.getRecipientId().equals(actor))
      throw new DomainException(403, "Ovaj poziv nije vaš.");
    invitation.respond(accept);
    if (accept && !memberships.existsByTableIdAndUserId(invitation.getTableId(), actor))
      memberships.save(new Membership(invitation.getTableId(), actor, Role.MEMBER));
  }
}
