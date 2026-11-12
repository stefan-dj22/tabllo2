package rs.tabllo.infrastructure;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.*;
import rs.tabllo.application.Views.TaskChanged;

@Component
public class TaskEventPublisher {
  private static final Logger log = LoggerFactory.getLogger(TaskEventPublisher.class);
  private final SimpMessagingTemplate messaging;

  public TaskEventPublisher(SimpMessagingTemplate messaging) {
    this.messaging = messaging;
  }

  @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
  public void publish(TaskChanged event) {
    try {
      messaging.convertAndSend("/topic/tables/" + event.tableId(), event);
      log.info(
          "Committed task {} version {} -> Artemis table {}",
          event.task().id(),
          event.task().version(),
          event.tableId());
    } catch (RuntimeException ex) {
      // A failed notification must not turn an already committed HTTP command into an apparent
      // failure.
      log.error("Task committed, notification failed; clients must resync", ex);
    }
  }
}
