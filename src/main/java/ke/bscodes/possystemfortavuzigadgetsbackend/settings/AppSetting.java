package ke.bscodes.possystemfortavuzigadgetsbackend.settings;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

/**
 * One setting typed by the owner on a setup screen (SMS account, social media app keys, KRA eTIMS
 * device, the shop's internet address). Secret values are stored encrypted - see SettingsStore.
 */
@Entity
@Table(name = "app_settings")
public class AppSetting {

  @Id private String name;
  private String value;
  private boolean secret;
  private Long updatedBy;
  private Instant updatedAt;

  protected AppSetting() {}

  public AppSetting(String name) {
    this.name = name;
  }

  public void update(String value, boolean secret, Long userId, Instant now) {
    this.value = value;
    this.secret = secret;
    this.updatedBy = userId;
    this.updatedAt = now;
  }

  public String getName() {
    return name;
  }

  public String getValue() {
    return value;
  }

  public boolean isSecret() {
    return secret;
  }
}
