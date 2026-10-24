package com.fincontrol.auth;

import com.fincontrol.auth.AuthDtos.AuthResponse;
import com.fincontrol.auth.AuthDtos.AuthResult;
import com.fincontrol.auth.AuthDtos.LoginRequest;
import com.fincontrol.auth.AuthDtos.RegisterRequest;
import com.fincontrol.auth.AuthDtos.RegisterResponse;
import com.fincontrol.auth.AuthDtos.UserResponse;
import com.fincontrol.shared.security.AuthenticatedUser;
import com.fincontrol.shared.security.SecurityProperties;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.time.Duration;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Autenticação")
@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

  static final String REFRESH_COOKIE = "fc_refresh";
  private static final String COOKIE_PATH = "/api/auth";

  private final AuthService authService;
  private final SecurityProperties securityProperties;

  @Operation(summary = "Cria um usuário, que só entra depois da aprovação de um administrador")
  @PostMapping("/register")
  @ResponseStatus(HttpStatus.CREATED)
  public RegisterResponse register(@Valid @RequestBody RegisterRequest request) {
    return authService.register(request);
  }

  @Operation(summary = "Autentica com e-mail e senha")
  @PostMapping("/login")
  public ResponseEntity<AuthResponse> login(@Valid @RequestBody LoginRequest request) {
    return withRefreshCookie(HttpStatus.OK, authService.login(request));
  }

  @Operation(summary = "Troca o refresh token (cookie) por um novo par de tokens")
  @PostMapping("/refresh")
  public ResponseEntity<AuthResponse> refresh(
      @CookieValue(name = REFRESH_COOKIE, required = false) String refreshToken) {
    return withRefreshCookie(HttpStatus.OK, authService.refresh(refreshToken));
  }

  @Operation(summary = "Encerra a sessão e revoga o refresh token")
  @PostMapping("/logout")
  public ResponseEntity<Void> logout(
      @CookieValue(name = REFRESH_COOKIE, required = false) String refreshToken) {
    authService.logout(refreshToken);
    return ResponseEntity.noContent()
        .header(HttpHeaders.SET_COOKIE, refreshCookie("", Duration.ZERO).toString())
        .build();
  }

  @Operation(summary = "Dados do usuário autenticado")
  @GetMapping("/me")
  public UserResponse me(@AuthenticationPrincipal AuthenticatedUser user) {
    return authService.me(user.id());
  }

  private ResponseEntity<AuthResponse> withRefreshCookie(HttpStatus status, AuthResult result) {
    ResponseCookie cookie =
        refreshCookie(result.refreshToken(), securityProperties.refreshTokenTtl());
    return ResponseEntity.status(status)
        .header(HttpHeaders.SET_COOKIE, cookie.toString())
        .body(result.response());
  }

  private ResponseCookie refreshCookie(String value, Duration maxAge) {
    return ResponseCookie.from(REFRESH_COOKIE, value)
        .httpOnly(true)
        .secure(securityProperties.refreshCookieSecure())
        .sameSite("Strict")
        .path(COOKIE_PATH)
        .maxAge(maxAge)
        .build();
  }
}
