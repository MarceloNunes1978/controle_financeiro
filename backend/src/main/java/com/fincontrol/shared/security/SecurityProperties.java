package com.fincontrol.shared.security;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties(prefix = "app.security")
public record SecurityProperties(
    @NotNull Jwt jwt, @NotNull Duration refreshTokenTtl, boolean refreshCookieSecure) {

  public record Jwt(@NotBlank String secret, @NotNull Duration accessTokenTtl) {}
}
