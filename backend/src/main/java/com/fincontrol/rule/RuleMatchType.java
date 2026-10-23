package com.fincontrol.rule;

public enum RuleMatchType {
  /** A descricao contem o texto (sem diferenciar caixa e acentos). */
  CONTAINS,
  /** Expressao regular (sem diferenciar caixa). */
  REGEX
}
