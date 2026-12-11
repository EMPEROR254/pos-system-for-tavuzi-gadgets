package ke.bscodes.possystemfortavuzigadgetsbackend.messages;

import com.fasterxml.jackson.databind.JsonNode;
import java.time.Duration;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

/**
 * Sends SMS through Africa's Talking (the usual SMS gateway in Kenya). Recipient status codes
 * 100-102 mean accepted; anything else is a failure that the dispatcher may retry. Made fresh with
 * the current settings for each use (see SmsConfig), so it is cheap to create.
 */
public class AfricasTalkingSmsSender implements SmsSender {

  private static final Logger log = LoggerFactory.getLogger(AfricasTalkingSmsSender.class);

  /** The result of checking the username and API key on the SMS setup screen. */
  public record Check(boolean ok, String balance, String problem) {}

  private final RestClient http;
  private final SmsProperties props;

  public AfricasTalkingSmsSender(RestClient.Builder builder, SmsProperties props) {
    // A slow provider must never hold the dispatcher (or the setup screen) for long.
    SimpleClientHttpRequestFactory timeouts = new SimpleClientHttpRequestFactory();
    timeouts.setConnectTimeout(Duration.ofSeconds(10));
    timeouts.setReadTimeout(Duration.ofSeconds(20));
    this.http = builder.clone().baseUrl(props.baseUrl()).requestFactory(timeouts).build();
    this.props = props;
  }

  @Override
  public Result send(String phone, String message) {
    MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
    form.add("username", props.username());
    form.add("to", "+" + phone);
    form.add("message", message);
    if (props.senderId() != null && !props.senderId().isBlank()) {
      form.add("from", props.senderId());
    }
    try {
      JsonNode body =
          http.post()
              .uri("/version1/messaging")
              .header("apiKey", props.apiKey())
              .accept(MediaType.APPLICATION_JSON)
              .contentType(MediaType.APPLICATION_FORM_URLENCODED)
              .body(form)
              .retrieve()
              .body(JsonNode.class);
      JsonNode recipient =
          body == null ? null : body.path("SMSMessageData").path("Recipients").path(0);
      if (recipient == null || recipient.isMissingNode()) {
        // e.g. "InvalidSenderId": the sender name is not approved for this account yet.
        String reason = body == null ? null : body.path("SMSMessageData").path("Message").asText();
        return Result.failed(
            reason == null || reason.isBlank() ? "No recipient in the reply" : reason);
      }
      int code = recipient.path("statusCode").asInt();
      if (code >= 100 && code <= 102) {
        return Result.ok(recipient.path("messageId").asText(null));
      }
      return Result.failed(recipient.path("status").asText("Rejected") + " (" + code + ")");
    } catch (RestClientResponseException e) {
      log.warn("SMS to {} refused: HTTP {}", LoggingSmsSender.mask(phone), e.getStatusCode());
      return Result.failed(
          e.getStatusCode().value() == 401
              ? "Africa's Talking did not accept the API key"
              : "The SMS provider refused it (HTTP " + e.getStatusCode().value() + ")");
    } catch (RestClientException e) {
      log.warn("SMS to {} failed: {}", LoggingSmsSender.mask(phone), e.getMessage());
      return Result.failed("Could not reach the SMS provider");
    }
  }

  /** GET /version1/user: the account balance, so the owner can top up in time. */
  @Override
  public Optional<String> balance() {
    return Optional.ofNullable(check().balance());
  }

  /**
   * Asks Africa's Talking for the account (GET /version1/user): proves the username and API key are
   * right and returns the balance. A wrong username or key answers 401.
   */
  public Check check() {
    try {
      JsonNode body =
          http.get()
              .uri(
                  uri ->
                      uri.path("/version1/user").queryParam("username", props.username()).build())
              .header("apiKey", props.apiKey())
              .accept(MediaType.APPLICATION_JSON)
              .retrieve()
              .body(JsonNode.class);
      String balance = body == null ? null : body.path("UserData").path("balance").asText(null);
      return new Check(true, balance, null);
    } catch (RestClientResponseException e) {
      log.warn("Africa's Talking refused the account check: HTTP {}", e.getStatusCode().value());
      return new Check(
          false,
          null,
          props.sandbox()
              ? "Africa's Talking did not accept the key. In test mode the username must be"
                  + " \"sandbox\" and the API key must be made in the sandbox."
              : "Africa's Talking did not accept the username and API key. Use your app's"
                  + " username (not your email) and the API key made for that app.");
    } catch (RestClientException e) {
      log.warn("Could not reach Africa's Talking: {}", e.getMessage());
      return new Check(false, null, "Could not reach Africa's Talking. Check the internet.");
    }
  }
}
