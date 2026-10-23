package com.fincontrol.auth;

import com.fincontrol.auth.AuthDtos.AuthResponse;
import com.fincontrol.auth.AuthDtos.AuthResult;
import com.fincontrol.auth.AuthDtos.LoginRequest;
import com.fincontrol.auth.AuthDtos.RegisterRequest;
import com.fincontrol.auth.AuthDtos.UserResponse;
import com.fincontrol.category.DefaultCategorySeeder;
import com.fincontrol.shared.error.ConflictException;
import com.fincontrol.shared.error.NotFoundException;
import com.fincontrol.shared.security.AuthenticatedUser;
import com.fincontrol.shared.security.JwtService;
import com.fincontrol.user.User;
import com.fincontrol.user.UserRepository;
import com.fincontrol.user.UserSettings;
import com.fincontrol.user.UserSettingsRepository;
import java.util.Locale;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AuthService {

  private final UserRepository userRepository;
  private final UserSettingsRepository settingsRepository;
  private final DefaultCategorySeeder categorySeeder;
  private final PasswordEncoder passwordEncoder;
  private final JwtService jwtService;
  private final RefreshTokenService refreshTokenService;

  @Transactional
  public AuthResult register(RegisterRequest request) {
    String email = normalizeEmail(request.email());
    if (userRepository.existsByEmailIgnoreCase(email)) {
      throw new ConflictException("Já existe uma conta com este e-mail.");
    }
    User user =
        // flush: o seeder usa JDBC direto e precisa do usuario ja gravado (FK category.user_id)
        userRepository.saveAndFlush(
            new User(request.name().trim(), email, passwordEncoder.encode(request.password())));
    settingsRepository.save(new UserSettings(user.getId(), email));
    categorySeeder.seedFor(user.getId());
    return issueTokens(user);
  }

  @Transactional
  public AuthResult login(LoginRequest request) {
    User user =
        userRepository
            .findByEmailIgnoreCase(normalizeEmail(request.email()))
            .filter(u -> passwordEncoder.matches(request.password(), u.getPasswordHash()))
            .orElseThrow(() -> new BadCredentialsException("Credenciais inválidas"));
    return issueTokens(user);
  }

  @Transactional(noRollbackFor = BadCredentialsException.class)
  public AuthResult refresh(String refreshToken) {
    if (refreshToken == null || refreshToken.isBlank()) {
      throw new BadCredentialsException("Refresh token ausente");
    }
    UUID userId = refreshTokenService.consume(refreshToken);
    User user =
        userRepository
            .findById(userId)
            .orElseThrow(() -> new BadCredentialsException("Usuário inexistente"));
    return issueTokens(user);
  }

  public void logout(String refreshToken) {
    if (refreshToken != null && !refreshToken.isBlank()) {
      refreshTokenService.revoke(refreshToken);
    }
  }

  @Transactional(readOnly = true)
  public UserResponse me(UUID userId) {
    return userRepository
        .findById(userId)
        .map(AuthService::toResponse)
        .orElseThrow(() -> new NotFoundException("Usuário não encontrado."));
  }

  private AuthResult issueTokens(User user) {
    String access =
        jwtService.generateAccessToken(
            new AuthenticatedUser(user.getId(), user.getEmail(), user.getName()));
    String refresh = refreshTokenService.issue(user.getId());
    return new AuthResult(
        new AuthResponse(access, jwtService.accessTokenTtlSeconds(), toResponse(user)), refresh);
  }

  private static UserResponse toResponse(User user) {
    return new UserResponse(user.getId(), user.getName(), user.getEmail());
  }

  private static String normalizeEmail(String email) {
    return email.trim().toLowerCase(Locale.ROOT);
  }
}
