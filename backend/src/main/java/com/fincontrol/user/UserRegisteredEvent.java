package com.fincontrol.user;

/** Cadastro novo aguardando aprovacao. Publicado dentro da transacao do cadastro. */
public record UserRegisteredEvent(String name, String email) {}
