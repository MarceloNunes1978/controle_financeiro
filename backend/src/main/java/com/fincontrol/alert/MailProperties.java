package com.fincontrol.alert;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** Remetente e URL do app usada nos links dos e-mails. */
@ConfigurationProperties(prefix = "app.mail")
public record MailProperties(String from, String appUrl) {

  public MailProperties {
    from = from == null ? "Controle Financeiro <nao-responda@fincontrol.local>" : from;
    appUrl = appUrl == null ? "http://localhost:3000" : appUrl;
  }
}
