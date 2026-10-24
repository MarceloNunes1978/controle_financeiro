package com.fincontrol.user;

import java.util.List;
import java.util.Locale;
import org.springframework.boot.context.properties.ConfigurationProperties;

/** E-mails dos administradores (ADMIN_EMAILS): entram sem aprovacao e aprovam os demais. */
@ConfigurationProperties(prefix = "app.admin")
public record AdminProperties(List<String> emails) {

  public AdminProperties {
    emails =
        emails == null
            ? List.of()
            : emails.stream()
                .map(e -> e.trim().toLowerCase(Locale.ROOT))
                .filter(e -> !e.isEmpty())
                .toList();
  }

  public boolean isAdmin(String email) {
    return emails.contains(email.trim().toLowerCase(Locale.ROOT));
  }
}
