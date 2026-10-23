package com.fincontrol.dashboard;

import com.fincontrol.dashboard.DashboardDtos.CategoryTotal;
import com.fincontrol.dashboard.DashboardDtos.MonthlyTotal;
import com.fincontrol.dashboard.DashboardDtos.TagTotal;
import com.fincontrol.dashboard.DashboardDtos.TopExpense;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

/**
 * Agregacoes do dashboard, todas feitas no PostgreSQL (GROUP BY). Sempre filtradas por usuario e
 * pela data de competencia; transferencias internas nunca entram em receitas ou despesas.
 */
@Repository
@RequiredArgsConstructor
public class DashboardQueries {

  private static final String UNCATEGORIZED = "Sem categoria";
  private static final String UNCATEGORIZED_COLOR = "#94A3B8";

  private final NamedParameterJdbcTemplate jdbc;

  /** Filtros comuns: usuario, periodo e, opcionalmente, contas. */
  public record Scope(UUID userId, LocalDate from, LocalDate to, Collection<UUID> accountIds) {

    String where(String alias) {
      String base =
          alias + ".user_id = :userId AND " + alias + ".competence_date BETWEEN :from AND :to";
      return hasAccounts() ? base + " AND " + alias + ".account_id IN (:accountIds)" : base;
    }

    boolean hasAccounts() {
      return accountIds != null && !accountIds.isEmpty();
    }

    MapSqlParameterSource params() {
      MapSqlParameterSource p =
          new MapSqlParameterSource()
              .addValue("userId", userId)
              .addValue("from", from)
              .addValue("to", to);
      if (hasAccounts()) {
        p.addValue("accountIds", accountIds);
      }
      return p;
    }
  }

  public record Totals(BigDecimal income, BigDecimal expenses) {}

  public Totals totals(Scope scope) {
    return jdbc.queryForObject(
        """
        SELECT COALESCE(SUM(CASE WHEN t.kind = 'INCOME' THEN t.amount END), 0) AS income,
               COALESCE(SUM(CASE WHEN t.kind = 'EXPENSE' THEN -t.amount END), 0) AS expenses
        FROM transaction t
        WHERE %s
        """
            .formatted(scope.where("t")),
        scope.params(),
        (rs, i) -> new Totals(rs.getBigDecimal("income"), rs.getBigDecimal("expenses")));
  }

  /** Total por categoria principal. Despesas usam {@code -amount}; receitas, {@code amount}. */
  public List<CategoryTotal> byRootCategory(Scope scope, boolean expenses) {
    String sign = expenses ? "-t.amount" : "t.amount";
    String kind = expenses ? "EXPENSE" : "INCOME";
    List<CategoryTotal> rows =
        jdbc.query(
            """
            SELECT COALESCE(p.id, c.id) AS id,
                   COALESCE(p.name, c.name) AS name,
                   COALESCE(p.color, c.color) AS color,
                   COALESCE(p.icon, c.icon) AS icon,
                   SUM(%s) AS total
            FROM transaction t
            LEFT JOIN category c ON c.id = t.category_id
            LEFT JOIN category p ON p.id = c.parent_id
            WHERE %s AND t.kind = '%s'
            GROUP BY 1, 2, 3, 4
            HAVING SUM(%s) > 0
            ORDER BY total DESC
            """
                .formatted(sign, scope.where("t"), kind, sign),
            scope.params(),
            (rs, i) ->
                new CategoryTotal(
                    rs.getObject("id", UUID.class),
                    rs.getString("name") != null ? rs.getString("name") : UNCATEGORIZED,
                    rs.getString("color") != null ? rs.getString("color") : UNCATEGORIZED_COLOR,
                    rs.getString("icon") != null ? rs.getString("icon") : "circle-ellipsis",
                    rs.getBigDecimal("total"),
                    null));
    BigDecimal sum =
        rows.stream().map(CategoryTotal::total).reduce(BigDecimal.ZERO, BigDecimal::add);
    return rows.stream()
        .map(
            r ->
                new CategoryTotal(
                    r.id(),
                    r.name(),
                    r.color(),
                    r.icon(),
                    r.total(),
                    sum.signum() == 0
                        ? BigDecimal.ZERO
                        : r.total()
                            .multiply(BigDecimal.valueOf(100))
                            .divide(sum, 1, RoundingMode.HALF_UP)))
        .toList();
  }

