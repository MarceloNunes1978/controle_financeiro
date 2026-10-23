package com.fincontrol.importing;

import com.fincontrol.account.Account;
import com.fincontrol.account.AccountService;
import com.fincontrol.category.CategoryService;
import com.fincontrol.importing.ImportDtos.ConfirmImportRequest;
import com.fincontrol.importing.ImportDtos.ConfirmImportResponse;
import com.fincontrol.importing.ImportDtos.ImportHistoryItem;
import com.fincontrol.importing.ImportDtos.ImportItemResponse;
import com.fincontrol.importing.ImportDtos.ImportPreviewResponse;
import com.fincontrol.importing.ImportDtos.ImportSummary;
import com.fincontrol.importing.ImportDtos.ItemOverride;
import com.fincontrol.importing.parser.FormatDetector;
import com.fincontrol.importing.parser.ParseContext;
import com.fincontrol.importing.parser.ParseResult;
import com.fincontrol.importing.parser.ParserFactory;
import com.fincontrol.importing.parser.ParserKey;
import com.fincontrol.importing.parser.RawTransaction;
import com.fincontrol.importing.parser.StatementFormat;
import com.fincontrol.importing.parser.StatementParser;
import com.fincontrol.importing.parser.UnsupportedLayoutException;
import com.fincontrol.importing.support.DedupHasher;
import com.fincontrol.importing.support.DescriptionCleaner;
import com.fincontrol.importing.support.InstallmentExtractor;
import com.fincontrol.importing.support.InstallmentExtractor.Installment;
import com.fincontrol.rule.RuleEngine;
import com.fincontrol.rule.RuleService;
import com.fincontrol.shared.error.BusinessException;
import com.fincontrol.shared.error.NotFoundException;
import com.fincontrol.shared.text.TextNormalizer;
import com.fincontrol.tag.TagService;
import com.fincontrol.transaction.Transaction;
import com.fincontrol.transaction.TransactionKind;
import com.fincontrol.transaction.TransactionRepository;
import com.fincontrol.transaction.TransactionSource;
import com.fincontrol.user.UserRepository;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Fluxo de importacao: upload -> parse -> normalizacao -> regras -> deduplicacao ->
 * pre-visualizacao -> confirmacao (gera transacoes, pareia transferencias e dispara a verificacao
 * de orcamentos).
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ImportService {

  private static final Pattern DATE_IN_FILENAME =
      Pattern.compile("(20\\d{2})-?(0[1-9]|1[0-2])-?(0[1-9]|[12]\\d|3[01])");
  private static final int HISTORY_SIZE = 30;
  private static final int MERCHANT_PREFIX = 10;

  private final ParserFactory parserFactory;
  private final AccountService accountService;
  private final CategoryService categoryService;
  private final TagService tagService;
  private final RuleService ruleService;
  private final TransactionClassifier classifier;
  private final TransferMatcher transferMatcher;
  private final ImportBatchRepository batchRepository;
  private final TransactionRepository transactionRepository;
  private final UserRepository userRepository;
  private final ApplicationEventPublisher events;
  private final Clock clock;

  @Transactional
  public ImportPreviewResponse preview(
      UUID userId, UUID accountId, String originalFileName, byte[] content, LocalDate dueDate) {
    Account account = accountService.require(userId, accountId);
    String fileName = sanitizeFileName(originalFileName);
    StatementFormat format =
        FormatDetector.detect(fileName, content)
            .orElseThrow(
                () ->
                    new BusinessException(
                        HttpStatus.UNSUPPORTED_MEDIA_TYPE,
                        "Tipo de arquivo não suportado ou conteúdo não corresponde à extensão. "
                            + "Envie OFX, CSV, XLS ou XLSX."));
    StatementParser parser =
        parserFactory
            .find(new ParserKey(account.getBank(), account.getType(), format))
            .orElseThrow(
                () ->
                    new BusinessException(
                        "Ainda não há suporte para arquivos "
                            + format
                            + " deste banco e tipo de conta. Tente o formato OFX."));

    ParseResult parsed = parse(parser, content, fileName);
    if (parsed.transactions().isEmpty() && parsed.errors().isEmpty()) {
      throw new BusinessException("Nenhum lançamento encontrado no arquivo.");
    }

    LocalDate invoiceDueDate = null;
    if (account.isCreditCard()) {
      invoiceDueDate =
          dueDate != null
              ? dueDate
              : parsed.invoiceDueDate() != null
                  ? parsed.invoiceDueDate()
                  : dateFromFileName(fileName);
    }

    ImportBatch batch = new ImportBatch();
    batch.setUserId(userId);
    batch.setAccountId(accountId);
    batch.setFileName(fileName);
    batch.setFormat(format);
    batch.setInvoiceDueDate(invoiceDueDate);

    RuleEngine rules = ruleService.engineFor(userId);
    DedupHasher hasher = new DedupHasher(accountId);
    for (RawTransaction raw : parsed.transactions()) {
      batch.addItem(buildItem(account, raw, invoiceDueDate, rules, hasher));
    }
    for (ParseResult.LineError error : parsed.errors()) {
      ImportBatchItem item = new ImportBatchItem();
      item.setLineNumber(error.lineNumber());
      item.setOriginalDescription(DescriptionCleaner.truncate(error.content(), 500));
      item.setErrorMessage(DescriptionCleaner.truncate(error.message(), 500));
      batch.addItem(item);
    }
    markDuplicates(account, batch.getItems(), null);
    refreshCounts(batch);
    batchRepository.save(batch);
    log.info(
        "Import preview {} for account {}: {} items ({} duplicates, {} errors)",
        batch.getId(),
        accountId,
        batch.getItems().size(),
        batch.getDuplicateCount(),
        batch.getErrorCount());
    return toPreview(batch, account);
  }

  @Transactional(readOnly = true)
  public ImportPreviewResponse get(UUID userId, UUID batchId) {
    ImportBatch batch = require(userId, batchId);
    return toPreview(batch, accountService.require(userId, batch.getAccountId()));
  }

  @Transactional(readOnly = true)
  public List<ImportHistoryItem> history(UUID userId) {
    Map<UUID, String> nicknames =
        accountService.list(userId).stream()
            .collect(Collectors.toMap(a -> a.id(), a -> a.nickname()));
    return batchRepository
        .findByUserIdAndStatusNotOrderByCreatedAtDesc(
            userId, ImportStatus.CANCELLED, PageRequest.of(0, HISTORY_SIZE))
        .stream()
        .map(
            b ->
                new ImportHistoryItem(
                    b.getId(),
                    b.getAccountId(),
                    nicknames.get(b.getAccountId()),
                    b.getFileName(),
                    b.getFormat(),
                    b.getStatus(),
                    b.getInvoiceDueDate(),
                    b.getImportedCount(),
                    b.getDuplicateCount(),
                    b.getErrorCount(),
                    b.getCreatedAt()))
        .toList();
  }

  @Transactional
  public ConfirmImportResponse confirm(UUID userId, UUID batchId, ConfirmImportRequest request) {
    ImportBatch batch = require(userId, batchId);
    if (batch.getStatus() != ImportStatus.PREVIEW) {
      throw new BusinessException("Esta importação já foi " + statusLabel(batch.getStatus()) + ".");
    }
    Account account = accountService.require(userId, batch.getAccountId());
    Map<UUID, ItemOverride> overrides =
        request == null || request.items() == null
            ? Map.of()
            : request.items().stream()
                .collect(Collectors.toMap(ItemOverride::id, Function.identity(), (a, b) -> b));
    LocalDate dueOverride = request == null ? null : request.invoiceDueDate();
    if (dueOverride != null && account.isCreditCard()) {
      batch.setInvoiceDueDate(dueOverride);
    }

    // Revalida duplicidade: outra importacao pode ter sido confirmada depois da pre-visualizacao.
    markDuplicates(account, batch.getItems(), account.isCreditCard() ? dueOverride : null);

    List<Transaction> created = new ArrayList<>();
    int skipped = 0;
    for (ImportBatchItem item : batch.getItems()) {
      if (!item.isImportable()) {
        continue;
      }
      ItemOverride override = overrides.get(item.getId());
      if (override != null && override.skip()) {
        skipped++;
        continue;
      }
      created.add(toTransaction(userId, account, batch, item, override, dueOverride));
    }
    transactionRepository.saveAll(created);
    transactionRepository.flush();

    String userName = userRepository.findById(userId).map(u -> u.getName()).orElse("");
    int pairs = transferMatcher.pair(userId, userName, created);

    batch.setStatus(ImportStatus.CONFIRMED);
    batch.setConfirmedAt(clock.instant());
    batch.setImportedCount(created.size());
    batch.setDuplicateCount(
        (int) batch.getItems().stream().filter(ImportBatchItem::isDuplicate).count());

    Set<YearMonth> months =
        created.stream()
            .map(t -> YearMonth.from(t.getCompetenceDate()))
            .collect(Collectors.toSet());
    events.publishEvent(new ImportConfirmedEvent(userId, months));
    log.info(
        "Import {} confirmed: {} transactions, {} transfer pairs", batchId, created.size(), pairs);
    return new ConfirmImportResponse(
        batch.getId(),
        created.size(),
        batch.getDuplicateCount(),
        batch.getErrorCount(),
        skipped,
        pairs);
  }

  /**
   * Cancela uma pre-visualizacao ou desfaz uma importacao confirmada (remove as transacoes geradas
   * por ela).
   */
  @Transactional
  public void cancel(UUID userId, UUID batchId) {
    ImportBatch batch = require(userId, batchId);
    if (batch.getStatus() == ImportStatus.CONFIRMED) {
      List<Transaction> txs = transactionRepository.findByUserIdAndImportBatchId(userId, batchId);
      Set<UUID> ids = txs.stream().map(Transaction::getId).collect(Collectors.toSet());
      // Desfaz pareamentos com transacoes de outras importacoes.
      txs.stream()
          .map(Transaction::getTransferPairId)
          .filter(id -> id != null && !ids.contains(id))
          .forEach(
              pairId ->
                  transactionRepository
                      .findById(pairId)
                      .ifPresent(
                          other -> {
                            other.setTransferPairId(null);
                            if (!classifier.isInternalTransfer(other.getDescription())) {
                              other.setKind(TransactionKind.fromAmount(other.getAmount()));
                            }
                          }));
      transactionRepository.deleteAll(txs);
      events.publishEvent(
          new ImportConfirmedEvent(
              userId,
              txs.stream()
                  .map(t -> YearMonth.from(t.getCompetenceDate()))
                  .collect(Collectors.toSet())));
    }
    batch.setStatus(ImportStatus.CANCELLED);
    batch.getItems().clear();
  }

  /** Remove pre-visualizacoes abandonadas. */
  @Scheduled(cron = "0 15 3 * * *")
  @Transactional
  public void purgeStalePreviews() {
    Instant before = clock.instant().minus(2, ChronoUnit.DAYS);
    int removed = batchRepository.deleteByStatusAndCreatedAtBefore(ImportStatus.PREVIEW, before);
    if (removed > 0) {
      log.info("Purged {} stale import previews", removed);
    }
  }

  // ------------------------------------------------------------------------------------------

  private ParseResult parse(StatementParser parser, byte[] content, String fileName) {
    try {
      return parser.parse(new ByteArrayInputStream(content), new ParseContext(fileName));
    } catch (UnsupportedLayoutException e) {
      throw new BusinessException(e.getMessage());
    } catch (IOException | RuntimeException e) {
      log.warn("Failed to parse {}: {}", fileName, e.toString());
      throw new BusinessException(
          "Não foi possível ler o arquivo. Verifique se ele não está corrompido e se corresponde à conta selecionada.");
    }
  }

  private ImportBatchItem buildItem(
      Account account,
      RawTransaction raw,
      LocalDate invoiceDueDate,
      RuleEngine rules,
      DedupHasher hasher) {
    ImportBatchItem item = new ImportBatchItem();
    item.setLineNumber(raw.lineNumber());
    item.setTransactionDate(raw.date());
    item.setAmount(raw.amount());
    item.setBankTransactionId(raw.bankId());
    item.setOriginalDescription(DescriptionCleaner.truncate(raw.description(), 500));
    item.setDedupHash(hasher.next(raw.date(), raw.amount(), raw.description(), raw.bankId()));

    String description = raw.description();
    Optional<Installment> installment =
        account.isCreditCard() ? InstallmentExtractor.extract(description) : Optional.empty();
    if (installment.isPresent()) {
      description = installment.get().cleanDescription();
      item.setInstallmentNumber(installment.get().number());
      item.setInstallmentTotal(installment.get().total());
    }
    item.setDescription(DescriptionCleaner.clean(description));
    item.setCompetenceDate(
        competenceDate(account, raw.date(), invoiceDueDate, item.getInstallmentNumber()));

    Optional<RuleEngine.Outcome> rule =
        rules.match(account.getId(), item.getDescription(), item.getOriginalDescription());
    TransactionKind kind =
        classifier.classify(account.getType(), raw.amount(), raw.description(), rule);
    item.setKind(kind);
    if (kind != TransactionKind.INTERNAL_TRANSFER && rule.isPresent()) {
      item.setCategoryId(rule.get().categoryId());
      item.setTagIds(rule.get().tagIds().toArray(UUID[]::new));
    }
    return item;
  }

  /**
   * Competencia: em conta corrente, a propria data. Em cartao, o vencimento da fatura importada;
   * sem ele, calcula pelos dias de fechamento/vencimento, avancando um mes por parcela (a parcela N
   * de uma compra cai N-1 faturas depois da primeira).
   */
  static LocalDate competenceDate(
      Account account, LocalDate date, LocalDate invoiceDueDate, Short installmentNumber) {
    if (!account.isCreditCard()) {
      return date;
    }
    if (invoiceDueDate != null) {
      return invoiceDueDate;
    }
    LocalDate first = account.competenceDateFor(date);
    return installmentNumber != null && installmentNumber > 1
        ? first.plusMonths(installmentNumber - 1L)
        : first;
  }

  private void markDuplicates(
      Account account, List<ImportBatchItem> items, LocalDate competenceOverride) {
    Set<String> hashes =
        items.stream()
            .map(ImportBatchItem::getDedupHash)
            .filter(h -> h != null)
            .collect(Collectors.toSet());
    if (hashes.isEmpty()) {
      return;
    }
    Set<String> existing =
        new HashSet<>(transactionRepository.findExistingHashes(account.getId(), hashes));
    items.forEach(
        i -> i.setDuplicate(i.getDedupHash() != null && existing.contains(i.getDedupHash())));
    if (account.isCreditCard()) {
      markSameInvoiceDuplicates(account, items, existing, competenceOverride);
    }
  }

  /**
   * A mesma fatura exportada em formatos diferentes (CSV x XLSX) descreve os lancamentos de jeitos
   * diferentes ("POSTO EXEMPLO" x "Posto Exemplo Nova Lima Br"), entao o hash nao bate. Aqui um
   * lancamento e duplicado quando ja existe outro na mesma fatura (competencia), com mesma data,
   * mesmo valor e descricao que comeca igual. Cada transacao existente casa com um item so, o que
   * preserva compras identicas legitimas.
   */
  private void markSameInvoiceDuplicates(
      Account account,
      List<ImportBatchItem> items,
      Set<String> matchedHashes,
      LocalDate competenceOverride) {
    List<ImportBatchItem> pending =
        items.stream()
            .filter(i -> !i.isDuplicate() && i.isImportable() && i.getTransactionDate() != null)
            .toList();
    if (pending.isEmpty()) {
      return;
    }
    LocalDate from =
        pending.stream().map(ImportBatchItem::getTransactionDate).min(LocalDate::compareTo).get();
    LocalDate to =
        pending.stream().map(ImportBatchItem::getTransactionDate).max(LocalDate::compareTo).get();
    List<Transaction> candidates =
        new ArrayList<>(
            transactionRepository.findByAccountAndDateRange(account.getId(), from, to).stream()
                .filter(t -> !matchedHashes.contains(t.getDedupHash()))
                .toList());
    for (ImportBatchItem item : pending) {
      LocalDate competence =
          competenceOverride != null ? competenceOverride : item.getCompetenceDate();
      candidates.stream()
          .filter(
              t ->
                  t.getTransactionDate().equals(item.getTransactionDate())
                      && t.getCompetenceDate().equals(competence)
                      && t.getAmount().compareTo(item.getAmount()) == 0
                      && sameMerchant(t.getDescription(), item.getDescription()))
          .findFirst()
          .ifPresent(
              t -> {
                item.setDuplicate(true);
                candidates.remove(t);
              });
    }
  }

  /** Descricoes que comecam igual, ignorando caixa, acentos, espacos e pontuacao. */
  static boolean sameMerchant(String a, String b) {
    String x = TextNormalizer.normalize(a).replaceAll("[^a-z0-9]", "");
    String y = TextNormalizer.normalize(b).replaceAll("[^a-z0-9]", "");
    int n = Math.min(MERCHANT_PREFIX, Math.min(x.length(), y.length()));
    return n >= 3 && x.regionMatches(0, y, 0, n);
  }

  private Transaction toTransaction(
      UUID userId,
      Account account,
      ImportBatch batch,
      ImportBatchItem item,
      ItemOverride override,
      LocalDate dueOverride) {
    Transaction tx = new Transaction();
    tx.setUserId(userId);
    tx.setAccount(account);
    tx.setImportBatchId(batch.getId());
    tx.setSource(TransactionSource.IMPORT);
    tx.setTransactionDate(item.getTransactionDate());
    tx.setCompetenceDate(
        dueOverride != null && account.isCreditCard() ? dueOverride : item.getCompetenceDate());
    tx.setDescription(item.getDescription());
    tx.setOriginalDescription(item.getOriginalDescription());
    tx.setAmount(item.getAmount());
    tx.setInstallmentNumber(item.getInstallmentNumber());
    tx.setInstallmentTotal(item.getInstallmentTotal());
    tx.setBankTransactionId(item.getBankTransactionId());
    tx.setDedupHash(item.getDedupHash());

    TransactionKind kind =
        override != null && override.kind() != null ? override.kind() : item.getKind();
    UUID categoryId = override != null ? override.categoryId() : item.getCategoryId();
    List<UUID> tagIds =
        override != null && override.tagIds() != null
            ? override.tagIds()
            : Arrays.asList(item.getTagIds());
    tx.setKind(kind);
    tx.setCategory(
        kind == TransactionKind.INTERNAL_TRANSFER || categoryId == null
            ? null
            : categoryService.require(userId, categoryId));
    tx.setTags(tagService.requireAll(userId, tagIds));
    return tx;
  }

  private void refreshCounts(ImportBatch batch) {
    batch.setDuplicateCount(
        (int) batch.getItems().stream().filter(ImportBatchItem::isDuplicate).count());
    batch.setErrorCount(
        (int) batch.getItems().stream().filter(i -> i.getErrorMessage() != null).count());
  }

  private ImportBatch require(UUID userId, UUID batchId) {
    return batchRepository
        .findByIdAndUserId(batchId, userId)
        .orElseThrow(() -> new NotFoundException("Importação não encontrada."));
  }

  private ImportPreviewResponse toPreview(ImportBatch batch, Account account) {
    List<ImportItemResponse> items =
        batch.getItems().stream()
            .map(
                i ->
                    new ImportItemResponse(
                        i.getId(),
                        i.getLineNumber(),
                        i.getTransactionDate(),
                        i.getCompetenceDate(),
                        i.getDescription(),
                        i.getOriginalDescription(),
                        i.getAmount(),
                        i.getKind(),
                        i.getCategoryId(),
                        Arrays.asList(i.getTagIds()),
                        i.getInstallmentNumber(),
                        i.getInstallmentTotal(),
                        i.isDuplicate(),
                        i.getErrorMessage()))
            .toList();
    int toImport = (int) batch.getItems().stream().filter(ImportBatchItem::isImportable).count();
    return new ImportPreviewResponse(
        batch.getId(),
        account.getId(),
        account.getNickname(),
        batch.getFileName(),
        batch.getFormat(),
        batch.getStatus(),
        batch.getInvoiceDueDate(),
        new ImportSummary(items.size(), toImport, batch.getDuplicateCount(), batch.getErrorCount()),
        items);
  }

  static LocalDate dateFromFileName(String fileName) {
    Matcher m = DATE_IN_FILENAME.matcher(fileName);
    if (!m.find()) {
      return null;
    }
    try {
      return LocalDate.of(
          Integer.parseInt(m.group(1)), Integer.parseInt(m.group(2)), Integer.parseInt(m.group(3)));
    } catch (java.time.DateTimeException e) {
      return null;
    }
  }

  static String sanitizeFileName(String name) {
    String base = name == null ? "extrato" : name.replace('\\', '/');
    base = base.substring(base.lastIndexOf('/') + 1).replaceAll("[\\p{Cntrl}]", "").trim();
    if (base.isEmpty()) {
      base = "extrato";
    }
    return DescriptionCleaner.truncate(base, 255);
  }

  private static String statusLabel(ImportStatus status) {
    return status == ImportStatus.CONFIRMED ? "confirmada" : "cancelada";
  }
}
