package rs.tabllo.infrastructure;

import java.util.List;
import java.util.regex.Pattern;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.messaging.*;
import org.springframework.messaging.simp.config.*;
import org.springframework.messaging.simp.stomp.*;
import org.springframework.messaging.support.*;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.web.socket.config.annotation.*;
import rs.tabllo.application.*;
import rs.tabllo.domain.DomainException;

@Configuration
@EnableWebSocketMessageBroker
public class WebSocketConfig implements WebSocketMessageBrokerConfigurer {
  private static final Pattern DESTINATION = Pattern.compile("^/topic/tables/([1-9][0-9]*)$");
  private final AuthService auth;
  private final TableService tables;

  @Value("${tabllo.broker.host}")
  private String host;

  @Value("${tabllo.broker.port}")
  private int port;

  @Value("${tabllo.broker.user}")
  private String user;

  @Value("${tabllo.broker.password}")
  private String password;

  @Value("${tabllo.origin}")
  private String origin;

  public WebSocketConfig(AuthService auth, TableService tables) {
    this.auth = auth;
    this.tables = tables;
  }

  @Override
  public void registerStompEndpoints(StompEndpointRegistry registry) {
    registry.addEndpoint("/ws").setAllowedOrigins(origin);
  }

  @Override
  public void configureMessageBroker(MessageBrokerRegistry registry) {
    registry
        .enableStompBrokerRelay("/topic/")
        .setRelayHost(host)
        .setRelayPort(port)
        .setClientLogin(user)
        .setClientPasscode(password)
        .setSystemLogin(user)
        .setSystemPasscode(password);
    registry.setApplicationDestinationPrefixes("/app");
    registry.setPreservePublishOrder(true);
  }

  @Override
  public void configureClientInboundChannel(ChannelRegistration registration) {
    registration.interceptors(
        new ChannelInterceptor() {
          @Override
          public Message<?> preSend(Message<?> message, MessageChannel channel) {
            var h = MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);
            if (h == null || h.getCommand() == null) return message;
            if (h.getCommand() == StompCommand.CONNECT) {
              String bearer = h.getFirstNativeHeader("Authorization");
              Long actor = auth.authenticate(bearer);
              h.setUser(new UsernamePasswordAuthenticationToken(actor.toString(), null, List.of()));
              h.getSessionAttributes().put("bearer", bearer);
            } else if (h.getCommand() == StompCommand.SUBSCRIBE) {
              var matcher =
                  DESTINATION.matcher(h.getDestination() == null ? "" : h.getDestination());
              if (h.getUser() == null || !matcher.matches())
                throw new DomainException(403, "Nedozvoljena pretplata.");
              Long actor = auth.authenticate((String) h.getSessionAttributes().get("bearer"));
              tables.membership(Long.valueOf(matcher.group(1)), actor);
            } else if (h.getCommand() == StompCommand.SEND) {
              throw new DomainException(403, "Izmene se šalju HTTP komandama.");
            }
            return message;
          }
        });
  }
}
