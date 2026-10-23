package com.fincontrol.account;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AccountRepository extends JpaRepository<Account, UUID> {

  List<Account> findByUserIdOrderByNicknameAsc(UUID userId);

  List<Account> findByUserIdAndIdIn(UUID userId, Collection<UUID> ids);

  Optional<Account> findByIdAndUserId(UUID id, UUID userId);

  boolean existsByUserIdAndNicknameIgnoreCase(UUID userId, String nickname);

  boolean existsByUserIdAndNicknameIgnoreCaseAndIdNot(UUID userId, String nickname, UUID id);

  long countByParentAccountId(UUID parentAccountId);
}
