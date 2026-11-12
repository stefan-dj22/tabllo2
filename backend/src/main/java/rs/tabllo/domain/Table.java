package rs.tabllo.domain;

import jakarta.persistence.*;

@Entity
@jakarta.persistence.Table(name = "tables")
public class Table {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  private String name;
  private Long creatorId;

  protected Table() {}

  public Table(String name, Long creatorId) {
    this.name = name;
    this.creatorId = creatorId;
  }

  public Long getId() {
    return id;
  }

  public String getName() {
    return name;
  }

  public Long getCreatorId() {
    return creatorId;
  }
}
