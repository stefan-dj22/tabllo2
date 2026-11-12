package rs.tabllo.application;

public class TaskConflict extends RuntimeException {
  private final Views.TaskView current;

  public TaskConflict(Views.TaskView current) {
    super("Zadatak je u međuvremenu izmenjen. Prikazano je aktuelno stanje.");
    this.current = current;
  }

  public Views.TaskView current() {
    return current;
  }
}
