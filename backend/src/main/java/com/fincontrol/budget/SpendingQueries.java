package com.fincontrol.budget;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

/**
 * Agregacoes de gasto feitas no banco. Despesa = soma de {@code -amount} das transacoes do tipo
 * EXPENSE pela data de competencia; estornos (valores positivos) abatem o total.
 */
@Repository
@RequiredArgsConstructor
public class SpendingQueries {

  private final NamedParameterJdbcTemplate jdbc;

  public record CategorySpending(UUID categoryId, UUID parentId, BigDecimal spent) {}

  public List<CategorySpending> expensesByCategory(UUID userId, LocalDate from, LocalDate to) {
    return jdbc.query(
        """
        SELECT t.category_id, c.parent_id, SUM(-t.amount) AS spent
        FROM transaction t
        LEFT JOIN category c ON c.id = t.category_id
        WHERE t.user_id = :userId
          AND t.kind = 'EXPENSE'
          AND t.competence_date BETWEEN :from AND :to
        GROUP BY t.category_id, c.parent_id
        """,
        Map.of("userId", userId, "from", from, "to", to),
        (rs, i) ->
            new CategorySpending(
                rs.getObject("category_id", UUID.class),
                rs.getObject("parent_id", UUID.class),
                rs.getBigDecimal("spent")));
  }
}
