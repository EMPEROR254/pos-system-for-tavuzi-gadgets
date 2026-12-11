package ke.bscodes.possystemfortavuzigadgetsbackend.settings;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

/** The settings typed on the setup screens. */
public interface AppSettingRepository extends JpaRepository<AppSetting, String> {

  /** Every setting of one area, e.g. "sms." - read in one query. */
  List<AppSetting> findByNameStartingWith(String prefix);
}
