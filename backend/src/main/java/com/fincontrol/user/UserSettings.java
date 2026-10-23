package com.fincontrol.user;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.UUID;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "user_settings")
@Getter
@Setter
@NoArgsConstructor
public class UserSettings {

  public static final Integer[] DEFAULT_THRESHOLDS = {80, 100};

  @Id
  @Column(name = "user_id")
  private UUID userId;

  @Column(name = "alerts_enabled", nullable = false)
  private boolean alertsEnabled = true;

  @Column(name = "alert_email")
  private String alertEmail;

  @JdbcTypeCode(SqlTypes.ARRAY)
  @Column(name = "alert_thresholds", nullable = false, columnDefinition = "integer[]")
  private Integer[] alertThresholds = DEFAULT_THRESHOLDS.clone();

  public UserSettings(UUID userId, String alertEmail) {
    this.userId = userId;
    this.alertEmail = alertEmail;
  }
}
