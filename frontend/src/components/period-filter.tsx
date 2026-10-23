"use client";

import { Input } from "@/components/ui/input";
import { Label } from "@/components/ui/label";
import { NativeSelect } from "@/components/ui/native-select";
import type { Account } from "@/lib/api/types";
import { PERIOD_LABEL, rangeFor, type Period, type PeriodPreset } from "@/lib/period";

/** Filtro global do dashboard: periodo (presets ou personalizado) e conta, em uma linha. */
export function PeriodFilter({
  period,
  accountId,
  accounts,
  onPeriodChange,
  onAccountChange,
}: {
  period: Period;
  accountId: string | null;
  accounts: Account[];
  onPeriodChange: (p: Period) => void;
  onAccountChange: (id: string | null) => void;
}) {
  return (
    <div className="flex flex-wrap items-end gap-3">
      <div className="flex flex-col gap-1.5">
        <Label htmlFor="period-preset" className="text-xs text-muted-foreground">
          Período
        </Label>
        <NativeSelect
          id="period-preset"
          className="w-44"
          value={period.preset}
          onChange={(e) => {
            const preset = e.target.value as PeriodPreset;
            onPeriodChange(preset === "custom" ? { ...period, preset } : rangeFor(preset));
          }}
        >
          {Object.entries(PERIOD_LABEL).map(([value, label]) => (
            <option key={value} value={value}>
              {label}
            </option>
          ))}
        </NativeSelect>
      </div>
      {period.preset === "custom" && (
        <>
          <div className="flex flex-col gap-1.5">
            <Label htmlFor="period-from" className="text-xs text-muted-foreground">
              De
            </Label>
            <Input
              id="period-from"
              type="date"
              value={period.from}
              max={period.to}
              onChange={(e) =>
                e.target.value && onPeriodChange({ ...period, from: e.target.value })
              }
            />
          </div>
          <div className="flex flex-col gap-1.5">
            <Label htmlFor="period-to" className="text-xs text-muted-foreground">
              Até
            </Label>
            <Input
              id="period-to"
              type="date"
              value={period.to}
              min={period.from}
              onChange={(e) => e.target.value && onPeriodChange({ ...period, to: e.target.value })}
            />
          </div>
        </>
      )}
      <div className="flex flex-col gap-1.5">
        <Label htmlFor="period-account" className="text-xs text-muted-foreground">
          Conta
        </Label>
        <NativeSelect
          id="period-account"
          className="w-48"
          value={accountId ?? ""}
          onChange={(e) => onAccountChange(e.target.value || null)}
        >
          <option value="">Todas as contas</option>
          {accounts.map((a) => (
            <option key={a.id} value={a.id}>
              {a.nickname}
            </option>
          ))}
        </NativeSelect>
      </div>
    </div>
  );
}
