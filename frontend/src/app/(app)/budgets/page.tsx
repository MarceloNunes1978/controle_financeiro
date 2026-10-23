"use client";

import { useQuery } from "@tanstack/react-query";
import { ChevronLeft, ChevronRight, Pencil, Plus, Trash2 } from "lucide-react";
import { useState } from "react";
import { BudgetProgressItem } from "@/components/budget-progress";
import { CategorySelect } from "@/components/category-select";
import { ConfirmDialog } from "@/components/confirm-dialog";
import { DataState } from "@/components/data-state";
import { PageHeader } from "@/components/page-header";
import { Button } from "@/components/ui/button";
import { Card } from "@/components/ui/card";
import {
  Dialog,
  DialogContent,
  DialogDescription,
  DialogFooter,
  DialogHeader,
  DialogTitle,
} from "@/components/ui/dialog";
import { Input } from "@/components/ui/input";
import { Label } from "@/components/ui/label";
import { queryKeys, useApiMutation, useCategories } from "@/hooks/use-resources";
import { budgetsApi } from "@/lib/api/resources";
import type { BudgetProgress } from "@/lib/api/types";
import { formatMonth, parseMoneyInput } from "@/lib/format";

function currentMonth(): string {
  const d = new Date();
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, "0")}`;
}

function shiftMonth(month: string, delta: number): string {
  const [y, m] = month.split("-").map(Number);
  const d = new Date(y!, m! - 1 + delta, 1);
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, "0")}`;
}

function BudgetDialog({
  budget,
  existing,
  onClose,
}: {
  budget: BudgetProgress | "new";
  existing: BudgetProgress[];
  onClose: () => void;
}) {
  const categories = useCategories();
  const isNew = budget === "new";
  const [scope, setScope] = useState<"general" | "category">(
    isNew
      ? existing.some((b) => !b.categoryId)
        ? "category"
        : "general"
      : budget.categoryId
        ? "category"
        : "general",
  );
  const [categoryId, setCategoryId] = useState<string | null>(isNew ? null : budget.categoryId);
  const [amount, setAmount] = useState(
    isNew ? "" : Number(budget.amount).toFixed(2).replace(".", ","),
  );
  const [error, setError] = useState<string | null>(null);

  const save = useApiMutation(
    () => {
      const value = parseMoneyInput(amount);
      const input = { categoryId: scope === "general" ? null : categoryId, amount: value ?? "0" };
      return isNew ? budgetsApi.create(input) : budgetsApi.update(budget.id, input);
    },
    {
      invalidate: [queryKeys.budgets, queryKeys.dashboard],
      success: "Orçamento salvo.",
      onSuccess: onClose,
    },
  );

  const submit = (e: React.FormEvent) => {
    e.preventDefault();
    const value = parseMoneyInput(amount);
    if (!value || Number(value) <= 0) return setError("Informe um limite maior que zero.");
    if (scope === "category" && !categoryId) return setError("Selecione a categoria.");
    setError(null);
    save.mutate(undefined);
  };

  return (
    <form onSubmit={submit} className="grid gap-4" noValidate>
      {isNew && (
        <fieldset className="grid gap-2">
          <legend className="mb-1 text-sm font-medium">Tipo de limite</legend>
          <label className="flex items-center gap-2 text-sm">
            <input
              type="radio"
              name="scope"
              className="accent-primary"
              checked={scope === "general"}
              disabled={existing.some((b) => !b.categoryId)}
              onChange={() => setScope("general")}
            />
            Limite mensal geral (todas as despesas)
          </label>
          <label className="flex items-center gap-2 text-sm">
            <input
              type="radio"
              name="scope"
              className="accent-primary"
              checked={scope === "category"}
              onChange={() => setScope("category")}
            />
            Por categoria (inclui subcategorias)
          </label>
        </fieldset>
      )}
      {scope === "category" && (
        <div className="grid gap-1.5">
          <Label htmlFor="budget-category">Categoria</Label>
          <CategorySelect
            id="budget-category"
            categories={categories.data ?? []}
            type="EXPENSE"
            value={categoryId}
            onValueChange={setCategoryId}
            disabled={!isNew}
            placeholder="Selecione"
          />
        </div>
      )}
      <div className="grid gap-1.5">
        <Label htmlFor="budget-amount">Limite mensal (R$)</Label>
        <Input
          id="budget-amount"
          inputMode="decimal"
          placeholder="0,00"
          value={amount}
          onChange={(e) => setAmount(e.target.value)}
          aria-invalid={Boolean(error)}
          aria-describedby={error ? "budget-error" : undefined}
        />
      </div>
      {error && (
        <p id="budget-error" role="alert" className="text-sm text-destructive">
          {error}
        </p>
      )}
      <DialogFooter>
        <Button type="button" variant="outline" onClick={onClose}>
          Cancelar
        </Button>
        <Button type="submit" disabled={save.isPending}>
          {save.isPending ? "Salvando…" : "Salvar"}
        </Button>
      </DialogFooter>
    </form>
  );
}

