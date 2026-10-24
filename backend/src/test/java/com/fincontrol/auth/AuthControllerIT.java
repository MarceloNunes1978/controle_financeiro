package com.fincontrol.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.cookie;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fincontrol.support.AbstractIntegrationTest;
import jakarta.servlet.http.Cookie;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;

class AuthControllerIT extends AbstractIntegrationTest {

  @Test
  void registerSeedsCategoriesAndWaitsForApproval() throws Exception {
    mockMvc
        .perform(
            post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(registerBody("maria@example.com")))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.status").value("PENDING"))
        .andExpect(jsonPath("$.accessToken").doesNotExist())
        .andExpect(header().doesNotExist(HttpHeaders.SET_COOKIE));

    String userId = userId("maria@example.com");
    Integer categories =
        jdbc.queryForObject(
            "select count(*) from category where user_id = ?::uuid", Integer.class, userId);
    Integer subcategories =
        jdbc.queryForObject(
            "select count(*) from category where user_id = ?::uuid and parent_id is not null",
            Integer.class,
            userId);
    Integer catalog = jdbc.queryForObject("select count(*) from default_category", Integer.class);
    assertThat(categories).isEqualTo(catalog);
    assertThat(subcategories).isPositive();
  }

  @Test
  void pendingUserCannotLogIn() throws Exception {
    register("pendente@example.com");

    attemptLogin("pendente@example.com", PASSWORD)
        .andExpect(status().isForbidden())
        .andExpect(
            jsonPath("$.detail")
                .value("Seu cadastro ainda aguarda a aprovação de um administrador."));
  }

  @Test
  void pendingStatusIsNotRevealedWithoutThePassword() throws Exception {
    register("segredo@example.com");

    attemptLogin("segredo@example.com", "errada-123")
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.detail").value("E-mail ou senha inválidos."));
  }

