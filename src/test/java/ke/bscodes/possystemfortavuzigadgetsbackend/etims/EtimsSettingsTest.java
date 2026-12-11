package ke.bscodes.possystemfortavuzigadgetsbackend.etims;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;
import ke.bscodes.possystemfortavuzigadgetsbackend.etims.EtimsProperties.Mode;
import org.junit.jupiter.api.Test;

/** What the KRA eTIMS setup screen saved wins over .env; the rest comes from .env. */
class EtimsSettingsTest {

  private static final EtimsProperties FROM_FILE =
      new EtimsProperties(Mode.OFF, null, "P000000000X", "00", "", "", "4321150000", true);

  @Test
  void screenValuesWinOverTheSettingsFile() {
    EtimsSettings settings = new EtimsSettings(FROM_FILE, null);
    EtimsProperties p =
        settings.merge(
            Map.of(
                EtimsSettings.MODE, "SANDBOX",
                EtimsSettings.TIN, "P051234567X",
                EtimsSettings.DEVICE_SERIAL, "KRA-DEV-1",
                EtimsSettings.CMC_KEY, "secret"));
    assertThat(p.mode()).isEqualTo(Mode.SANDBOX);
    assertThat(p.tin()).isEqualTo("P051234567X");
    assertThat(p.deviceSerial()).isEqualTo("KRA-DEV-1");
    assertThat(p.cmcKey()).isEqualTo("secret");
    assertThat(p.branchId()).isEqualTo("00");
    assertThat(p.defaultItemClass()).isEqualTo("4321150000");
    assertThat(p.apiUrl()).contains("sbx");
  }

  @Test
  void nothingSavedMeansTheSettingsFile() {
    EtimsProperties p = new EtimsSettings(FROM_FILE, null).merge(Map.of());
    assertThat(p).isEqualTo(FROM_FILE);
    assertThat(p.withMode(Mode.PRODUCTION).apiUrl()).doesNotContain("sbx");
  }
}