export default function BudgetsPage() {
  const [month, setMonth] = useState(currentMonth);
  const budgets = useQuery({
    queryKey: [...queryKeys.budgets, month],
    queryFn: () => budgetsApi.list(month),
    placeholderData: (prev) => prev,
  });
  const [editing, setEditing] = useState<BudgetProgress | "new" | null>(null);
  const remove = useApiMutation(budgetsApi.remove, {
    invalidate: [queryKeys.budgets, queryKeys.dashboard],
    success: "Orçamento excluído.",
  });

  return (
    <>
      <PageHeader
        title="Orçamentos"
        description="Limites mensais de gastos. Você recebe alertas por e-mail ao atingir os limiares configurados."
        actions={
          <Button onClick={() => setEditing("new")}>
            <Plus /> Novo orçamento
          </Button>
        }
      />

      <div className="mb-4 flex items-center gap-2">
        <Button
          variant="outline"
          size="icon-sm"
          aria-label="Mês anterior"
          onClick={() => setMonth((m) => shiftMonth(m, -1))}
        >
          <ChevronLeft />
        </Button>
        <span className="min-w-28 text-center font-medium capitalize" aria-live="polite">
          {formatMonth(month)}
        </span>
        <Button
          variant="outline"
          size="icon-sm"
          aria-label="Próximo mês"
          onClick={() => setMonth((m) => shiftMonth(m, 1))}
        >
          <ChevronRight />
        </Button>
        {month !== currentMonth() && (
          <Button variant="ghost" size="sm" onClick={() => setMonth(currentMonth())}>
            Mês atual
          </Button>
        )}
      </div>

      <DataState
        {...budgets}
        onRetry={() => void budgets.refetch()}
        isEmpty={(d) => d.length === 0}
        emptyTitle="Nenhum orçamento definido"
        emptyDescription="Defina um limite mensal geral ou por categoria para acompanhar seus gastos."
        emptyAction={
          <Button onClick={() => setEditing("new")}>
            <Plus /> Criar orçamento
          </Button>
        }
      >
        {(list) => (
          <div className="grid gap-4 md:grid-cols-2 xl:grid-cols-3">
            {list.map((b) => (
              <Card key={b.id} className="gap-3">
                <BudgetProgressItem budget={b} />
                <div className="flex justify-end gap-1">
                  <Button
                    variant="ghost"
                    size="icon-sm"
                    aria-label={`Editar orçamento ${b.name}`}
                    onClick={() => setEditing(b)}
                  >
                    <Pencil />
                  </Button>
                  <ConfirmDialog
                    title={`Excluir orçamento “${b.name}”?`}
                    description="O histórico de alertas deste orçamento também será removido."
                    confirmLabel="Excluir"
                    onConfirm={() => remove.mutate(b.id)}
                    trigger={
                      <Button
                        variant="ghost"
                        size="icon-sm"
                        aria-label={`Excluir orçamento ${b.name}`}
                      >
                        <Trash2 />
                      </Button>
                    }
                  />
                </div>
              </Card>
            ))}
          </div>
        )}
      </DataState>

      <Dialog open={editing !== null} onOpenChange={(open) => !open && setEditing(null)}>
        <DialogContent>
          <DialogHeader>
            <DialogTitle>{editing === "new" ? "Novo orçamento" : "Editar orçamento"}</DialogTitle>
            <DialogDescription>
              O gasto considera a competência: compras no cartão contam no mês da fatura.
            </DialogDescription>
          </DialogHeader>
          {editing !== null && (
            <BudgetDialog
              budget={editing}
              existing={budgets.data ?? []}
              onClose={() => setEditing(null)}
            />
          )}
        </DialogContent>
      </Dialog>
    </>
  );
}
