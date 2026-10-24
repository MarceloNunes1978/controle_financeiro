package com.fincontrol.user;

import com.fincontrol.shared.security.AuthenticatedUser;
import com.fincontrol.user.UserAdminService.AdminUserResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Somente administradores (regra em SecurityConfig para /api/admin/**). */
@Tag(name = "Administração")
@RestController
@RequestMapping("/api/admin/users")
@RequiredArgsConstructor
public class UserAdminController {

  private final UserAdminService service;

  @Operation(summary = "Lista os usuários, opcionalmente filtrando pela situação do cadastro")
  @GetMapping
  public List<AdminUserResponse> list(@RequestParam(required = false) UserStatus status) {
    return service.list(status);
  }

  @Operation(summary = "Aprova o cadastro e avisa o usuário por e-mail")
  @PostMapping("/{id}/approve")
  public AdminUserResponse approve(@PathVariable UUID id) {
    return service.approve(id);
  }

  @Operation(summary = "Recusa o cadastro ou bloqueia o usuário, encerrando suas sessões")
  @PostMapping("/{id}/reject")
  public AdminUserResponse reject(
      @PathVariable UUID id, @AuthenticationPrincipal AuthenticatedUser admin) {
    return service.reject(id, admin.id());
  }
}
