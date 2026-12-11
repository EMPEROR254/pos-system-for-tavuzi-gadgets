package ke.bscodes.possystemfortavuzigadgetsbackend.messages;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Request and response bodies for the SMS setup screen (/api/messages/setup). */
public final class SmsSetupDtos {

  private SmsSetupDtos() {}

  /**
   * What the screen shows. The API key itself is never sent back: only whether one is saved and its
   * last 4 characters. callbacks is null until the shop has a public address (Remote access).
   */
  public record SmsSetupView(
      boolean live,
      boolean testMode,
      String username,
      boolean apiKeySaved,
      String apiKeyEnding,
      String senderId,
      String promoFooter,
      String quietStart,
      String quietEnd,
      boolean savedOnScreen,
      CallbackUrls callbacks) {}

  /** The three addresses to paste into the Africa's Talking dashboard (SMS → Callback URLs). */
  public record CallbackUrls(String delivery, String inbound, String optOut) {}

  /** apiKey empty = keep the saved one. */
  public record SmsSetupRequest(
      @NotBlank(message = "Type the Africa's Talking username.") @Size(max = 60) String username,
      @Size(max = 200) String apiKey,
      @Size(max = 11, message = "A sender ID is at most 11 letters.")
          @Pattern(regexp = "^[A-Za-z0-9 ]*$", message = "Letters, digits and spaces only.")
          String senderId,
      boolean testMode,
      // Promotions must tell people how to stop them (Kenya's Data Protection Act).
      @NotBlank(message = "Keep an opt-out line, e.g. Reply STOP to opt out.")
          @Size(max = 60, message = "Keep it under 60 characters.")
          String promoFooter,
      @NotBlank @Pattern(regexp = "^([01]\\d|2[0-3]):[0-5]\\d$", message = "Use HH:MM, e.g. 20:00.")
          String quietStart,
      @NotBlank @Pattern(regexp = "^([01]\\d|2[0-3]):[0-5]\\d$", message = "Use HH:MM, e.g. 08:00.")
          String quietEnd) {}

  /** After saving: did Africa's Talking accept the account, and its balance. */
  public record SmsSetupResult(SmsSetupView setup, boolean ok, String balance, String problem) {}

  public record TestSmsRequest(@NotBlank(message = "Type a phone number.") String phone) {}

  /** live = false: SMS are only written to the log (no account yet), so nothing really went. */
  public record TestSmsResult(boolean sent, boolean live, String error) {}
}
