package com.fincontrol.account;

import com.fincontrol.account.AccountDtos.AccountRequest;
import com.fincontrol.account.AccountDtos.AccountResponse;
import com.fincontrol.shared.error.BusinessException;
import com.fincontrol.shared.error.ConflictException;
import com.fincontrol.shared.error.NotFoundException;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AccountService {

  private final AccountRepository repository;
  private final AccountMapper mapper;
  private final JdbcTemplate jdbc;

  @Transactional(readOnly = true)
  public List<AccountResponse> list(UUID userId) {
    return repository.findByUserIdOrderByNicknameAsc(userId).stream()
        .map(mapper::toResponse)
        .toList();
  }

  @Transactional(readOnly = true)
  public AccountResponse get(UUID userId, UUID id) {
    return mapper.toResponse(require(userId, id));
  }

  /** Busca a conta garantindo que pertence ao usuario. */
  @Transactional(readOnly = true)
  public Account require(UUID userId, UUID id) {
    return repository
        .findByIdAndUserId(id, userId)
        .orElseThrow(() -> new NotFoundException("Conta não encontrada."));
  }

  @Transactional
  public AccountResponse create(UUID userId, AccountRequest request) {
    String nickname = request.nickname().trim();
    if (repository.existsByUserIdAndNicknameIgnoreCase(userId, nickname)) {
      throw new ConflictException("Já existe uma conta com o apelido \"" + nickname + "\".");
    }
    Account account = new Account();
    account.setUserId(userId);
    apply(request, account);
    return mapper.toResponse(repository.save(account));
  }

  @Transactional
  public AccountResponse update(UUID userId, UUID id, AccountRequest request) {
    Account account = require(userId, id);
    String nickname = request.nickname().trim();
    if (repository.existsByUserIdAndNicknameIgnoreCaseAndIdNot(userId, nickname, id)) {
      throw new ConflictException("Já existe uma conta com o apelido \"" + nickname + "\".");
    }
    apply(request, account);
    if (request.active() != null) {
      account.setActive(request.active());
    }
    return mapper.toResponse(account);
  }

  @Transactional
  public void delete(UUID userId, UUID id) {
    Account account = require(userId, id);
    long cards = repository.countByParentAccountId(id);
    if (cards > 0) {
      throw new ConflictException(
          "Esta conta possui "
              + cards
              + (cards == 1 ? " cartão vinculado" : " cartões vinculados")
              + ". Exclua ou desvincule os cartões antes.");
    }
    Integer transactions =
        jdbc.queryForObject(
            "select count(*) from transaction where account_id = ?", Integer.class, id);
    if (transactions != null && transactions > 0) {
      throw new ConflictException(
          "Esta conta possui "
              + transactions
              + " transações. Desative-a em vez de excluir para manter o histórico.");
    }
    repository.delete(account);
  }

  private void apply(AccountRequest request, Account account) {
    if (account.getId() != null
        && request.type() == AccountType.CREDIT_CARD
        && repository.countByParentAccountId(account.getId()) > 0) {
      throw new BusinessException(
          "Esta conta possui cartões vinculados e não pode virar um cartão.");
    }
    mapper.update(request, account);
    account.setNickname(request.nickname().trim());
    if (account.getType() == AccountType.CHECKING) {
      account.setCardLastDigits(null);
      account.setClosingDay(null);
      account.setDueDay(null);
      account.setParentAccountId(null);
      return;
    }
    account.setParentAccountId(null);
    if (request.parentAccountId() != null) {
      Account parent = require(account.getUserId(), request.parentAccountId());
      if (parent.getType() != AccountType.CHECKING) {
        throw new BusinessException("O cartão deve ser vinculado a uma conta corrente.");
      }
      account.setParentAccountId(parent.getId());
      account.setBank(parent.getBank());
    }
  }
}
