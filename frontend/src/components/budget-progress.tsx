"use client";

import { CategoryIcon } from "@/components/category-icon";
import { MoneyValue } from "@/components/money-value";
import type { BudgetProgress as Progress, BudgetStatus } from "@/lib/api/types";
import { formatPercent, toNumber } from "@/lib/format";
import { cn } from "@/lib/utils";

/** Faixas: verde < 70%, amarelo 70–99%, vermelho >= 100%. */
export function statusFor(percent: number): BudgetStatus {
  if (percent >= 100) return "EXCEEDED";
  if (percent >= 70) return "WARNING";
  return "OK";
}

const BAR: Record<BudgetStatus, string> = {
  OK: "bg-positive",
  WARNING: "bg-warning",
  EXCEEDED: "bg-negative",
};

const LABEL: Record<BudgetStatus, string> = {
  OK: "Dentro do limite",
  WARNING: "Atenção",
  EXCEEDED: "Limite excedido",
};

export function BudgetBar({ percent, label }: { percent: number; label: string }) {
  const status = statusFor(percent);
  return (
    <div
      role="progressbar"
      aria-label={label}
      aria-valuemin={0}
      aria-valuemax={100}
      aria-valuenow={Math.round(Math.min(percent, 100))}
      aria-valuetext={`${formatPercent(percent)} utilizado, ${LABEL[status].toLowerCase()}`}
      className="h-2.5 w-full overflow-hidden rounded-full bg-muted"
    >
      <div
        data-status={status}
        className={cn("h-full rounded-full transition-[width] duration-500", BAR[status])}
        style={{ width: `${Math.min(Math.max(percent, 0), 100)}%` }}
      />
    </div>
  );
}

export function BudgetProgressItem({
  budget,
  compact = false,
}: {
  budget: Progress;
  compact?: boolean;
}) {
  const percent = toNumber(budget.percent);
  const status = statusFor(percent);
  const remaining = toNumber(budget.remaining);
  return (
    <div className={cn("flex flex-col gap-2", !budget.active && "opacity-60")}>
      <div className="flex items-center gap-3">
        {!compact && <CategoryIcon icon={budget.icon} color={budget.color} />}
        <div className="min-w-0 flex-1">
          <p className="truncate text-sm font-medium">{budget.name}</p>
          <p className="text-xs text-muted-foreground">
            <MoneyValue value={budget.spent} /> de <MoneyValue value={budget.amount} />
          </p>
        </div>
        <span
          className={cn(
            "text-sm font-semibold tabular-nums",
            status === "EXCEEDED" && "text-negative",
            status === "WARNING" && "text-warning",
          )}
        >
          {formatPercent(percent)}
        </span>
      </div>
      <BudgetBar percent={percent} label={`Orçamento ${budget.name}`} />
      {!compact && (
        <p className="text-xs text-muted-foreground">
          {remaining >= 0 ? (
            <>
              Restam <MoneyValue value={remaining} />
            </>
          ) : (
            <span className="text-negative">
              Excedido em <MoneyValue value={-remaining} />
            </span>
          )}
        </p>
      )}
    </div>
  );
}
