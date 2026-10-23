package com.fincontrol.importing.parser;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Lancamento lido do arquivo, ja normalizado: valor com sinal do ponto de vista do usuario
 * (negativo = saida/compra, positivo = entrada/estorno/pagamento recebido).
 *
 * @param lineNumber linha no arquivo (1 = primeira linha de dados), para mensagens de erro
 * @param bankId identificador unico do banco quando existir (FITID do OFX, UUID do Nubank)
 */
public record RawTransaction(
    int lineNumber, LocalDate date, String description, BigDecimal amount, String bankId) {}
