package com.fincontrol.category;

import java.util.Map;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Component;

/** Copia o catalogo {@code default_category} para as categorias de um novo usuario. */
@Component
@RequiredArgsConstructor
public class DefaultCategorySeeder {

  private static final String SEED_SQL =
      """
      WITH roots AS (
        INSERT INTO category (id, user_id, parent_id, name, type, color, icon)
        SELECT gen_random_uuid(), :userId, NULL, d.name, d.type, d.color, d.icon
        FROM default_category d
        WHERE d.parent_code IS NULL
        RETURNING id, name
      )
      INSERT INTO category (id, user_id, parent_id, name, type, color, icon)
      SELECT gen_random_uuid(), :userId, r.id, d.name, d.type, d.color, d.icon
      FROM default_category d
      JOIN default_category parent ON parent.code = d.parent_code
      JOIN roots r ON r.name = parent.name
      """;

  private final NamedParameterJdbcTemplate jdbc;

  public void seedFor(UUID userId) {
    jdbc.update(SEED_SQL, Map.of("userId", userId));
  }
}