  public List<TagTotal> expensesByTag(Scope scope, int limit) {
    MapSqlParameterSource params = scope.params().addValue("limit", limit);
    return jdbc.query(
        """
        SELECT tg.id, tg.name, tg.color, SUM(-t.amount) AS total
        FROM transaction t
        JOIN transaction_tag tt ON tt.transaction_id = t.id
        JOIN tag tg ON tg.id = tt.tag_id
        WHERE %s AND t.kind = 'EXPENSE'
        GROUP BY tg.id, tg.name, tg.color
        HAVING SUM(-t.amount) > 0
        ORDER BY total DESC
        LIMIT :limit
        """
            .formatted(scope.where("t")),
        params,
        (rs, i) ->
            new TagTotal(
                rs.getObject("id", UUID.class),
                rs.getString("name"),
                rs.getString("color"),
                rs.getBigDecimal("total")));
  }

  /** Evolucao mensal com todos os meses do periodo (meses sem movimento aparecem zerados). */
  public List<MonthlyTotal> monthly(Scope scope) {
    return jdbc.query(
        """
        SELECT to_char(m.month, 'YYYY-MM') AS month,
               COALESCE(SUM(CASE WHEN t.kind = 'INCOME' THEN t.amount END), 0) AS income,
               COALESCE(SUM(CASE WHEN t.kind = 'EXPENSE' THEN -t.amount END), 0) AS expenses
        FROM generate_series(date_trunc('month', CAST(:from AS date)),
                             date_trunc('month', CAST(:to AS date)),
                             interval '1 month') AS m(month)
        LEFT JOIN transaction t
               ON date_trunc('month', t.competence_date) = m.month
              AND %s
        GROUP BY m.month
        ORDER BY m.month
        """
            .formatted(scope.where("t")),
        scope.params(),
        (rs, i) ->
            new MonthlyTotal(
                rs.getString("month"), rs.getBigDecimal("income"), rs.getBigDecimal("expenses")));
  }

  public List<TopExpense> topExpenses(Scope scope, int limit) {
    MapSqlParameterSource params = scope.params().addValue("limit", limit);
    return jdbc.query(
        """
        SELECT t.id, t.description, t.transaction_date, t.amount, a.nickname,
               c.id AS category_id, c.name AS category_name, c.color, c.icon
        FROM transaction t
        JOIN account a ON a.id = t.account_id
        LEFT JOIN category c ON c.id = t.category_id
        WHERE %s AND t.kind = 'EXPENSE' AND t.amount < 0
        ORDER BY t.amount ASC, t.transaction_date DESC
        LIMIT :limit
        """
            .formatted(scope.where("t")),
        params,
        (rs, i) ->
            new TopExpense(
                rs.getObject("id", UUID.class),
                rs.getString("description"),
                rs.getObject("transaction_date", LocalDate.class),
                rs.getBigDecimal("amount"),
                rs.getString("nickname"),
                rs.getObject("category_id", UUID.class),
                rs.getString("category_name"),
                rs.getString("color"),
                rs.getString("icon")));
  }

  /**
   * Valor da fatura de cada cartao para a data de vencimento informada (compras menos estornos;
   * pagamentos, que sao transferencias internas, nao entram).
   */
  public Map<UUID, BigDecimal> invoiceAmounts(UUID userId, Map<UUID, LocalDate> dueDates) {
    Map<UUID, BigDecimal> result = new HashMap<>();
    dueDates.forEach(
        (accountId, dueDate) ->
            result.put(
                accountId,
                jdbc.queryForObject(
                    """
                    SELECT COALESCE(SUM(-amount), 0)
                    FROM transaction
                    WHERE user_id = :userId AND account_id = :accountId
                      AND competence_date = :dueDate AND kind <> 'INTERNAL_TRANSFER'
                    """,
                    new MapSqlParameterSource()
                        .addValue("userId", userId)
                        .addValue("accountId", accountId)
                        .addValue("dueDate", dueDate),
                    BigDecimal.class)));
    return result;
  }
}
