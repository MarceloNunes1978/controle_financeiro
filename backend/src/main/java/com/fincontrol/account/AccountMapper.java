package com.fincontrol.account;

import com.fincontrol.account.AccountDtos.AccountRequest;
import com.fincontrol.account.AccountDtos.AccountResponse;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;

@Mapper
public interface AccountMapper {

  AccountResponse toResponse(Account account);

  @Mapping(target = "id", ignore = true)
  @Mapping(target = "userId", ignore = true)
  @Mapping(target = "active", ignore = true)
  @Mapping(target = "parentAccountId", ignore = true)
  @Mapping(target = "createdAt", ignore = true)
  @Mapping(target = "updatedAt", ignore = true)
  void update(AccountRequest request, @MappingTarget Account account);
}
