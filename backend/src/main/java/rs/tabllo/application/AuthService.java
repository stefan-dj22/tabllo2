package rs.tabllo.application;

import static rs.tabllo.application.Views.*;

import java.nio.charset.StandardCharsets;
import java.security.*;
import java.time.*;
import java.util.*;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import rs.tabllo.domain.*;
import rs.tabllo.infrastructure.*;

@Service
public class AuthService {
  private final UserRepository users;
  private final AuthTokenRepository tokens;
  private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();
  private final String dummyHash = encoder.encode("invalid-user-timing");

  public AuthService(UserRepository users, AuthTokenRepository tokens) {
    this.users = users;
    this.tokens = tokens;
  }

  public record Login(String token, UserView user) {}

  @Transactional
  public Login login(String email, String password) {
    var user = users.findByEmail(email.strip().toLowerCase(Locale.ROOT));
    boolean valid = encoder.matches(password, user.map(AppUser::getPasswordHash).orElse(dummyHash));
    if (user.isEmpty() || !valid) throw new DomainException(401, "Pogrešan mejl ili lozinka.");
    byte[] bytes = new byte[32];
    new SecureRandom().nextBytes(bytes);
    String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    tokens.save(
        new AuthToken(digest(token), user.get().getId(), Instant.now().plus(Duration.ofHours(12))));
    return new Login(token, UserView.of(user.get()));
  }

  public Long authenticate(String header) {
    if (header == null || !header.startsWith("Bearer "))
      throw new DomainException(401, "Prijavite se.");
    return tokens
        .findById(digest(header.substring(7)))
        .filter(t -> t.getExpiresAt().isAfter(Instant.now()))
        .map(AuthToken::getUserId)
        .orElseThrow(() -> new DomainException(401, "Sesija je istekla. Prijavite se ponovo."));
  }

  public UserView me(Long id) {
    return UserView.of(users.findById(id).orElseThrow());
  }

  @Transactional
  public void logout(String header) {
    authenticate(header);
    tokens.deleteById(digest(header.substring(7)));
  }

  private static String digest(String token) {
    try {
      return HexFormat.of()
          .formatHex(
              MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8)));
    } catch (NoSuchAlgorithmException ex) {
      throw new IllegalStateException(ex);
    }
  }
}
