package com.fincontrol.importing;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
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
import org.springframework.mock.web.MockMultipartFile;
import tools.jackson.databind.JsonNode;

class ImportFlowIT extends AbstractIntegrationTest {

  private String token;
  private String cardId;
  private String checkingId;

  @BeforeEach
  void setUp() throws Exception {
    token = registerAndGetToken();
    cardId =
        post(
                "/api/accounts",
                Map.of(
                    "type",
                    "CREDIT_CARD",
                    "bank",
                    "ITAU",
                    "nickname",
                    "Itaú 3345",
                    "cardLastDigits",
                    "3345",
                    "closingDay",
                    4,
                    "dueDay",
                    11))
            .get("id")
            .asString();
    checkingId =
        post("/api/accounts", Map.of("type", "CHECKING", "bank", "NUBANK", "nickname", "Nubank"))
            .get("id")
            .asString();
  }

  @Test
  void previewConfirmDeduplicateAndUndo() throws Exception {
    JsonNode preview = upload(cardId, "itau/fatura-20250611.csv");

    assertThat(preview.get("invoiceDueDate").asString()).isEqualTo("2025-06-11");
    assertThat(preview.get("summary").get("total").asInt()).isEqualTo(13);
    assertThat(preview.get("summary").get("toImport").asInt()).isEqualTo(12);
    assertThat(preview.get("summary").get("errors").asInt()).isEqualTo(1);
    assertThat(preview.get("summary").get("duplicates").asInt()).isZero();

    JsonNode installment = item(preview, "BF BOULEVARD");
    assertThat(installment.get("installmentNumber").asInt()).isEqualTo(9);
    assertThat(installment.get("installmentTotal").asInt()).isEqualTo(10);
    assertThat(installment.get("description").asString()).isEqualTo("224 - BF BOULEVARD");
    assertThat(installment.get("competenceDate").asString()).isEqualTo("2025-06-11");
    assertThat(item(preview, "PAGAMENTO EFETUADO").get("kind").asString())
        .isEqualTo("INTERNAL_TRANSFER");
    assertThat(item(preview, "ESTORNO").get("kind").asString()).isEqualTo("EXPENSE");

    // usuario ajusta a categoria de uma linha e pula outra
    String food = categoryId("Restaurantes");
    String academia = item(preview, "SUA ACADEMIA").get("id").asString();
    String restaurante = item(preview, "DMARIA").get("id").asString();
    Map<String, Object> override = new HashMap<>();
    override.put("id", restaurante);
    override.put("categoryId", food);
    override.put("kind", "EXPENSE");
    override.put("tagIds", List.of());
    override.put("skip", false);
    Map<String, Object> skip = new HashMap<>();
    skip.put("id", academia);
    skip.put("skip", true);

    JsonNode confirmed =
        post(
            "/api/imports/" + preview.get("id").asString() + "/confirm",
            Map.of("items", List.of(override, skip)),
            200);
    assertThat(confirmed.get("imported").asInt()).isEqualTo(11);
    assertThat(confirmed.get("skipped").asInt()).isEqualTo(1);
    assertThat(confirmed.get("errors").asInt()).isEqualTo(1);

    mockMvc
        .perform(
            get("/api/transactions")
                .header(HttpHeaders.AUTHORIZATION, bearer(token))
                .param("search", "DMARIA"))
        .andExpect(jsonPath("$.content[0].category.name").value("Restaurantes"));

    // reimportar o mesmo arquivo: tudo o que foi importado aparece como duplicado
    JsonNode again = upload(cardId, "itau/fatura-20250611.csv");
    assertThat(again.get("summary").get("duplicates").asInt()).isEqualTo(11);
    assertThat(again.get("summary").get("toImport").asInt()).isEqualTo(1); // a linha pulada
    mockMvc
        .perform(
            delete("/api/imports/" + again.get("id").asString())
                .header(HttpHeaders.AUTHORIZATION, bearer(token)))
        .andExpect(status().isNoContent());

    // desfazer a importacao confirmada remove as transacoes
    mockMvc
        .perform(
            delete("/api/imports/" + preview.get("id").asString())
                .header(HttpHeaders.AUTHORIZATION, bearer(token)))
        .andExpect(status().isNoContent());
    mockMvc
        .perform(get("/api/transactions").header(HttpHeaders.AUTHORIZATION, bearer(token)))
        .andExpect(jsonPath("$.totalElements").value(0));
  }

