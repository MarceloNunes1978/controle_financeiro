package com.fincontrol.importing.parser;

import com.fincontrol.account.AccountType;
import com.fincontrol.account.Bank;

/** Combinacao banco + tipo de conta + formato que identifica um parser. */
public record ParserKey(Bank bank, AccountType accountType, StatementFormat format) {}
