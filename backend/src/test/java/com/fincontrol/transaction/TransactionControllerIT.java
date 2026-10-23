package com.fincontrol.transaction;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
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

class TransactionControllerIT extends AbstractIntegrationTest {

  private String token;
  private String checkingId;
  private String cardId;

  @BeforeEach
  void setUp() throws Exception {
    token = registerAndGetToken();
    checkingId =
        create(
                "/api/accounts",
                Map.of("type", "CHECKING", "bank", "NUBANK", "nickname", "Nubank pessoal"))
            .get("id")
            .asString();
    cardId =
        create(
                "/api/accounts",
                Map.of(
                    "type", "CREDIT_CARD",
                    "bank", "ITAU",
                    "nickname", "Itaú cartão",
                    "cardLastDigits", "3345",
                    "closingDay", 4,
                    "dueDay", 11))
            .get("id")
            .asString();
  }

  @Test
  void cardWithoutClosingDayIsRejected() throws Exception {
    mockMvc
        .perform(
            post("/api/accounts")
                .header(HttpHeaders.AUTHORIZATION, bearer(token))
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    toJson(Map.of("type", "CREDIT_CARD", "bank", "ITAU", "nickname", "Sem dias"))))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.errors.cardInfoComplete").exists());
  }

  @Test
  void duplicateNicknameIsConflict() throws Exception {
    mockMvc
        .perform(
            post("/api/accounts")
                .header(HttpHeaders.AUTHORIZATION, bearer(token))
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    toJson(
                        Map.of("type", "CHECKING", "bank", "ITAU", "nickname", "nubank PESSOAL"))))
        .andExpect(status().isConflict());
  }

  @Test
  void manualCardTransactionUsesInvoiceCompetence() throws Exception {
    JsonNode tx = createTx(cardId, "2026-03-05", "Farmácia", "-45.90", null);

    assertThat(tx.get("competenceDate").asString()).isEqualTo("2026-04-11");
    assertThat(tx.get("kind").asString()).isEqualTo("EXPENSE");
    assertThat(tx.get("amount").asString()).isEqualTo("-45.90");
    assertThat(tx.get("accountNickname").asString()).isEqualTo("Itaú cartão");
  }

  @Test
  void searchFiltersSortsAndPaginates() throws Exception {
    String food = categoryId("Alimentação");
    String groceries = categoryId("Supermercado");
    createTx(checkingId, "2026-03-02", "Mercado bairro", "-120.00", groceries);
    createTx(checkingId, "2026-03-10", "Salário", "5000.00", null);
    createTx(checkingId, "2026-04-01", "Padaria", "-15.50", food);

    // filtro pela categoria pai inclui subcategorias
    mockMvc
        .perform(
            get("/api/transactions")
                .header(HttpHeaders.AUTHORIZATION, bearer(token))
                .param("categoryIds", food)
                .param("sort", "amount,asc"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.totalElements").value(2))
        .andExpect(jsonPath("$.content[0].description").value("Mercado bairro"));

    mockMvc
        .perform(
            get("/api/transactions")
                .header(HttpHeaders.AUTHORIZATION, bearer(token))
                .param("from", "2026-03-01")
                .param("to", "2026-03-31")
                .param("kinds", "INCOME"))
        .andExpect(jsonPath("$.totalElements").value(1))
        .andExpect(jsonPath("$.content[0].description").value("Salário"));

    mockMvc
        .perform(
            get("/api/transactions")
                .header(HttpHeaders.AUTHORIZATION, bearer(token))
                .param("search", "PADA")
                .param("minAmount", "10")
                .param("maxAmount", "20"))
        .andExpect(jsonPath("$.totalElements").value(1));

    mockMvc
        .perform(
            get("/api/transactions")
                .header(HttpHeaders.AUTHORIZATION, bearer(token))
                .param("size", "2")
                .param("page", "1"))
        .andExpect(jsonPath("$.totalElements").value(3))
        .andExpect(jsonPath("$.totalPages").value(2))
        .andExpect(jsonPath("$.content.length()").value(1));
  }

  @Test
  void batchUpdateSetsCategoryAndTags() throws Exception {
    String a = createTx(checkingId, "2026-03-02", "Uber", "-20.00", null).get("id").asString();
    String b = createTx(checkingId, "2026-03-03", "99", "-18.00", null).get("id").asString();
    String tag = create("/api/tags", Map.of("name", "Viagem 2026")).get("id").asString();
    String ride = categoryId("App de transporte");

    mockMvc
        .perform(
            patch("/api/transactions/batch")
                .header(HttpHeaders.AUTHORIZATION, bearer(token))
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    toJson(
                        Map.of(
                            "ids", List.of(a, b), "categoryId", ride, "addTagIds", List.of(tag)))))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.updated").value(2));

    mockMvc
        .perform(
            get("/api/transactions")
                .header(HttpHeaders.AUTHORIZATION, bearer(token))
                .param("tagIds", tag))
        .andExpect(jsonPath("$.totalElements").value(2))
        .andExpect(jsonPath("$.content[0].category.name").value("App de transporte"))
        .andExpect(jsonPath("$.content[0].tags[0].name").value("viagem-2026"));
  }

  @Test
  void exportsCsv() throws Exception {
    createTx(checkingId, "2026-03-02", "Mercado", "-120.50", null);

    String csv =
        mockMvc
            .perform(
                get("/api/transactions/export").header(HttpHeaders.AUTHORIZATION, bearer(token)))
            .andExpect(status().isOk())
            .andReturn()
            .getResponse()
            .getContentAsString(java.nio.charset.StandardCharsets.UTF_8);

    assertThat(csv).startsWith("﻿Data;").contains("02/03/2026").contains("-120,50");
  }

  @Test
  void exportWithBrowserAcceptHeaders() throws Exception {
    createTx(checkingId, "2026-03-02", "Mercado", "-120.50", null);

    // o que o frontend envia no download, com os filtros da tela (page/sort incluidos)
    mockMvc
        .perform(
            get("/api/transactions/export")
                .header(HttpHeaders.AUTHORIZATION, bearer(token))
                .header(HttpHeaders.ACCEPT, "text/csv, application/problem+json")
                .param("page", "0")
                .param("sort", "competenceDate,desc"))
        .andExpect(status().isOk())
        .andExpect(
            result -> assertThat(result.getResponse().getContentType()).startsWith("text/csv"));

    // Accept so de JSON nao pode cair em GET /{id} ("Failed to convert 'id'")
    mockMvc
        .perform(
            get("/api/transactions/export")
                .header(HttpHeaders.AUTHORIZATION, bearer(token))
                .header(HttpHeaders.ACCEPT, MediaType.APPLICATION_JSON_VALUE))
        .andExpect(status().isNotAcceptable());
  }

  @Test
  void usersCannotSeeOrTouchEachOthersData() throws Exception {
    String txId =
        createTx(checkingId, "2026-03-02", "Privado", "-10.00", null).get("id").asString();
    String intruder = registerAndGetToken();

    mockMvc
        .perform(
            get("/api/transactions/" + txId).header(HttpHeaders.AUTHORIZATION, bearer(intruder)))
        .andExpect(status().isNotFound());
    mockMvc
        .perform(
            get("/api/accounts/" + checkingId).header(HttpHeaders.AUTHORIZATION, bearer(intruder)))
        .andExpect(status().isNotFound());
    mockMvc
        .perform(
            delete("/api/transactions/" + txId).header(HttpHeaders.AUTHORIZATION, bearer(intruder)))
        .andExpect(status().isNotFound());
    mockMvc
        .perform(get("/api/transactions").header(HttpHeaders.AUTHORIZATION, bearer(intruder)))
        .andExpect(jsonPath("$.totalElements").value(0));

    // nao pode lancar na conta de outro usuario
    Map<String, Object> body = new HashMap<>();
    body.put("accountId", checkingId);
    body.put("transactionDate", "2026-03-02");
    body.put("description", "x");
    body.put("amount", "-1.00");
    mockMvc
        .perform(
            post("/api/transactions")
                .header(HttpHeaders.AUTHORIZATION, bearer(intruder))
                .contentType(MediaType.APPLICATION_JSON)
                .content(toJson(body)))
        .andExpect(status().isNotFound());
  }

  @Test
  void manualTransactionCanChangeAmountOnUpdate() throws Exception {
    JsonNode tx = createTx(checkingId, "2026-03-02", "Mercado", "-50.00", null);
    Map<String, Object> body = new HashMap<>();
    body.put("description", "Mercado do bairro");
    body.put("kind", "EXPENSE");
    body.put("amount", "-70.00");

    mockMvc
        .perform(
            put("/api/transactions/" + tx.get("id").asString())
                .header(HttpHeaders.AUTHORIZATION, bearer(token))
                .contentType(MediaType.APPLICATION_JSON)
                .content(toJson(body)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.description").value("Mercado do bairro"))
        // lancamento manual pode mudar o valor
        .andExpect(jsonPath("$.amount").value("-70.00"));
  }

  private JsonNode createTx(
      String accountId, String date, String description, String amount, String categoryId)
      throws Exception {
    Map<String, Object> body = new HashMap<>();
    body.put("accountId", accountId);
    body.put("transactionDate", date);
    body.put("description", description);
    body.put("amount", amount);
    if (categoryId != null) {
      body.put("categoryId", categoryId);
    }
    return create("/api/transactions", body);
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
    throw new IllegalStateException("categoria " + name + " nao encontrada");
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