  @Test
  void adminApprovesAndUserLogsIn() throws Exception {
    String admin = adminToken("chefe@example.com");
    register("ana@example.com");
    String id = userId("ana@example.com");

    mockMvc
        .perform(
            get("/api/admin/users")
                .param("status", "PENDING")
                .header(HttpHeaders.AUTHORIZATION, bearer(admin)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$[?(@.email == 'ana@example.com')].status").value("PENDING"));

    mockMvc
        .perform(
            post("/api/admin/users/{id}/approve", id)
                .header(HttpHeaders.AUTHORIZATION, bearer(admin)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.status").value("APPROVED"))
        .andExpect(jsonPath("$.reviewedAt").isNotEmpty());

    attemptLogin("ana@example.com", PASSWORD)
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.user.role").value("USER"));
  }

  @Test
  void rejectedUserLosesSessionsAndCannotLogIn() throws Exception {
    String admin = adminToken("gerente@example.com");
    register("bia@example.com");
    approve("bia@example.com");
    Cookie refresh =
        attemptLogin("bia@example.com", PASSWORD)
            .andReturn()
            .getResponse()
            .getCookie(AuthController.REFRESH_COOKIE);

    mockMvc
        .perform(
            post("/api/admin/users/{id}/reject", userId("bia@example.com"))
                .header(HttpHeaders.AUTHORIZATION, bearer(admin)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.status").value("REJECTED"));

    mockMvc.perform(post("/api/auth/refresh").cookie(refresh)).andExpect(status().isUnauthorized());
    attemptLogin("bia@example.com", PASSWORD)
        .andExpect(status().isForbidden())
        .andExpect(
            jsonPath("$.detail").value("Seu acesso não foi liberado. Fale com o administrador."));
  }

  @Test
  void adminCannotBeRejected() throws Exception {
    String admin = adminToken("dono@example.com");

    mockMvc
        .perform(
            post("/api/admin/users/{id}/reject", userId("dono@example.com"))
                .header(HttpHeaders.AUTHORIZATION, bearer(admin)))
        .andExpect(status().isUnprocessableContent())
        .andExpect(jsonPath("$.detail").value("Não é possível bloquear um administrador."));
  }

  @Test
  void regularUserCannotUseAdminApi() throws Exception {
    String token = registerAndGetToken();

    mockMvc
        .perform(get("/api/admin/users").header(HttpHeaders.AUTHORIZATION, bearer(token)))
        .andExpect(status().isForbidden())
        .andExpect(jsonPath("$.title").value("Acesso negado"));
  }

  @Test
  void duplicateEmailReturnsConflict() throws Exception {
    register("dup@example.com");

    mockMvc
        .perform(
            post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(registerBody("DUP@example.com")))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.detail").value("Já existe uma conta com este e-mail."));
  }

  @Test
  void validationErrorsUseProblemDetails() throws Exception {
    mockMvc
        .perform(
            post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(toJson(Map.of("name", "", "email", "x", "password", "123"))))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.title").value("Dados inválidos"))
        .andExpect(jsonPath("$.errors.email").value("E-mail inválido"))
        .andExpect(jsonPath("$.errors.password").exists());
  }

  @Test
  void loginMeRefreshAndLogoutFlow() throws Exception {
    register("joao@example.com");
    approve("joao@example.com");

    MvcResult login =
        attemptLogin("joao@example.com", PASSWORD)
            .andExpect(status().isOk())
            .andExpect(cookie().httpOnly(AuthController.REFRESH_COOKIE, true))
            .andReturn();
    String setCookie = login.getResponse().getHeader(HttpHeaders.SET_COOKIE);
    assertThat(setCookie)
        .contains("HttpOnly")
        .contains("SameSite=Strict")
        .contains("Path=/api/auth");
    String access =
        readJson(login.getResponse().getContentAsString()).get("accessToken").asString();
    Cookie refresh = login.getResponse().getCookie(AuthController.REFRESH_COOKIE);

    mockMvc
        .perform(get("/api/auth/me").header(HttpHeaders.AUTHORIZATION, bearer(access)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.email").value("joao@example.com"));

    MvcResult refreshed =
        mockMvc
            .perform(post("/api/auth/refresh").cookie(refresh))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.accessToken").isNotEmpty())
            .andReturn();
    Cookie rotated = refreshed.getResponse().getCookie(AuthController.REFRESH_COOKIE);
    assertThat(rotated.getValue()).isNotEqualTo(refresh.getValue());

    // Reutilizar o token antigo e rejeitado e derruba a sessao rotacionada.
    mockMvc.perform(post("/api/auth/refresh").cookie(refresh)).andExpect(status().isUnauthorized());
    mockMvc.perform(post("/api/auth/refresh").cookie(rotated)).andExpect(status().isUnauthorized());

    mockMvc.perform(post("/api/auth/logout").cookie(rotated)).andExpect(status().isNoContent());
  }

  @Test
  void wrongPasswordReturns401() throws Exception {
    register("pedro@example.com");
    approve("pedro@example.com");

    attemptLogin("pedro@example.com", "errada-123")
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.detail").value("E-mail ou senha inválidos."));
  }

  @Test
  void protectedEndpointWithoutTokenReturns401ProblemDetails() throws Exception {
    mockMvc
        .perform(get("/api/auth/me"))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.title").value("Não autenticado"));
  }

  @Test
  void healthIsPublic() throws Exception {
    mockMvc.perform(get("/actuator/health")).andExpect(status().isOk());
  }

  /** Cria um administrador direto no banco (o papel vale a partir do login). */
  private String adminToken(String email) throws Exception {
    register(email);
    jdbc.update("update app_user set status = 'APPROVED', role = 'ADMIN' where email = ?", email);
    return login(email);
  }

  private ResultActions attemptLogin(String email, String password) throws Exception {
    return mockMvc.perform(
        post("/api/auth/login")
            .contentType(MediaType.APPLICATION_JSON)
            .content(toJson(Map.of("email", email, "password", password))));
  }

  private String userId(String email) {
    return jdbc.queryForObject(
        "select id::text from app_user where email = ?", String.class, email);
  }

  private String registerBody(String email) {
    return toJson(Map.of("name", "Pessoa", "email", email, "password", PASSWORD));
  }
}
