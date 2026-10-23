"use client";

import { Filter, Search, X } from "lucide-react";
import { useEffect, useState } from "react";
import { CategorySelect } from "@/components/category-select";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { Label } from "@/components/ui/label";
import { NativeSelect } from "@/components/ui/native-select";
import { Popover, PopoverContent, PopoverTrigger } from "@/components/ui/popover";
import { useDebouncedValue } from "@/hooks/use-debounced-value";
import {
  KIND_LABEL,
  type Account,
  type Category,
  type Tag,
  type TransactionKind,
} from "@/lib/api/types";
import { PERIOD_LABEL, rangeFor, type PeriodPreset } from "@/lib/period";
import { activeFilterCount, type TransactionListState } from "@/lib/transaction-filters";

interface Props {
  state: TransactionListState;
  accounts: Account[];
  categories: Category[];
  tags: Tag[];
  onChange: (patch: Partial<TransactionListState>) => void;
  onClear: () => void;
}

function presetFor(from?: string, to?: string): PeriodPreset | "all" {
  if (!from && !to) return "all";
  for (const p of ["current", "3m", "6m", "12m"] as const) {
    const r = rangeFor(p);
    if (r.from === from && r.to === to) return p;
  }
  return "custom";
}

export function TransactionFiltersBar({
  state,
  accounts,
  categories,
  tags,
  onChange,
  onClear,
}: Props) {
  const [search, setSearch] = useState(state.search ?? "");
  const debounced = useDebouncedValue(search);

  useEffect(() => {
    if ((state.search ?? "") !== debounced) onChange({ search: debounced || undefined });
    // eslint-disable-next-line react-hooks/exhaustive-deps -- so reage a digitacao
  }, [debounced]);

  const preset = presetFor(state.from, state.to);
  const extra = activeFilterCount(state);

  return (
    <div className="flex flex-col gap-3 lg:flex-row lg:items-end">
      <div className="relative flex-1">
        <Label htmlFor="tx-search" className="sr-only">
          Buscar
        </Label>
        <Search className="pointer-events-none absolute top-1/2 left-3 size-4 -translate-y-1/2 text-muted-foreground" />
        <Input
          id="tx-search"
          type="search"
          placeholder="Buscar por descrição ou observação"
          className="pl-9"
          value={search}
          onChange={(e) => setSearch(e.target.value)}
        />
      </div>

      <div className="grid grid-cols-2 gap-3 sm:flex sm:items-end">
        <div className="flex flex-col gap-1.5">
          <Label htmlFor="tx-period" className="text-xs text-muted-foreground">
            Período (competência)
          </Label>
          <NativeSelect
            id="tx-period"
            className="sm:w-44"
            value={preset}
            onChange={(e) => {
              const v = e.target.value as PeriodPreset | "all";
              if (v === "all") onChange({ from: undefined, to: undefined });
              else if (v !== "custom") {
                const r = rangeFor(v);
                onChange({ from: r.from, to: r.to });
              } else {
                const r = rangeFor("current");
                onChange({ from: state.from ?? r.from, to: state.to ?? r.to });
              }
            }}
          >
            <option value="all">Todo o período</option>
            {Object.entries(PERIOD_LABEL).map(([v, label]) => (
              <option key={v} value={v}>
                {label}
              </option>
            ))}
          </NativeSelect>
        </div>
        {preset === "custom" && (
          <>
            <div className="flex flex-col gap-1.5">
              <Label htmlFor="tx-from" className="text-xs text-muted-foreground">
                De
              </Label>
              <Input
                id="tx-from"
                type="date"
                value={state.from ?? ""}
                onChange={(e) => onChange({ from: e.target.value || undefined })}
              />
            </div>
            <div className="flex flex-col gap-1.5">
              <Label htmlFor="tx-to" className="text-xs text-muted-foreground">
                Até
              </Label>
              <Input
                id="tx-to"
                type="date"
                value={state.to ?? ""}
                onChange={(e) => onChange({ to: e.target.value || undefined })}
              />
            </div>
          </>
        )}

        <Popover>
          <PopoverTrigger asChild>
            <Button variant="outline" className="col-span-2 sm:col-span-1">
              <Filter /> Filtros
              {extra > 0 && (
                <span className="rounded-full bg-primary px-1.5 text-xs text-primary-foreground">
                  {extra}
                </span>
              )}
            </Button>
          </PopoverTrigger>
          <PopoverContent align="end" className="w-80 space-y-3">
            <div className="flex flex-col gap-1.5">
              <Label htmlFor="f-account">Conta</Label>
              <NativeSelect
                id="f-account"
                value={state.accountIds?.[0] ?? ""}
                onChange={(e) =>
                  onChange({ accountIds: e.target.value ? [e.target.value] : undefined })
                }
              >
                <option value="">Todas</option>
                {accounts.map((a) => (
                  <option key={a.id} value={a.id}>
                    {a.nickname}
                  </option>
                ))}
              </NativeSelect>
            </div>
            <div className="flex flex-col gap-1.5">
              <Label htmlFor="f-category">Categoria</Label>
              <CategorySelect
                id="f-category"
                categories={categories}
                placeholder="Todas"
                disabled={Boolean(state.uncategorized)}
                value={state.categoryIds?.[0] ?? null}
                onValueChange={(v) =>
                  onChange({ uncategorized: undefined, categoryIds: v ? [v] : undefined })
                }
              />
              <label className="flex items-center gap-2 text-sm">
                <input
                  type="checkbox"
                  className="size-4 accent-primary"
                  checked={Boolean(state.uncategorized)}
                  onChange={(e) =>
                    onChange({
                      uncategorized: e.target.checked || undefined,
                      categoryIds: undefined,
                    })
                  }
                />
                Somente sem categoria
              </label>
            </div>
            <div className="flex flex-col gap-1.5">
              <Label htmlFor="f-tag">Tag</Label>
              <NativeSelect
                id="f-tag"
                value={state.tagIds?.[0] ?? ""}
                onChange={(e) =>
                  onChange({ tagIds: e.target.value ? [e.target.value] : undefined })
                }
              >
                <option value="">Todas</option>
                {tags.map((t) => (
                  <option key={t.id} value={t.id}>
                    #{t.name}
                  </option>
                ))}
              </NativeSelect>
            </div>
            <div className="flex flex-col gap-1.5">
              <Label htmlFor="f-kind">Tipo</Label>
              <NativeSelect
                id="f-kind"
                value={state.kinds?.[0] ?? ""}
                onChange={(e) =>
                  onChange({
                    kinds: e.target.value ? [e.target.value as TransactionKind] : undefined,
                  })
                }
              >
                <option value="">Todos</option>
                {Object.entries(KIND_LABEL).map(([v, label]) => (
                  <option key={v} value={v}>
                    {label}
                  </option>
                ))}
              </NativeSelect>
            </div>
            <fieldset className="grid grid-cols-2 gap-2">
              <legend className="mb-1.5 text-sm font-medium">Valor (R$, absoluto)</legend>
              <Input
                aria-label="Valor mínimo"
                inputMode="decimal"
                placeholder="mín."
                defaultValue={state.minAmount ?? ""}
                onBlur={(e) =>
                  onChange({ minAmount: e.target.value.replace(",", ".") || undefined })
                }
              />
              <Input
                aria-label="Valor máximo"
                inputMode="decimal"
                placeholder="máx."
                defaultValue={state.maxAmount ?? ""}
                onBlur={(e) =>
                  onChange({ maxAmount: e.target.value.replace(",", ".") || undefined })
                }
              />
            </fieldset>
          </PopoverContent>
        </Popover>

        {(extra > 0 || state.search || state.from) && (
          <Button
            variant="ghost"
            className="col-span-2 sm:col-span-1"
            onClick={() => {
              setSearch("");
              onClear();
            }}
          >
            <X /> Limpar
          </Button>
        )}
      </div>
    </div>
  );
}
