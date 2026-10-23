package com.fincontrol.auth;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.UUID;

public final class AuthDtos {

  private AuthDtos() {}

  public record RegisterRequest(
      @NotBlank(message = "Informe seu nome") @Size(max = 120) String name,
      @NotBlank(message = "Informe o e-mail") @Email(message = "E-mail inválido") @Size(max = 180)
          String email,
      @NotBlank(message = "Informe a senha")
          @Size(min = 8, max = 72, message = "A senha deve ter entre 8 e 72 caracteres")
          String password) {}

  public record LoginRequest(
      @NotBlank(message = "Informe o e-mail") @Email(message = "E-mail inválido") String email,
      @NotBlank(message = "Informe a senha") String password) {}

  public record UserResponse(UUID id, String name, String email) {}

  public record AuthResponse(String accessToken, long expiresIn, UserResponse user) {}

  /** Resultado interno: o refresh token vai em cookie httpOnly, nunca no corpo. */
  public record AuthResult(AuthResponse response, String refreshToken) {}
}
