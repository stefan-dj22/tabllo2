package rs.tabllo;

import static org.awaitility.Awaitility.await;
import static org.junit.jupiter.api.Assertions.*;
import static rs.tabllo.application.Views.*;

import java.lang.reflect.Type;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.*;
import org.springframework.messaging.converter.MappingJackson2MessageConverter;
import org.springframework.messaging.simp.stomp.*;
import org.springframework.test.context.*;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.socket.client.standard.StandardWebSocketClient;
import org.springframework.web.socket.messaging.WebSocketStompClient;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.junit.jupiter.*;
import org.testcontainers.utility.MountableFile;
import rs.tabllo.application.*;
import rs.tabllo.domain.*;
import rs.tabllo.domain.command.*;
import rs.tabllo.infrastructure.*;

@Testcontainers
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class CollaborationIT {
  @Container
  static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:17.6-alpine");

  @Container
  static GenericContainer<?> broker =
      new GenericContainer<>("apache/activemq-artemis:2.40.0-alpine")
          .withEnv("ARTEMIS_USER", "tabllo")
          .withEnv("ARTEMIS_PASSWORD", "tabllo")
          .withEnv("ANONYMOUS_LOGIN", "false")
          .withCopyFileToContainer(
              MountableFile.forHostPath("../infra/broker.xml"),
              "/var/lib/artemis-instance/etc-override/broker.xml")
          .withExposedPorts(61613)
          .waitingFor(Wait.forLogMessage(".*AMQ221007.*", 1))
          .withStartupTimeout(Duration.ofMinutes(2));

  @DynamicPropertySource
  static void properties(DynamicPropertyRegistry r) {
    r.add("spring.datasource.url", postgres::getJdbcUrl);
    r.add("spring.datasource.username", postgres::getUsername);
    r.add("spring.datasource.password", postgres::getPassword);
    r.add("tabllo.broker.host", broker::getHost);
    r.add("tabllo.broker.port", () -> broker.getMappedPort(61613));
  }

  @Autowired TestRestTemplate http;
  @Autowired TableService tables;
  @Autowired TaskService tasks;
  @Autowired TaskRepository taskRepository;
  @Autowired TaskListRepository lists;
  @Autowired MembershipRepository memberships;
  @Autowired InvitationRepository invitations;
  @Autowired PlatformTransactionManager transactionManager;
  @LocalServerPort int port;

  String token(String email) {
    var response =
        http.postForEntity(
            "/api/auth/login",
            Map.of("email", email, "password", "Tabllo123!"),
            AuthService.Login.class);
    assertEquals(200, response.getStatusCode().value());
    return response.getBody().token();
  }

  <T> ResponseEntity<T> request(
      HttpMethod method, String path, String token, Object body, Class<T> type) {
    var headers = new HttpHeaders();
    headers.setBearerAuth(token);
    headers.setContentType(MediaType.APPLICATION_JSON);
    return http.exchange("/api" + path, method, new HttpEntity<>(body, headers), type);
  }

  Long tableWithMarko() {
    var table = tables.create("Test " + UUID.randomUUID(), 1L);
    tables.invite(table.id(), 1L, 2L, null);
    var invite =
        tables.pending(2L).stream()
            .filter(i -> i.tableId().equals(table.id()))
            .findFirst()
            .orElseThrow();
    tables.respond(invite.id(), 2L, true);
    return table.id();
  }

  TaskView task(Long table, Long assignee) {
    return tasks.create(table, 1L, "Zadatak " + UUID.randomUUID(), assignee, Priority.MEDIUM);
  }

  Map<String, Object> move(long version, String phase) {
    return Map.of("type", "MOVE", "version", version, "phase", phase);
  }

  @Test
  void mappingAndStaleHttpConflictReturnCurrentSnapshot() {
    Long table = tableWithMarko();
    var t = task(table, 2L);
    String member = token("marko@tabllo.test");
    String path = "/tables/" + table + "/tasks/" + t.id() + "/commands";
    var success =
        request(HttpMethod.POST, path, member, move(t.version(), "IN_PROGRESS"), TaskView.class);
    assertEquals(200, success.getStatusCode().value());
    assertEquals(t.version() + 1, success.getBody().version());
    var stale = request(HttpMethod.POST, path, member, move(t.version(), "IN_PROGRESS"), Map.class);
    assertEquals(409, stale.getStatusCode().value());
    assertEquals("IN_PROGRESS", ((Map<?, ?>) stale.getBody().get("current")).get("phase"));
    var loaded = tables.view(table, 2L);
    assertEquals(3, loaded.lists().size());
    assertEquals(Phase.IN_PROGRESS, loaded.tasks().getFirst().phase());
    assertEquals(t.version() + 1, loaded.tasks().getFirst().version());
  }

  @Test
  void simultaneousTransactionsHaveExactlyOneWinner() throws Exception {
    Long table = tableWithMarko();
    var t = task(table, 2L);
    race(table, List.of(t.id(), t.id()), 1);
    assertEquals(1, tasks.current(table, t.id(), 1L).version());
  }

  @Test
  void differentTasksCanCommitTogether() throws Exception {
    Long table = tableWithMarko();
    var first = task(table, 1L);
    var second = task(table, 2L);
    race(table, List.of(first.id(), second.id()), 2);
    assertEquals(1, tasks.current(table, first.id(), 1L).version());
    assertEquals(1, tasks.current(table, second.id(), 1L).version());
  }

  private void race(Long table, List<Long> ids, int expectedWins) throws Exception {
    var barrier = new CyclicBarrier(2);
    var wins = new AtomicInteger();
    var conflicts = new AtomicInteger();
    try (var executor = Executors.newFixedThreadPool(2)) {
      var futures =
          ids.stream()
              .map(
                  id ->
                      executor.submit(
                          () -> {
                            try {
                              new TransactionTemplate(transactionManager)
                                  .executeWithoutResult(
                                      status -> {
                                        var task = taskRepository.findById(id).orElseThrow();
                                        var target =
                                            lists
                                                .findByTableIdAndPhase(table, Phase.IN_PROGRESS)
                                                .orElseThrow();
                                        try {
                                          barrier.await(10, TimeUnit.SECONDS);
                                        } catch (Exception ex) {
                                          throw new RuntimeException(ex);
                                        }
                                        new MoveTaskCommand(target).execute(task);
                                        taskRepository.flush();
                                      });
                              wins.incrementAndGet();
                            } catch (org.springframework.dao.OptimisticLockingFailureException ex) {
                              conflicts.incrementAndGet();
                            }
                          }))
              .toList();
      for (var f : futures) f.get(20, TimeUnit.SECONDS);
    }
    assertEquals(expectedWins, wins.get());
    assertEquals(2 - expectedWins, conflicts.get());
  }

  @Test
  void directoryPrivacyBothInvitationPathsAndRepeatedAcceptance() {
    String ana = token("ana@tabllo.test"),
        nina = token("nina@tabllo.test"),
        petar = token("petar@tabllo.test");
    var directory = request(HttpMethod.GET, "/directory", ana, null, UserView[].class).getBody();
    assertTrue(Arrays.stream(directory).noneMatch(u -> u.id().equals(5L)));
    assertTrue(Arrays.stream(directory).anyMatch(u -> u.id().equals(6L)));
    Long table = tables.create("Pozivi " + UUID.randomUUID(), 1L).id();
    assertEquals(
        403,
        request(HttpMethod.GET, "/tables/" + table, nina, null, Map.class).getStatusCode().value());
    assertEquals(
        404,
        request(
                HttpMethod.POST,
                "/tables/" + table + "/invitations",
                ana,
                Map.of("userId", 5),
                Map.class)
            .getStatusCode()
            .value());
    assertEquals(
        200,
        request(
                HttpMethod.POST,
                "/tables/" + table + "/invitations",
                ana,
                Map.of("email", "nina@tabllo.test"),
                String.class)
            .getStatusCode()
            .value());
    assertEquals(
        409,
        request(
                HttpMethod.POST,
                "/tables/" + table + "/invitations",
                ana,
                Map.of("email", "nina@tabllo.test"),
                Map.class)
            .getStatusCode()
            .value());
    var invite =
        tables.pending(5L).stream()
            .filter(i -> i.tableId().equals(table))
            .findFirst()
            .orElseThrow();
    assertEquals("Ana Petrović", invite.senderName());
    assertEquals(
        200,
        request(
                HttpMethod.POST,
                "/invitations/" + invite.id() + "/response",
                nina,
                Map.of("accept", true),
                String.class)
            .getStatusCode()
            .value());
    assertEquals(
        409,
        request(
                HttpMethod.POST,
                "/invitations/" + invite.id() + "/response",
                nina,
                Map.of("accept", true),
                Map.class)
            .getStatusCode()
            .value());
    assertEquals(
        200,
        request(HttpMethod.GET, "/tables/" + table, nina, null, TableView.class)
            .getStatusCode()
            .value());
    assertEquals(
        1, memberships.findByTableId(table).stream().filter(m -> m.getUserId().equals(5L)).count());
    assertEquals(
        200,
        request(
                HttpMethod.POST,
                "/tables/" + table + "/invitations",
                ana,
                Map.of("userId", 6),
                String.class)
            .getStatusCode()
            .value());
    var pi =
        tables.pending(6L).stream()
            .filter(i -> i.tableId().equals(table))
            .findFirst()
            .orElseThrow();
    assertEquals(
        200,
        request(
                HttpMethod.POST,
                "/invitations/" + pi.id() + "/response",
                petar,
                Map.of("accept", false),
                String.class)
            .getStatusCode()
            .value());
    assertEquals(
        403,
        request(HttpMethod.GET, "/tables/" + table, petar, null, Map.class)
            .getStatusCode()
            .value());
  }

  @Test
  void visibilityPersistsAndCanBeTurnedOff() {
    String nina = token("nina@tabllo.test"), ana = token("ana@tabllo.test");
    try {
      request(HttpMethod.PUT, "/me/visibility", nina, Map.of("visible", true), UserView.class);
      assertTrue(
          request(HttpMethod.GET, "/auth/me", nina, null, UserView.class)
              .getBody()
              .directoryVisible());
      assertTrue(
          Arrays.stream(
                  request(HttpMethod.GET, "/directory", ana, null, UserView[].class).getBody())
              .anyMatch(u -> u.id().equals(5L)));
    } finally {
      request(HttpMethod.PUT, "/me/visibility", nina, Map.of("visible", false), UserView.class);
    }
  }

  @Test
  void httpRejectsOtherTableWrongRoleInvalidPhaseAndForeignAssignee() {
    Long table = tableWithMarko();
    var own = task(table, 2L);
    var other = task(table, 1L);
    String member = token("marko@tabllo.test"),
        outsider = token("luka@tabllo.test"),
        creator = token("ana@tabllo.test");
    assertEquals(
        403,
        request(HttpMethod.GET, "/tables/" + table, outsider, null, Map.class)
            .getStatusCode()
            .value());
    String ownPath = "/tables/" + table + "/tasks/" + own.id() + "/commands";
    assertEquals(
        403,
        request(HttpMethod.POST, ownPath, outsider, move(0, "IN_PROGRESS"), Map.class)
            .getStatusCode()
            .value());
    assertEquals(
        403,
        request(
                HttpMethod.POST,
                "/tables/" + table + "/tasks/" + other.id() + "/commands",
                member,
                move(0, "IN_PROGRESS"),
                Map.class)
            .getStatusCode()
            .value());
    assertEquals(
        403,
        request(
                HttpMethod.POST,
                ownPath,
                member,
                Map.of("type", "PRIORITY", "version", 0, "priority", "HIGH"),
                Map.class)
            .getStatusCode()
            .value());
    assertEquals(
        422,
        request(HttpMethod.POST, ownPath, member, move(0, "DONE"), Map.class)
            .getStatusCode()
            .value());
    assertEquals(
        422,
        request(
                HttpMethod.POST,
                ownPath,
                creator,
                Map.of("type", "ASSIGN", "version", 0, "assigneeId", 4),
                Map.class)
            .getStatusCode()
            .value());
    assertEquals(
        404,
        request(
                HttpMethod.POST,
                "/tables/" + table + "/tasks/5/commands",
                creator,
                move(0, "IN_PROGRESS"),
                Map.class)
            .getStatusCode()
            .value());
    assertEquals(
        403,
        request(
                HttpMethod.POST,
                "/tables/" + table + "/tasks",
                member,
                Map.of("title", "Nedozvoljen", "assigneeId", 2),
                Map.class)
            .getStatusCode()
            .value());
    assertEquals(0, tasks.current(table, own.id(), 1L).version());
  }

  @Test
  void concurrentInvitationAndAcceptanceCannotDuplicateMembership() throws Exception {
    Long table = tables.create("Trka poziva", 1L).id();
    var start = new CyclicBarrier(2);
    try (var executor = Executors.newFixedThreadPool(2)) {
      var futures = new ArrayList<Future<Integer>>();
      String ana = token("ana@tabllo.test");
      for (int n = 0; n < 2; n++)
        futures.add(
            executor.submit(
                () -> {
                  start.await(10, TimeUnit.SECONDS);
                  return request(
                          HttpMethod.POST,
                          "/tables/" + table + "/invitations",
                          ana,
                          Map.of("userId", 6),
                          String.class)
                      .getStatusCode()
                      .value();
                }));
      var codes = new ArrayList<Integer>();
      for (var f : futures) codes.add(f.get(15, TimeUnit.SECONDS));
      Collections.sort(codes);
      assertEquals(List.of(200, 409), codes);
      var invite =
          tables.pending(6L).stream()
              .filter(i -> i.tableId().equals(table))
              .findFirst()
              .orElseThrow();
      String petar = token("petar@tabllo.test");
      futures.clear();
      for (int n = 0; n < 2; n++)
        futures.add(
            executor.submit(
                () -> {
                  start.await(10, TimeUnit.SECONDS);
                  return request(
                          HttpMethod.POST,
                          "/invitations/" + invite.id() + "/response",
                          petar,
                          Map.of("accept", true),
                          String.class)
                      .getStatusCode()
                      .value();
                }));
      codes.clear();
      for (var f : futures) codes.add(f.get(15, TimeUnit.SECONDS));
      Collections.sort(codes);
      assertEquals(List.of(200, 409), codes);
    }
    assertEquals(
        1, memberships.findByTableId(table).stream().filter(m -> m.getUserId().equals(6L)).count());
  }

  @Test
  void committedHttpMoveArrivesThroughRealArtemis() throws Exception {
    Long table = tableWithMarko();
    var t = task(table, 2L);
    try (var ws = new Ws(token("marko@tabllo.test"))) {
      var messages = new LinkedBlockingQueue<TaskChanged>();
      ws.subscribe("/topic/tables/" + table, messages);
      String creator = token("ana@tabllo.test");
      assertEquals(
          200,
          request(
                  HttpMethod.POST,
                  "/tables/" + table + "/tasks/" + t.id() + "/commands",
                  creator,
                  move(0, "IN_PROGRESS"),
                  TaskView.class)
              .getStatusCode()
              .value());
      var event = messages.poll(10, TimeUnit.SECONDS);
      assertNotNull(event);
      assertEquals(table, event.tableId());
      assertEquals(Phase.IN_PROGRESS, event.task().phase());
      assertEquals(1, event.task().version());
      assertEquals(1, tasks.current(table, t.id(), 2L).version());
      assertEquals(
          422,
          request(
                  HttpMethod.POST,
                  "/tables/" + table + "/tasks/" + t.id() + "/commands",
                  creator,
                  move(1, "IN_PROGRESS"),
                  Map.class)
              .getStatusCode()
              .value());
      assertNull(messages.poll(500, TimeUnit.MILLISECONDS), "Rejected command must not publish");
    }
  }

  @Test
  void stompRejectsOtherTableWildcardsAndClientPublication() throws Exception {
    for (String destination :
        List.of("/topic/tables/1", "/topic/tables/*", "/topic/tables/2/../1", "/queue/private")) {
      try (var ws = new Ws(token("luka@tabllo.test"))) {
        ws.session.subscribe(destination, new Handler(new LinkedBlockingQueue<>()));
        assertTrue(
            ws.rejected.await(10, TimeUnit.SECONDS),
            "Unauthorized subscription must produce ERROR: " + destination);
      }
    }
    try (var ws = new Ws(token("ana@tabllo.test"))) {
      ws.session.send("/topic/tables/1", Map.of("fake", true));
      assertTrue(ws.rejected.await(10, TimeUnit.SECONDS), "Clients cannot publish broker events");
    }
  }

  @Test
  void loginAndLogoutInvalidateHttpSession() {
    assertEquals(
        401,
        http.postForEntity(
                "/api/auth/login",
                Map.of("email", "ana@tabllo.test", "password", "wrong"),
                Map.class)
            .getStatusCode()
            .value());
    assertEquals(401, http.getForEntity("/api/tables", Map.class).getStatusCode().value());
    String token = token("ana@tabllo.test");
    request(HttpMethod.POST, "/auth/logout", token, null, String.class);
    assertEquals(
        401, request(HttpMethod.GET, "/tables", token, null, Map.class).getStatusCode().value());
  }

  static class Handler implements StompFrameHandler {
    final BlockingQueue<TaskChanged> messages;

    Handler(BlockingQueue<TaskChanged> messages) {
      this.messages = messages;
    }

    public Type getPayloadType(StompHeaders headers) {
      return TaskChanged.class;
    }

    public void handleFrame(StompHeaders headers, Object payload) {
      messages.add((TaskChanged) payload);
    }
  }

  class Ws implements AutoCloseable {
    final WebSocketStompClient client = new WebSocketStompClient(new StandardWebSocketClient());
    final CountDownLatch rejected = new CountDownLatch(1);
    final org.springframework.scheduling.concurrent.ThreadPoolTaskScheduler scheduler =
        new org.springframework.scheduling.concurrent.ThreadPoolTaskScheduler();
    StompSession session;

    Ws(String token) {
      scheduler.initialize();
      client.setTaskScheduler(scheduler);
      client.setMessageConverter(new MappingJackson2MessageConverter());
      var headers = new StompHeaders();
      headers.add("Authorization", "Bearer " + token);
      await()
          .atMost(Duration.ofSeconds(25))
          .pollInterval(Duration.ofMillis(500))
          .untilAsserted(
              () ->
                  session =
                      client
                          .connectAsync(
                              "ws://localhost:" + port + "/ws",
                              new org.springframework.web.socket.WebSocketHttpHeaders(),
                              headers,
                              new StompSessionHandlerAdapter() {
                                @Override
                                public Type getPayloadType(StompHeaders h) {
                                  return byte[].class;
                                }

                                @Override
                                public void handleFrame(StompHeaders h, Object payload) {
                                  rejected.countDown();
                                }
                              })
                          .get(10, TimeUnit.SECONDS));
    }

    void subscribe(String destination, BlockingQueue<TaskChanged> messages) throws Exception {
      // Broker receipt proves that SUBSCRIBE has reached Artemis before the HTTP command.
      var headers = new StompHeaders();
      headers.setDestination(destination);
      headers.setReceipt(UUID.randomUUID().toString());
      var ready = new CountDownLatch(1);
      session.subscribe(headers, new Handler(messages)).addReceiptTask(ready::countDown);
      assertTrue(ready.await(10, TimeUnit.SECONDS));
    }

    public void close() {
      try {
        if (session != null && session.isConnected()) session.disconnect();
      } catch (org.springframework.messaging.MessageDeliveryException ex) {
        if (rejected.getCount() != 0) throw ex;
      } finally {
        client.stop();
        scheduler.shutdown();
      }
    }
  }
}
