package com.fincontrol.tag;

import com.fincontrol.shared.error.ConflictException;
import com.fincontrol.shared.error.NotFoundException;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class TagService {

  private static final String DEFAULT_COLOR = "#0F4C5C";

  private final TagRepository repository;

  public record TagRequest(
      @NotBlank(message = "Informe o nome da tag")
          @Size(max = 40)
          @Pattern(regexp = "^[^,]+$", message = "A tag não pode conter vírgulas")
          String name,
      @Pattern(regexp = "^#[0-9A-Fa-f]{6}$", message = "Cor inválida (use #RRGGBB)")
          String color) {}

  public record TagResponse(UUID id, String name, String color) {
    static TagResponse of(Tag tag) {
      return new TagResponse(tag.getId(), tag.getName(), tag.getColor());
    }
  }

  @Transactional(readOnly = true)
  public List<TagResponse> list(UUID userId) {
    return repository.findByUserIdOrderByNameAsc(userId).stream().map(TagResponse::of).toList();
  }

  @Transactional
  public TagResponse create(UUID userId, TagRequest request) {
    String name = normalize(request.name());
    if (repository.existsByUserIdAndNameIgnoreCase(userId, name)) {
      throw new ConflictException("A tag \"" + name + "\" já existe.");
    }
    Tag tag = new Tag();
    tag.setUserId(userId);
    tag.setName(name);
    tag.setColor(request.color() != null ? request.color() : DEFAULT_COLOR);
    return TagResponse.of(repository.save(tag));
  }

  @Transactional
  public TagResponse update(UUID userId, UUID id, TagRequest request) {
    Tag tag = require(userId, id);
    String name = normalize(request.name());
    if (repository.existsByUserIdAndNameIgnoreCaseAndIdNot(userId, name, id)) {
      throw new ConflictException("A tag \"" + name + "\" já existe.");
    }
    tag.setName(name);
    if (request.color() != null) {
      tag.setColor(request.color());
    }
    return TagResponse.of(tag);
  }

  @Transactional
  public void delete(UUID userId, UUID id) {
    repository.delete(require(userId, id));
  }

  /** Carrega as tags garantindo que todas pertencem ao usuario. */
  @Transactional(readOnly = true)
  public Set<Tag> requireAll(UUID userId, Collection<UUID> ids) {
    if (ids == null || ids.isEmpty()) {
      return new HashSet<>();
    }
    Set<UUID> unique = new HashSet<>(ids);
    List<Tag> tags = repository.findByUserIdAndIdIn(userId, unique);
    if (tags.size() != unique.size()) {
      throw new NotFoundException("Uma ou mais tags não foram encontradas.");
    }
    return new HashSet<>(tags);
  }

  private Tag require(UUID userId, UUID id) {
    return repository
        .findByIdAndUserId(id, userId)
        .orElseThrow(() -> new NotFoundException("Tag não encontrada."));
  }

  /**
   * Tags sao identificadores curtos: minusculas, espacos viram hifen ("Viagem 2026" ->
   * "viagem-2026").
   */
  static String normalize(String raw) {
    return raw.trim().toLowerCase(java.util.Locale.ROOT).replaceAll("\\s+", "-");
  }
}
