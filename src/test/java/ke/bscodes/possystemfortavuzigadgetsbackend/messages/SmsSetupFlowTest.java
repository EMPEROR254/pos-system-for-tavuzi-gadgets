package ke.bscodes.possystemfortavuzigadgetsbackend.messages;

import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Map;
import ke.bscodes.possystemfortavuzigadgetsbackend.ApiTest;
import org.junit.jupiter.api.Test;

/**
 * The SMS setup screen without a real Africa's Talking account: it says SMS are only logged, a test
 * SMS lands in the SMS log, a missing API key is refused, and only the owner may change it.
 */
class SmsSetupFlowTest extends ApiTest {

  @Test
  void withoutAnAccountSmsAreOnlyLoggedAndTheTestShowsInTheLog() throws Exception {
    String owner = owner();
    get(owner, "/api/messages/setup")
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.live").value(false))
        .andExpect(jsonPath("$.apiKeySaved").value(false));

    post(owner, "/api/messages/setup/test", Map.of("phone", "0799 000 111"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.sent").value(true))
        .andExpect(jsonPath("$.live").value(false));
    get(owner, "/api/messages?kind=TEST&phone=0799000111")
        .andExpect(jsonPath("$.content[0].status").value("SENT"));
  }

  @Test
  void anApiKeyIsNeededAndOnlyTheOwnerChangesTheAccount() throws Exception {
    Map<String, Object> noKey =
        Map.of(
            "username", "tavuzi",
            "apiKey", "",
            "senderId", "",
            "testMode", false,
            "promoFooter", "Reply STOP to opt out.",
            "quietStart", "20:00",
            "quietEnd", "08:00");
    put(owner(), "/api/messages/setup", noKey).andExpect(status().isBadRequest());

    String manager = newUser("MANAGER");
    get(manager, "/api/messages/setup").andExpect(status().isOk());
    put(manager, "/api/messages/setup", noKey).andExpect(status().isForbidden());
    post(manager, "/api/messages/setup/test", Map.of("phone", "0799000111"))
        .andExpect(status().isForbidden());
  }
}
