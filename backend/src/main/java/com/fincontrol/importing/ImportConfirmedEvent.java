package com.fincontrol.importing;

import java.time.YearMonth;
import java.util.Set;
import java.util.UUID;

/** Publicado apos confirmar uma importacao; dispara a verificacao de orcamentos. */
public record ImportConfirmedEvent(UUID userId, Set<YearMonth> affectedMonths) {}
