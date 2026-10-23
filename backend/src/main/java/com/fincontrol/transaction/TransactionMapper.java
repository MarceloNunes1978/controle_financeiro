package com.fincontrol.transaction;

import com.fincontrol.category.Category;
import com.fincontrol.tag.Tag;
import com.fincontrol.transaction.TransactionDtos.CategoryRef;
import com.fincontrol.transaction.TransactionDtos.TagRef;
import com.fincontrol.transaction.TransactionDtos.TransactionResponse;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper
public interface TransactionMapper {

  @Mapping(target = "accountId", source = "account.id")
  @Mapping(target = "accountNickname", source = "account.nickname")
  @Mapping(target = "accountBank", source = "account.bank")
  TransactionResponse toResponse(Transaction transaction);

  CategoryRef toRef(Category category);

  TagRef toRef(Tag tag);

  default List<TagRef> toTagRefs(Set<Tag> tags) {
    return tags.stream().sorted(Comparator.comparing(Tag::getName)).map(this::toRef).toList();
  }
}