  @Test
  void rulesAreAppliedDuringImport() throws Exception {
    String groceries = categoryId("Supermercado");
    post(
        "/api/rules",
        Map.of("pattern", "cacau show", "matchType", "CONTAINS", "categoryId", groceries));

    JsonNode preview = upload(checkingId, "nubank/conta-2026-04.csv");

    assertThat(item(preview, "CACAU SHOW").get("categoryId").asString()).isEqualTo(groceries);
    assertThat(item(preview, "Pagamento de fatura").get("kind").asString())
        .isEqualTo("INTERNAL_TRANSFER");
    assertThat(item(preview, "MARIA TESTE").get("description").asString())
        .isEqualTo("Transferência enviada pelo Pix - MARIA TESTE");
    // conta corrente nao tem competencia de fatura
    assertThat(preview.get("invoiceDueDate").isNull()).isTrue();
  }

  @Test
  void pairsTransfersBetweenOwnAccounts() throws Exception {
    // o usuario de teste chama "Teste"; a transferencia cita o nome dele
    String itauChecking =
        post("/api/accounts", Map.of("type", "CHECKING", "bank", "ITAU", "nickname", "Itaú CC"))
            .get("id")
            .asString();
    Map<String, Object> out = new HashMap<>();
    out.put("accountId", itauChecking);
    out.put("transactionDate", "2026-04-08");
    out.put("description", "PIX TRANSF TESTE08/04");
    out.put("amount", "-7000.00");
    post("/api/transactions", out);

    String csv =
        "Data,Valor,Identificador,Descrição\n"
            + "08/04/2026,7000.00,id-1,Transferência recebida pelo Pix - TESTE DA SILVA - ITAÚ\n";
    JsonNode preview = uploadBytes(checkingId, "conta.csv", csv.getBytes());
    JsonNode confirmed =
        post("/api/imports/" + preview.get("id").asString() + "/confirm", Map.of(), 200);

    assertThat(confirmed.get("transfersPaired").asInt()).isEqualTo(1);
    mockMvc
        .perform(
            get("/api/transactions")
                .header(HttpHeaders.AUTHORIZATION, bearer(token))
                .param("kinds", "INTERNAL_TRANSFER"))
        .andExpect(jsonPath("$.totalElements").value(2));
  }

  @Test
  void rejectsUnsupportedOrDisguisedFiles() throws Exception {
    mockMvc
        .perform(
            multipart("/api/imports")
                .file(
                    new MockMultipartFile(
                        "file", "virus.csv", "text/csv", new byte[] {0x4D, 0x5A, 0, 0}))
                .param("accountId", cardId)
                .header(HttpHeaders.AUTHORIZATION, bearer(token)))
        .andExpect(status().isUnsupportedMediaType());

    // formato valido, mas sem parser para a combinacao (XLSX de conta Nubank)
    mockMvc
        .perform(
            multipart("/api/imports")
                .file(
                    new MockMultipartFile(
                        "file",
                        "extrato.xlsx",
                        "application/octet-stream",
                        TestLayouts.fixture("itau/extrato-conta.xlsx").readAllBytes()))
                .param("accountId", checkingId)
                .header(HttpHeaders.AUTHORIZATION, bearer(token)))
        .andExpect(status().isUnprocessableContent())
        .andExpect(jsonPath("$.detail").exists());
  }

  @Test
  void otherUsersCannotSeeImports() throws Exception {
    JsonNode preview = upload(cardId, "itau/fatura-20250611.csv");
    String intruder = registerAndGetToken();
    mockMvc
        .perform(
            get("/api/imports/" + preview.get("id").asString())
                .header(HttpHeaders.AUTHORIZATION, bearer(intruder)))
        .andExpect(status().isNotFound());
  }

  @Test
  void accountStatementUploadedToCardIsRejected() throws Exception {
    String nubankCard =
        post(
                "/api/accounts",
                Map.of(
                    "type",
                    "CREDIT_CARD",
                    "bank",
                    "NUBANK",
                    "nickname",
                    "Nubank cartão",
                    "closingDay",
                    3,
                    "dueDay",
                    10,
                    "parentAccountId",
                    checkingId))
            .get("id")
            .asString();

    mockMvc
        .perform(
            multipart("/api/imports")
                .file(
                    new MockMultipartFile(
                        "file",
                        "NU_00000000_01ABR2026_30ABR2026.csv",
                        "text/csv",
                        TestLayouts.fixture("nubank/conta-2026-04.csv").readAllBytes()))
                .param("accountId", nubankCard)
                .header(HttpHeaders.AUTHORIZATION, bearer(token)))
        .andExpect(status().isUnprocessableContent())
        .andExpect(
            jsonPath("$.detail").value(org.hamcrest.Matchers.containsString("conta corrente")));

    // na conta corrente o mesmo arquivo entra com os sinais corretos
    JsonNode preview = upload(checkingId, "nubank/conta-2026-04.csv");
    assertThat(item(preview, "Transferência enviada").get("amount").asString()).startsWith("-");
  }

