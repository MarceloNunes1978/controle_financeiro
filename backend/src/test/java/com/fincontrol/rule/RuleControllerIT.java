package com.fincontrol.rule;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fincontrol.support.AbstractIntegrationTest;
import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import tools.jackson.databind.JsonNode;

class RuleControllerIT extends AbstractIntegrationTest {

  private String token;
  private String accountId;

  @BeforeEach
  void setUp() throws Exception {
    token = registerAndGetToken();
    accountId =
        create("/api/accounts", Map.of("type", "CHECKING", "bank", "NUBANK", "nickname", "Conta"))
            .get("id")
            .asString();
    for (String d : new String[] {"UBER TRIP", "Uber Eats", "Padaria"}) {
      Map<String, Object> tx = new HashMap<>();
      tx.put("accountId", accountId);
      tx.put("transactionDate", "2026-03-01");
      tx.put("description", d);
      tx.put("amount", "-10.00");
      create("/api/transactions", tx);
    }
  }

  @Test
  void previewAndReapply() throws Exception {
    String category = firstCategoryId();

    mockMvc
        .perform(
            post("/api/rules/preview")
                .header(HttpHeaders.AUTHORIZATION, bearer(token))
                .contentType(MediaType.APPLICATION_JSON)
                .content(toJson(Map.of("pattern", "uber", "matchType", "CONTAINS"))))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.matches").value(2));

    create(
        "/api/rules", Map.of("pattern", "uber", "matchType", "CONTAINS", "categoryId", category));

    mockMvc
        .perform(
            post("/api/rules/reapply")
                .header(HttpHeaders.AUTHORIZATION, bearer(token))
                .contentType(MediaType.APPLICATION_JSON)
                .content(toJson(Map.of("onlyUncategorized", true))))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.evaluated").value(3))
        .andExpect(jsonPath("$.updated").value(2));

    mockMvc
        .perform(
            get("/api/transactions")
                .header(HttpHeaders.AUTHORIZATION, bearer(token))
                .param("uncategorized", "true"))
        .andExpect(jsonPath("$.totalElements").value(1));
  }

  @Test
  void invalidRulesAreRejected() throws Exception {
    mockMvc
        .perform(
            post("/api/rules")
                .header(HttpHeaders.AUTHORIZATION, bearer(token))
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    toJson(
                        Map.of("pattern", "([a-z", "matchType", "REGEX", "markAsTransfer", true))))
        .andExpect(status().isUnprocessableContent())
        .andExpect(
            jsonPath("$.detail")
                .value(org.hamcrest.Matchers.startsWith("Expressão regular inválida")));

    mockMvc
        .perform(
            post("/api/rules")
                .header(HttpHeaders.AUTHORIZATION, bearer(token))
                .contentType(MediaType.APPLICATION_JSON)
                .content(toJson(Map.of("pattern", "x", "matchType", "CONTAINS"))))
        .andExpect(status().isUnprocessableContent());
  }

  private String firstCategoryId() throws Exception {
    String body =
        mockMvc
            .perform(get("/api/categories").header(HttpHeaders.AUTHORIZATION, bearer(token)))
            .andReturn()
            .getResponse()
            .getContentAsString();
    return readJson(body).get(0).get("id").asString();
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
