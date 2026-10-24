package com.fincontrol.user;

/** Cadastro aprovado por um administrador. Publicado dentro da transacao da aprovacao. */
public record UserApprovedEvent(String name, String email) {}