  @Test
  void cardLinkedToBankImportsPaidInvoiceSpreadsheet() throws Exception {
    String itau =
        post("/api/accounts", Map.of("type", "CHECKING", "bank", "ITAU", "nickname", "Itaú CC"))
            .get("id")
            .asString();
    // o banco do cartao vem da conta vinculada, mesmo que o cliente envie outro
    JsonNode card =
        post(
            "/api/accounts",
            Map.of(
                "type",
                "CREDIT_CARD",
                "bank",
                "NUBANK",
                "nickname",
                "Itaú Personnalité",
                "cardLastDigits",
                "1234",
                "closingDay",
                10,
                "dueDay",
                17,
                "parentAccountId",
                itau));
    assertThat(card.get("bank").asString()).isEqualTo("ITAU");
    assertThat(card.get("parentAccountId").asString()).isEqualTo(itau);

    JsonNode preview = upload(card.get("id").asString(), "itau/fatura-paga-cartao.xlsx");
    assertThat(preview.get("format").asString()).isEqualTo("XLSX");
    assertThat(preview.get("invoiceDueDate").asString()).isEqualTo("2026-04-17");
    assertThat(preview.get("summary").get("total").asInt()).isEqualTo(14);
    assertThat(preview.get("summary").get("errors").asInt()).isZero();
    assertThat(item(preview, "Pagamento Efetuado").get("kind").asString())
        .isEqualTo("INTERNAL_TRANSFER");
    JsonNode installment = item(preview, "Pousada");
    assertThat(installment.get("installmentNumber").asInt()).isEqualTo(2);
    assertThat(installment.get("installmentTotal").asInt()).isEqualTo(10);
    assertThat(installment.get("competenceDate").asString()).isEqualTo("2026-04-17");

    // a mesma fatura ja importada em CSV: a planilha nao duplica os lancamentos
    JsonNode csv = upload(card.get("id").asString(), "itau/fatura-20260417.csv");
    post("/api/imports/" + csv.get("id").asString() + "/confirm", Map.of(), 200);
    JsonNode again = upload(card.get("id").asString(), "itau/fatura-paga-cartao.xlsx");
    assertThat(again.get("summary").get("duplicates").asInt()).isEqualTo(13);
    // so o pagamento (ausente no CSV) e novo
    assertThat(again.get("summary").get("toImport").asInt()).isEqualTo(1);
    assertThat(item(again, "Pagamento Efetuado").get("duplicate").asBoolean()).isFalse();

    // so conta corrente pode receber cartoes
    post(
        "/api/accounts",
        Map.of(
            "type",
            "CREDIT_CARD",
            "bank",
            "ITAU",
            "nickname",
            "Adicional",
            "closingDay",
            10,
            "dueDay",
            17,
            "parentAccountId",
            card.get("id").asString()),
        422);

    // conta com cartao vinculado nao pode ser excluida
    mockMvc
        .perform(delete("/api/accounts/" + itau).header(HttpHeaders.AUTHORIZATION, bearer(token)))
        .andExpect(status().isConflict());
  }

  // -----------------------------------------------------------------------------------------

  private JsonNode upload(String accountId, String fixture) throws Exception {
    String name = fixture.substring(fixture.lastIndexOf('/') + 1);
    return uploadBytes(accountId, name, TestLayouts.fixture(fixture).readAllBytes());
  }

  private JsonNode uploadBytes(String accountId, String name, byte[] content) throws Exception {
    String body =
        mockMvc
            .perform(
                multipart("/api/imports")
                    .file(new MockMultipartFile("file", name, "text/csv", content))
                    .param("accountId", accountId)
                    .header(HttpHeaders.AUTHORIZATION, bearer(token)))
            .andExpect(status().isCreated())
            .andReturn()
            .getResponse()
            .getContentAsString();
    return readJson(body);
  }

  private static JsonNode item(JsonNode preview, String descriptionPart) {
    for (JsonNode item : preview.get("items")) {
      String original = item.get("originalDescription").asString();
      if (original != null && original.contains(descriptionPart)) {
        return item;
      }
    }
    throw new AssertionError("item não encontrado: " + descriptionPart);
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

  private JsonNode post(String path, Object body) throws Exception {
    return post(path, body, 201);
  }

  private JsonNode post(String path, Object body, int expectedStatus) throws Exception {
    String response =
        mockMvc
            .perform(
                org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post(path)
                    .header(HttpHeaders.AUTHORIZATION, bearer(token))
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(toJson(body)))
            .andExpect(status().is(expectedStatus))
            .andReturn()
            .getResponse()
            .getContentAsString();
    return readJson(response);
  }
}
