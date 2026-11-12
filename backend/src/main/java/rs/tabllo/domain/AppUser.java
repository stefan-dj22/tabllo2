package rs.tabllo.domain;

import jakarta.persistence.*;

@Entity
@jakarta.persistence.Table(name = "app_users")
public class AppUser {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  private String email;
  private String name;
  private String passwordHash;
  private boolean directoryVisible;

  protected AppUser() {}

  public Long getId() {
    return id;
  }

  public String getEmail() {
    return email;
  }

  public String getName() {
    return name;
  }

  public String getPasswordHash() {
    return passwordHash;
  }

  public boolean isDirectoryVisible() {
    return directoryVisible;
  }

  public void setDirectoryVisible(boolean visible) {
    directoryVisible = visible;
  }
}
