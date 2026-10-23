package com.fincontrol.category;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.UUID;

public final class CategoryDtos {

  private CategoryDtos() {}

  public record CategoryRequest(
      @NotBlank(message = "Informe o nome") @Size(max = 60) String name,
      @NotNull(message = "Informe o tipo") CategoryType type,
      UUID parentId,
      @Pattern(regexp = "^#[0-9A-Fa-f]{6}$", message = "Cor inválida (use #RRGGBB)") String color,
      @Size(max = 40) String icon) {}

  public record CategoryResponse(
      UUID id, String name, CategoryType type, UUID parentId, String color, String icon) {}
}
