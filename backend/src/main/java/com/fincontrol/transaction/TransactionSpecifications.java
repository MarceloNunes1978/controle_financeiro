package com.fincontrol.transaction;

import com.fincontrol.tag.Tag;
import jakarta.persistence.criteria.Expression;
import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import org.springframework.data.jpa.domain.Specification;

final class TransactionSpecifications {

  private TransactionSpecifications() {}

  static Specification<Transaction> matching(UUID userId, TransactionFilter f) {
    return (root, query, cb) -> {
      List<Predicate> p = new ArrayList<>();
      p.add(cb.equal(root.get("userId"), userId));

      if (f.search() != null && !f.search().isBlank()) {
        String like = "%" + f.search().trim().toLowerCase(Locale.ROOT) + "%";
        p.add(
            cb.or(
                cb.like(cb.lower(root.get("description")), like),
                cb.like(cb.lower(cb.coalesce(root.get("notes"), "")), like)));
      }
      if (notEmpty(f.accountIds())) {
        p.add(root.get("account").get("id").in(f.accountIds()));
      }
      if (Boolean.TRUE.equals(f.uncategorized())) {
        p.add(cb.isNull(root.get("category")));
      } else if (notEmpty(f.categoryIds())) {
        p.add(root.get("category").get("id").in(f.categoryIds()));
      }
      if (notEmpty(f.tagIds())) {
        Subquery<UUID> sub = query.subquery(UUID.class);
        Root<Transaction> t = sub.from(Transaction.class);
        Join<Transaction, Tag> tag = t.join("tags");
        sub.select(t.get("id")).where(tag.get("id").in(f.tagIds()));
        p.add(root.get("id").in(sub));
      }
      if (notEmpty(f.kinds())) {
        p.add(root.get("kind").in(f.kinds()));
      }
      if (f.from() != null) {
        p.add(cb.greaterThanOrEqualTo(root.get("competenceDate"), f.from()));
      }
      if (f.to() != null) {
        p.add(cb.lessThanOrEqualTo(root.get("competenceDate"), f.to()));
      }
      Expression<BigDecimal> absAmount = cb.abs(root.get("amount"));
      if (f.minAmount() != null) {
        p.add(cb.greaterThanOrEqualTo(absAmount, f.minAmount()));
      }
      if (f.maxAmount() != null) {
        p.add(cb.lessThanOrEqualTo(absAmount, f.maxAmount()));
      }
      return cb.and(p.toArray(Predicate[]::new));
    };
  }

  private static boolean notEmpty(List<?> list) {
    return list != null && !list.isEmpty();
  }
}
