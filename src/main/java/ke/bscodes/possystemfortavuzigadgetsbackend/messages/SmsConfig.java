package ke.bscodes.possystemfortavuzigadgetsbackend.messages;

import java.util.Optional;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.web.client.RestClient;

/**
 * The SMS sender: Africa's Talking when an account is set up (on the SMS setup screen or in .env),
 * otherwise log only. It looks at the settings for every message, so saving an API key on the
 * screen switches to real SMS at once.
 */
@Configuration
@EnableScheduling
public class SmsConfig {

  @Bean
  SmsSender smsSender(SmsSettings settings, RestClient.Builder builder) {
    LoggingSmsSender logOnly = new LoggingSmsSender();
    return new SmsSender() {
      @Override
      public Result send(String phone, String message) {
        SmsProperties props = settings.current();
        return props.live()
            ? new AfricasTalkingSmsSender(builder, props).send(phone, message)
            : logOnly.send(phone, message);
      }

      @Override
      public Optional<String> balance() {
        SmsProperties props = settings.current();
        return props.live()
            ? new AfricasTalkingSmsSender(builder, props).balance()
            : Optional.empty();
      }
    };
  }
}
