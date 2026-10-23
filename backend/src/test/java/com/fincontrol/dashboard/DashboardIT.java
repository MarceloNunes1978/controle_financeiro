package com.fincontrol.dashboard;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fincontrol.support.AbstractIntegrationTest;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import tools.jackson.databind.JsonNode;

class DashboardIT extends AbstractIntegrationTest {

  private String token;
  private String checking;
  private String other;

  @BeforeEach
  void setUp() throws Exception {
    token = registerAndGetToken();
    checking =
        create("/api/accounts", Map.of("type", "CHECKING", "bank", "NUBANK", "nickname", "Conta"))
            .get("id")
            .asString();
    other =
        create("/api/accounts", Map.of("type", "CHECKING", "bank", "ITAU", "nickname", "Outra"))
            .get("id")
            .asString();
    String tag = create("/api/tags", Map.of("name", "viagem")).get("id").asString();

    tx(checking, "2026-03-05", "Salário", "5000.00", null, category("Salário"), null);
    tx(checking, "2026-03-10", "Mercado", "-300.00", null, category("Supermercado"), tag);
    tx(checking, "2026-03-12", "Restaurante", "-100.00", null, category("Restaurantes"), tag);
    // estorno: despesa com valor positivo, abate o gasto da categoria
    tx(
        checking,
        "2026-03-15",
        "Estorno restaurante",
        "50.00",
        "EXPENSE",
        category("Restaurantes"),
        null);
    // transferencia interna nao entra em receitas nem despesas
    tx(checking, "2026-03-20", "Aplicação", "-1000.00", "INTERNAL_TRANSFER", null, null);
    tx(other, "2026-03-21", "Sem categoria", "-25.00", null, null, null);
    tx(checking, "2026-05-02", "Fora do período", "-999.00", null, null, null);
  }

  @Test
  void aggregatesInDatabase() throws Exception {
    mockMvc
        .perform(
            get("/api/dashboard")
                .header(HttpHeaders.AUTHORIZATION, bearer(token))
                .param("from", "2026-02-01")
                .param("to", "2026-04-30"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.summary.income").value("5000.00"))
        .andExpect(jsonPath("$.summary.expenses").value("375.00"))
        .andExpect(jsonPath("$.summary.balance").value("4625.00"))
        // categoria pai soma as subcategorias: 300 + 100 - 50
        .andExpect(jsonPath("$.expensesByCategory[0].name").value("Alimentação"))
        .andExpect(jsonPath("$.expensesByCategory[0].total").value("350.00"))
        .andExpect(jsonPath("$.expensesByCategory[1].name").value("Sem categoria"))
        .andExpect(jsonPath("$.incomeByCategory[0].name").value("Salário"))
        .andExpect(jsonPath("$.incomeByCategory[0].percent").value("100.0"))
        .andExpect(jsonPath("$.expensesByTag[0].name").value("viagem"))
        .andExpect(jsonPath("$.expensesByTag[0].total").value("400.00"))
        // meses sem movimento aparecem zerados
        .andExpect(jsonPath("$.monthly.length()").value(3))
        .andExpect(jsonPath("$.monthly[0].month").value("2026-02"))
        .andExpect(jsonPath("$.monthly[0].expenses").value("0"))
        .andExpect(jsonPath("$.monthly[1].expenses").value("375.00"))
        .andExpect(jsonPath("$.topExpenses[0].description").value("Mercado"))
        .andExpect(jsonPath("$.topExpenses.length()").value(3));
  }

  @Test
  void filtersByAccount() throws Exception {
    mockMvc
        .perform(
            get("/api/dashboard")
                .header(HttpHeaders.AUTHORIZATION, bearer(token))
                .param("from", "2026-03-01")
                .param("to", "2026-03-31")
                .param("accountIds", other))
        .andExpect(jsonPath("$.summary.income").value("0"))
        .andExpect(jsonPath("$.summary.expenses").value("25.00"));
  }

  @Test
  void otherUsersSeeNothing() throws Exception {
    String intruder = registerAndGetToken();
    mockMvc
        .perform(
            get("/api/dashboard")
                .header(HttpHeaders.AUTHORIZATION, bearer(intruder))
                .param("from", "2026-03-01")
                .param("to", "2026-03-31")
                .param("accountIds", checking))
        .andExpect(jsonPath("$.summary.expenses").value("0"))
        .andExpect(jsonPath("$.topExpenses.length()").value(0));
  }

  @Test
  void rejectsInvalidPeriod() throws Exception {
    mockMvc
        .perform(
            get("/api/dashboard")
                .header(HttpHeaders.AUTHORIZATION, bearer(token))
                .param("from", "2026-04-01")
                .param("to", "2026-03-01"))
        .andExpect(status().isUnprocessableContent());
  }

  private void tx(
      String account,
      String date,
      String description,
      String amount,
      String kind,
      String categoryId,
      String tagId)
      throws Exception {
    Map<String, Object> body = new HashMap<>();
    body.put("accountId", account);
    body.put("transactionDate", date);
    body.put("description", description);
    body.put("amount", amount);
    if (kind != null) {
      body.put("kind", kind);
    }
    if (categoryId != null) {
      body.put("categoryId", categoryId);
    }
    if (tagId != null) {
      body.put("tagIds", List.of(tagId));
    }
    create("/api/transactions", body);
  }

  private String category(String name) throws Exception {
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
