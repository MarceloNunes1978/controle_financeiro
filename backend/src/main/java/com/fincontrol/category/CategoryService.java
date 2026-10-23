package com.fincontrol.category;

import com.fincontrol.category.CategoryDtos.CategoryRequest;
import com.fincontrol.category.CategoryDtos.CategoryResponse;
import com.fincontrol.shared.error.BusinessException;
import com.fincontrol.shared.error.NotFoundException;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Categorias hierarquicas de dois niveis (categoria > subcategoria), separadas por tipo. */
@Service
@RequiredArgsConstructor
public class CategoryService {

  private static final String DEFAULT_COLOR = "#64748B";
  private static final String DEFAULT_ICON = "tag";

  private final CategoryRepository repository;
  private final CategoryMapper mapper;

  @Transactional(readOnly = true)
  public List<CategoryResponse> list(UUID userId) {
    return repository.findByUserIdOrderByTypeAscNameAsc(userId).stream()
        .map(mapper::toResponse)
        .toList();
  }

  @Transactional(readOnly = true)
  public Category require(UUID userId, UUID id) {
    return repository
        .findByIdAndUserId(id, userId)
        .orElseThrow(() -> new NotFoundException("Categoria não encontrada."));
  }

  @Transactional
  public CategoryResponse create(UUID userId, CategoryRequest request) {
    Category category = new Category();
    category.setUserId(userId);
    apply(userId, request, category);
    return mapper.toResponse(repository.saveAndFlush(category));
  }

  @Transactional
  public CategoryResponse update(UUID userId, UUID id, CategoryRequest request) {
    Category category = require(userId, id);
    if (request.parentId() != null && repository.existsByParentId(id)) {
      throw new BusinessException(
          "Uma categoria com subcategorias não pode virar subcategoria de outra.");
    }
    if (category.getType() != request.type() && repository.existsByParentId(id)) {
      throw new BusinessException(
          "Não é possível mudar o tipo de uma categoria com subcategorias.");
    }
    apply(userId, request, category);
    repository.flush();
    return mapper.toResponse(category);
  }

  @Transactional
  public void delete(UUID userId, UUID id) {
    repository.delete(require(userId, id));
  }

  private void apply(UUID userId, CategoryRequest request, Category category) {
    if (request.parentId() != null) {
      if (request.parentId().equals(category.getId())) {
        throw new BusinessException("Uma categoria não pode ser pai dela mesma.");
      }
      Category parent = require(userId, request.parentId());
      if (parent.getParentId() != null) {
        throw new BusinessException("Só são permitidos dois níveis: categoria e subcategoria.");
      }
      if (parent.getType() != request.type()) {
        throw new BusinessException("A subcategoria deve ter o mesmo tipo da categoria pai.");
      }
    }
    category.setName(request.name().trim());
    category.setType(request.type());
    category.setParentId(request.parentId());
    category.setColor(request.color() != null ? request.color() : DEFAULT_COLOR);
    category.setIcon(
        request.icon() != null && !request.icon().isBlank() ? request.icon() : DEFAULT_ICON);
  }
}
