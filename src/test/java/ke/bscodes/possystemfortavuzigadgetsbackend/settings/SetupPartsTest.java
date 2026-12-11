package ke.bscodes.possystemfortavuzigadgetsbackend.settings;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ke.bscodes.possystemfortavuzigadgetsbackend.common.ApiException;
import org.junit.jupiter.api.Test;

/** The small rules behind the setup screens: the shop's address, key endings, the cipher key. */
class SetupPartsTest {

  @Test
  void theShopsAddressMustBeAPlainHttpsAddress() {
    assertThatCode(() -> RemoteAccessService.validate("https://pos.tavuzi.co.ke"))
        .doesNotThrowAnyException();
    for (String bad :
        new String[] {
          "http://pos.tavuzi.co.ke", "pos.tavuzi.co.ke", "https://localhost", "https://a.b/x"
        }) {
      assertThatThrownBy(() -> RemoteAccessService.validate(bad))
          .as(bad)
          .isInstanceOf(ApiException.class);
    }
    assertThat(PublicAddress.clean(" https://pos.tavuzi.co.ke/// "))
        .isEqualTo("https://pos.tavuzi.co.ke");
    assertThat(PublicAddress.clean(null)).isEmpty();
  }

  @Test
  void savedKeysShowOnlyTheirLastFourCharacters() {
    assertThat(SettingsStore.ending("atsk_1234567890abcd")).isEqualTo("…abcd");
    assertThat(SettingsStore.ending("short")).isNull();
  }

  @Test
  void secretsAreEncryptedWithTheTokenKeyOrElseTheJwtSecret() {
    SettingsConfig config = new SettingsConfig();
    String jwt = "a-jwt-secret-that-is-long-enough-for-hs256";
    TokenCipher own = config.tokenCipher("own-social-token-key", jwt);
    TokenCipher fallback = config.tokenCipher("", jwt);
    assertThat(fallback.ready()).isTrue();

    String sealed = own.encrypt("api-key");
    assertThat(new TokenCipher("own-social-token-key").decrypt(sealed)).isEqualTo("api-key");
    assertThat(new TokenCipher(jwt).decrypt(fallback.encrypt("api-key"))).isEqualTo("api-key");
    // A too-short SOCIAL_TOKEN_KEY is ignored rather than used.
    assertThat(new TokenCipher(jwt).decrypt(config.tokenCipher("short", jwt).encrypt("x")))
        .isEqualTo("x");
  }
}
