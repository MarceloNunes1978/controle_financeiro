package com.fincontrol.category;

import com.fincontrol.category.CategoryDtos.CategoryResponse;
import org.mapstruct.Mapper;

@Mapper
public interface CategoryMapper {

  CategoryResponse toResponse(Category category);
}
