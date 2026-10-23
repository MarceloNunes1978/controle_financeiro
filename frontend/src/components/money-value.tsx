"use client";

import { formatCurrency, toNumber } from "@/lib/format";
import { usePrivacy } from "@/lib/privacy-context";
import { cn } from "@/lib/utils";
import type { Decimal } from "@/lib/api/types";

interface MoneyValueProps {
  value: Decimal | number | null | undefined;
  /** Exibe sinal (+/-) e cor verde/vermelha conforme o valor. */
  signed?: boolean;
  /** Colore mesmo sem sinal explicito. */
  colored?: boolean;
  className?: string;
}

/** Valor monetario em pt-BR que respeita o modo "ocultar valores". */
export function MoneyValue({
  value,
  signed = false,
  colored = signed,
  className,
}: MoneyValueProps) {
  const { hidden } = usePrivacy();
  const n = toNumber(value);
  const tone = colored
    ? n > 0
      ? "text-positive"
      : n < 0
        ? "text-negative"
        : undefined
    : undefined;

  if (hidden) {
    return (
      <span className={cn("masked-value tabular-nums", className)} aria-label="Valor oculto">
        R$ ••••
      </span>
    );
  }

  return (
    <span className={cn("whitespace-nowrap tabular-nums", tone, className)}>
      {formatCurrency(n, { signed })}
    </span>
  );
}
