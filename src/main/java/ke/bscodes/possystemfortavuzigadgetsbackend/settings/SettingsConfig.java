package ke.bscodes.possystemfortavuzigadgetsbackend.settings;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * The key that encrypts secrets in the database. SOCIAL_TOKEN_KEY when it is set (older installs
 * encrypted their linked accounts with it, so it must keep winning); otherwise JWT_SECRET, which
 * every install has. Changing the key means typing the API keys and linking the accounts again.
 */
@Configuration
public class SettingsConfig {

  @Bean
  TokenCipher tokenCipher(
      @Value("${app.social.token-key:}") String tokenKey,
      @Value("${app.auth.jwt-secret:}") String jwtSecret) {
    boolean ownKey = tokenKey != null && tokenKey.length() >= TokenCipher.MIN_KEY_LENGTH;
    return new TokenCipher(ownKey ? tokenKey : jwtSecret);
  }
}
