package com.fincontrol.alert;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fincontrol.shared.time.AppClock;
import com.fincontrol.support.AbstractIntegrationTest;
import com.icegreen.greenmail.configuration.GreenMailConfiguration;
import com.icegreen.greenmail.junit5.GreenMailExtension;
import com.icegreen.greenmail.util.ServerSetupTest;
import jakarta.mail.internet.MimeMessage;
import java.nio.charset.StandardCharsets;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import tools.jackson.databind.JsonNode;

class BudgetAlertIT extends AbstractIntegrationTest {

  @RegisterExtension
  static final GreenMailExtension GREEN_MAIL =
      new GreenMailExtension(ServerSetupTest.SMTP)
          .withConfiguration(GreenMailConfiguration.aConfig().withDisabledAuthentication());

  @DynamicPropertySource
  static void mail(DynamicPropertyRegistry registry) {
    registry.add("spring.mail.host", () -> "localhost");
    registry.add("spring.mail.port", () -> ServerSetupTest.SMTP.getPort());
  }

  @Autowired private AppClock clock;
  @Autowired private BudgetAlertTriggers triggers;

  private String token;
  private String accountId;
  private String foodId;

  @BeforeEach
  void setUp() throws Exception {
    token = registerAndGetToken();
    accountId =
        create("/api/accounts", Map.of("type", "CHECKING", "bank", "NUBANK", "nickname", "Conta"))
            .get("id")
            .asString();
    foodId = categoryId("Alimentação");
    create(
        "/api/rules", Map.of("pattern", "mercado", "matchType", "CONTAINS", "categoryId", foodId));
    mockMvc
        .perform(
            put("/api/settings")
                .header(HttpHeaders.AUTHORIZATION, bearer(token))
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    toJson(
                        Map.of(
                            "alertsEnabled",
                            true,
                            "alertEmail",
                            "alertas@example.com",
                            "alertThresholds",
                            List.of(80, 100)))))
        .andExpect(status().isOk());
  }

  @Test
  void importCrossingThresholdSendsEmailOnlyOnce() throws Exception {
    JsonNode budget = create("/api/budgets", Map.of("categoryId", foodId, "amount", "100.00"));
    assertThat(budget.get("status").asString()).isEqualTo("OK");

    importCsv("mercado-1.csv", "-85.00", "id-1");
    assertThat(GREEN_MAIL.waitForIncomingEmail(10_000, 1)).isTrue();
    MimeMessage first = GREEN_MAIL.getReceivedMessages()[0];
    assertThat(first.getSubject()).isEqualTo("Orçamento em 80%: Alimentação");
    assertThat(first.getAllRecipients()[0].toString()).isEqualTo("alertas@example.com");
    String html = new String(first.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
    assertThat(html).contains("85,00");

    mockMvc
        .perform(get("/api/budgets").header(HttpHeaders.AUTHORIZATION, bearer(token)))
        .andExpect(jsonPath("$[0].status").value("WARNING"))
        .andExpect(jsonPath("$[0].percent").value("85.0"));

    // nova importacao abaixo do proximo limiar e o job diario nao reenviam o alerta de 80%
    importCsv("mercado-2.csv", "-5.00", "id-2");
    triggers.daily();
    Thread.sleep(1_000);
    assertThat(GREEN_MAIL.getReceivedMessages()).hasSize(1);

    // cruzar 100% gera um novo alerta
    importCsv("mercado-3.csv", "-20.00", "id-3");
    assertThat(GREEN_MAIL.waitForIncomingEmail(10_000, 2)).isTrue();
    assertThat(GREEN_MAIL.getReceivedMessages()[1].getSubject())
        .isEqualTo("Orçamento estourado: Alimentação");
  }

  @Test
  void testEmailEndpoint() throws Exception {
    mockMvc
        .perform(post("/api/settings/test-email").header(HttpHeaders.AUTHORIZATION, bearer(token)))
        .andExpect(status().isNoContent());
    assertThat(GREEN_MAIL.waitForIncomingEmail(5_000, 1)).isTrue();
  }

  private void importCsv(String name, String amount, String id) throws Exception {
    String date = clock.today().format(DateTimeFormatter.ofPattern("dd/MM/yyyy"));
    String csv =
        "Data,Valor,Identificador,Descrição\n" + date + "," + amount + "," + id + ",Mercado Bom\n";
    String preview =
        mockMvc
            .perform(
                multipart("/api/imports")
                    .file(new MockMultipartFile("file", name, "text/csv", csv.getBytes()))
                    .param("accountId", accountId)
                    .header(HttpHeaders.AUTHORIZATION, bearer(token)))
            .andExpect(status().isCreated())
            .andReturn()
            .getResponse()
            .getContentAsString();
    mockMvc
        .perform(
            post("/api/imports/" + readJson(preview).get("id").asString() + "/confirm")
                .header(HttpHeaders.AUTHORIZATION, bearer(token))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{}"))
        .andExpect(status().isOk());
  }

  private String categoryId(String name) throws Exception {
    String body =
        mockMvc
            .perform(get("/api/categories").header(HttpHeaders.AUTHORIZATION, bearer(token)))
            .andReturn()
            .getResponse()
            .getContentAsString();
    for (JsonNode c : readJson(body)) {
      if (c.get("name").asString().equals(name)) {
        return c.get("id").asString();
      }
    }
    throw new IllegalStateException(name);
  }

  private JsonNode create(String path, Object body) throws Exception {
    String response =
        mockMvc
            .perform(
                post(path)
                    .header(HttpHeaders.AUTHORIZATION, bearer(token))
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(toJson(body)))
            .andExpect(status().isCreated())
            .andReturn()
            .getResponse()
            .getContentAsString();
    return readJson(response);
  }
}
