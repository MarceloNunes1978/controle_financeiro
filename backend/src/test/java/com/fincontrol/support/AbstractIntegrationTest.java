package com.fincontrol.support;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Map;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.postgresql.PostgreSQLContainer;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Base para testes de integracao com Postgres real (Testcontainers). O container e compartilhado
 * entre todas as classes de teste (singleton) para acelerar a suite.
 */
@SpringBootTest
@AutoConfigureMockMvc
public abstract class AbstractIntegrationTest {

  protected static final String PASSWORD = "senha-forte-1";

  @ServiceConnection
  protected static final PostgreSQLContainer POSTGRES =
      new PostgreSQLContainer("postgres:17-alpine");

  static {
    POSTGRES.start();
  }

  @Autowired protected MockMvc mockMvc;
  @Autowired protected JsonMapper json;
  @Autowired protected JdbcTemplate jdbc;

  protected String toJson(Object value) {
    return json.writeValueAsString(value);
  }

  protected JsonNode readJson(String body) {
    return json.readTree(body);
  }

  /** Registra um usuario novo, aprova o cadastro e devolve o access token. */
  protected String registerAndGetToken() throws Exception {
    String email = "user-" + UUID.randomUUID() + "@example.com";
    register(email);
    approve(email);
    return login(email);
  }

  protected void register(String email) throws Exception {
    mockMvc
        .perform(
            post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(toJson(Map.of("name", "Teste", "email", email, "password", PASSWORD))))
        .andExpect(status().isCreated());
  }

  /** Aprova direto no banco (o fluxo pela API e coberto em AuthControllerIT). */
  protected void approve(String email) {
    jdbc.update("update app_user set status = 'APPROVED' where email = ?", email);
  }

  protected String login(String email) throws Exception {
    String body =
        mockMvc
            .perform(
                post("/api/auth/login")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(toJson(Map.of("email", email, "password", PASSWORD))))
            .andExpect(status().isOk())
            .andReturn()
            .getResponse()
            .getContentAsString();
    return readJson(body).get("accessToken").asString();
  }

  protected static String bearer(String token) {
    return "Bearer " + token;
  }
}
