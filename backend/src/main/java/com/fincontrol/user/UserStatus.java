package com.fincontrol.user;

/** Situacao do cadastro: so usuarios APPROVED conseguem entrar. */
public enum UserStatus {
  PENDING,
  APPROVED,
  REJECTED
}
