package com.fincontrol.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.cookie;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fincontrol.support.AbstractIntegrationTest;
import jakarta.servlet.http.Cookie;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MvcResult;

class AuthControllerIT extends AbstractIntegrationTest {

  @Autowired private JdbcTemplate jdbc;

  @Test
  void registerSeedsCategoriesAndReturnsTokens() throws Exception {
    MvcResult result = register("maria@example.com");

    String body = result.getResponse().getContentAsString();
    assertThat(readJson(body).get("accessToken").asString()).isNotBlank();
    String userId = readJson(body).get("user").get("id").asString();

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

    String setCookie = result.getResponse().getHeader(HttpHeaders.SET_COOKIE);
    assertThat(setCookie)
        .contains("HttpOnly")
        .contains("SameSite=Strict")
        .contains("Path=/api/auth");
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

    MvcResult login =
        mockMvc
            .perform(
                post("/api/auth/login")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(
                        toJson(Map.of("email", "joao@example.com", "password", "senha-forte-1"))))
            .andExpect(status().isOk())
            .andExpect(cookie().httpOnly(AuthController.REFRESH_COOKIE, true))
            .andReturn();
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

    mockMvc
        .perform(
            post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(toJson(Map.of("email", "pedro@example.com", "password", "errada-123"))))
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

  private MvcResult register(String email) throws Exception {
    return mockMvc
        .perform(
            post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(registerBody(email)))
        .andExpect(status().isCreated())
        .andReturn();
  }

  private String registerBody(String email) {
    return toJson(Map.of("name", "Pessoa", "email", email, "password", "senha-forte-1"));
  }
}
