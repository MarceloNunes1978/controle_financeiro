"use client";

import { ArrowDown, ArrowLeftRight, ArrowUp, Download, Plus } from "lucide-react";
import { usePathname, useRouter, useSearchParams } from "next/navigation";
import { Suspense, useCallback, useMemo, useState } from "react";
import { toast } from "sonner";
import { BankBadge } from "@/components/bank-badge";
import { CategoryIcon } from "@/components/category-icon";
import { DataState, LoadingRows } from "@/components/data-state";
import { MoneyValue } from "@/components/money-value";
import { PageHeader } from "@/components/page-header";
import { Badge, ColorBadge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { Card } from "@/components/ui/card";
import { Checkbox } from "@/components/ui/checkbox";
import {
  Dialog,
  DialogContent,
  DialogDescription,
  DialogHeader,
  DialogTitle,
} from "@/components/ui/dialog";
import {
  Table,
  TableBody,
  TableCell,
  TableHead,
  TableHeader,
  TableRow,
} from "@/components/ui/table";
import {
  errorMessage,
  queryKeys,
  useAccounts,
  useApiMutation,
  useCategories,
  useTags,
  useTransactions,
} from "@/hooks/use-resources";
import { transactionsApi } from "@/lib/api/resources";
import type { Transaction, UpdateTransactionInput } from "@/lib/api/types";
import { formatDate } from "@/lib/format";
import {
  parseTransactionParams,
  toTransactionParams,
  type TransactionListState,
} from "@/lib/transaction-filters";
import { cn } from "@/lib/utils";
import { BatchBar } from "./batch-bar";
import { TransactionFiltersBar } from "./transaction-filters-bar";
import { TransactionForm } from "./transaction-form";
import { SuggestRuleDialog, type RuleSuggestion } from "./suggest-rule-dialog";

const PAGE_SIZE = 50;

const SORTS: { value: string; label: string }[] = [
  { value: "competenceDate,desc", label: "Mais recentes" },
  { value: "competenceDate,asc", label: "Mais antigas" },
  { value: "amount,asc", label: "Maiores saídas" },
  { value: "amount,desc", label: "Maiores entradas" },
  { value: "description,asc", label: "Descrição (A–Z)" },
];

function TransactionsView() {
  const router = useRouter();
  const pathname = usePathname();
  const searchParams = useSearchParams();
  const state = useMemo(
    () => parseTransactionParams(new URLSearchParams(searchParams.toString())),
    [searchParams],
  );

  const accounts = useAccounts();
  const categories = useCategories();
  const tags = useTags();
  const query = { ...state, size: PAGE_SIZE };
  const transactions = useTransactions(query);

  const [selected, setSelected] = useState<Set<string>>(new Set());
  const [editing, setEditing] = useState<Transaction | "new" | null>(null);
  const [suggestion, setSuggestion] = useState<RuleSuggestion | null>(null);

  const update = useCallback(
    (patch: Partial<TransactionListState>) => {
      const next = { ...state, page: 0, ...patch };
      const qs = toTransactionParams(next).toString();
      router.replace(qs ? `${pathname}?${qs}` : pathname, { scroll: false });
      setSelected(new Set());
    },
    [state, router, pathname],
  );

  const invalidate = [queryKeys.transactions(), queryKeys.dashboard, queryKeys.budgets];
  const create = useApiMutation(transactionsApi.create, {
    invalidate,
    success: "Transação cadastrada.",
    onSuccess: () => setEditing(null),
  });
  const save = useApiMutation(
    ({ id, input }: { id: string; input: UpdateTransactionInput; previous?: Transaction }) =>
      transactionsApi.update(id, input),
    { invalidate, success: "Transação atualizada." },
  );
  const batch = useApiMutation(transactionsApi.batch, {
    invalidate,
    success: (r) => `${r.updated} transações atualizadas.`,
    onSuccess: () => setSelected(new Set()),
  });
  const remove = useApiMutation(transactionsApi.remove, {
    invalidate,
    success: "Transação excluída.",
    onSuccess: () => setEditing(null),
  });

  const rows = transactions.data?.content ?? [];
  const allSelected = rows.length > 0 && rows.every((r) => selected.has(r.id));
  const toggleAll = () => setSelected(allSelected ? new Set() : new Set(rows.map((r) => r.id)));
  const toggleOne = (id: string) =>
    setSelected((prev) => {
      const next = new Set(prev);
      if (next.has(id)) next.delete(id);
      else next.add(id);
      return next;
    });

  const ready = accounts.data && categories.data && tags.data;

  return (
    <>
      <PageHeader
        title="Transações"
        description="Busque, filtre e classifique seus lançamentos."
        actions={
          <>
            <Button
              variant="outline"
              onClick={() =>
                transactionsApi
                  .exportCsv(state)
                  .catch((e) => toast.error(errorMessage(e, "Falha ao exportar.")))
              }
            >
              <Download /> Exportar CSV
            </Button>
            <Button onClick={() => setEditing("new")} disabled={!accounts.data?.length}>
              <Plus /> Nova transação
            </Button>
          </>
        }
      />

      <Card className="mb-4">
        <TransactionFiltersBar
          state={state}
          accounts={accounts.data ?? []}
          categories={categories.data ?? []}
          tags={tags.data ?? []}
          onChange={update}
          onClear={() => router.replace(pathname, { scroll: false })}
        />
      </Card>

      <Card className={cn("p-0 sm:p-0", selected.size > 0 && "mb-28")}>
        <div className="flex items-center justify-between gap-3 border-b px-4 py-3">
          <p className="text-sm text-muted-foreground" aria-live="polite">
            {transactions.data
              ? `${transactions.data.totalElements.toLocaleString("pt-BR")} transações`
              : "Carregando…"}
          </p>
          <label className="flex items-center gap-2 text-sm">
            <span className="text-muted-foreground">Ordenar</span>
            <select
              className="h-8 rounded-md border border-input bg-card px-2 text-sm"
              value={state.sort}
              onChange={(e) => update({ sort: e.target.value })}
            >
              {SORTS.map((s) => (
                <option key={s.value} value={s.value}>
                  {s.label}
                </option>
              ))}
            </select>
          </label>
        </div>

        <div className="p-2 sm:p-3">
          <DataState
            isLoading={transactions.isLoading}
            error={transactions.error}
            data={transactions.data}
            onRetry={() => void transactions.refetch()}
            isEmpty={(d) => d.content.length === 0}
            emptyTitle="Nenhuma transação encontrada"
            emptyDescription="Ajuste os filtros, importe um extrato ou cadastre uma transação manual."
            loading={<LoadingRows rows={8} />}
          >
            {(page) => (
              <>
                {/* Tabela (md+) */}
                <Table className="hidden md:table">
                  <TableHeader>
                    <TableRow className="hover:bg-transparent">
                      <TableHead className="w-10">
                        <Checkbox
                          aria-label="Selecionar todas desta página"
                          checked={allSelected ? true : selected.size > 0 ? "indeterminate" : false}
                          onCheckedChange={toggleAll}
                        />
                      </TableHead>
                      <TableHead>Data</TableHead>
                      <TableHead>Descrição</TableHead>
                      <TableHead>Categoria</TableHead>
                      <TableHead>Conta</TableHead>
                      <TableHead className="text-right">Valor</TableHead>
                    </TableRow>
                  </TableHeader>
                  <TableBody>
                    {page.content.map((t) => (
                      <TableRow
                        key={t.id}
                        data-state={selected.has(t.id) ? "selected" : undefined}
                        className="cursor-pointer"
                        onClick={() => setEditing(t)}
                      >
                        <TableCell onClick={(e) => e.stopPropagation()}>
                          <Checkbox
                            aria-label={`Selecionar ${t.description}`}
                            checked={selected.has(t.id)}
                            onCheckedChange={() => toggleOne(t.id)}
                          />
                        </TableCell>
                        <TableCell className="whitespace-nowrap tabular-nums">
                          {formatDate(t.transactionDate)}
                          {t.competenceDate !== t.transactionDate && (
                            <span className="block text-xs text-muted-foreground">
                              fatura {formatDate(t.competenceDate).slice(3)}
                            </span>
                          )}
                        </TableCell>
                        <TableCell className="max-w-[22rem]">
                          <button
                            type="button"
                            className="block max-w-full truncate text-left font-medium hover:underline focus-visible:underline"
                            onClick={(e) => {
                              e.stopPropagation();
                              setEditing(t);
                            }}
                          >
                            {t.description}
                          </button>
                          <TransactionMeta t={t} />
                        </TableCell>
                        <TableCell>
                          <CategoryCell t={t} />
                        </TableCell>
                        <TableCell className="whitespace-nowrap text-muted-foreground">
                          {t.accountNickname}
                        </TableCell>
                        <TableCell className="text-right font-medium">
                          <AmountCell t={t} />
                        </TableCell>
                      </TableRow>
                    ))}
                  </TableBody>
                </Table>

                {/* Lista (mobile) */}
                <ul className="divide-y md:hidden">
                  {page.content.map((t) => (
                    <li key={t.id} className="flex items-center gap-3 px-2 py-3">
                      <Checkbox
                        aria-label={`Selecionar ${t.description}`}
                        checked={selected.has(t.id)}
                        onCheckedChange={() => toggleOne(t.id)}
                      />
                      <button
                        type="button"
                        className="flex min-w-0 flex-1 items-center gap-3 text-left"
                        onClick={() => setEditing(t)}
                      >
                        {t.category ? (
                          <CategoryIcon icon={t.category.icon} color={t.category.color} />
                        ) : (
                          <BankBadge bank={t.accountBank} />
                        )}
                        <span className="min-w-0 flex-1">
                          <span className="block truncate font-medium">{t.description}</span>
                          <span className="block truncate text-xs text-muted-foreground">
                            {formatDate(t.transactionDate)} · {t.accountNickname}
                            {t.category ? ` · ${t.category.name}` : ""}
                          </span>
                        </span>
                        <span className="text-sm font-semibold">
                          <AmountCell t={t} />
                        </span>
                      </button>
                    </li>
                  ))}
                </ul>

                {page.totalPages > 1 && (
                  <nav
                    className="flex items-center justify-between gap-2 px-2 pt-3"
                    aria-label="Paginação"
                  >
                    <Button
                      variant="outline"
                      size="sm"
                      disabled={page.page === 0}
                      onClick={() => update({ page: page.page - 1 })}
                    >
                      Anterior
                    </Button>
                    <span className="text-sm text-muted-foreground">
                      Página {page.page + 1} de {page.totalPages}
                    </span>
                    <Button
                      variant="outline"
                      size="sm"
                      disabled={page.page + 1 >= page.totalPages}
                      onClick={() => update({ page: page.page + 1 })}
                    >
                      Próxima
                    </Button>
                  </nav>
                )}
              </>
            )}
          </DataState>
        </div>
      </Card>

      {selected.size > 0 && ready && (
        <BatchBar
          count={selected.size}
          categories={categories.data}
          tags={tags.data}
          pending={batch.isPending}
          onClear={() => setSelected(new Set())}
          onApply={(input) => batch.mutate({ ...input, ids: [...selected] })}
        />
      )}

      <Dialog open={editing !== null} onOpenChange={(open) => !open && setEditing(null)}>
        <DialogContent className="max-w-2xl">
          <DialogHeader>
            <DialogTitle>{editing === "new" ? "Nova transação" : "Editar transação"}</DialogTitle>
            <DialogDescription>
              {editing === "new"
                ? "Lançamentos manuais, como gastos em dinheiro."
                : "Ajuste a classificação desta transação."}
            </DialogDescription>
          </DialogHeader>
          {editing !== null && ready && (
            <TransactionForm
              transaction={editing === "new" ? undefined : editing}
              accounts={accounts.data}
              categories={categories.data}
              tags={tags.data}
              submitting={create.isPending || save.isPending}
              onCancel={() => setEditing(null)}
              onCreate={(input) => create.mutate(input)}
              onUpdate={(id, input) => {
                const previous = editing === "new" ? undefined : editing;
                save.mutate(
                  { id, input },
                  {
                    onSuccess: (updated) => {
                      setEditing(null);
                      // Classificou manualmente: sugere criar uma regra para as proximas.
                      if (updated.category && updated.category.id !== previous?.category?.id) {
                        setSuggestion({ transaction: updated });
                      }
                    },
                  },
                );
              }}
            />
          )}
          {editing !== null && editing !== "new" && (
            <div className="border-t pt-3">
              <Button
                variant="ghost"
                className="text-destructive hover:text-destructive"
                onClick={() => {
                  if (window.confirm("Excluir esta transação?")) remove.mutate(editing.id);
                }}
              >
                Excluir transação
              </Button>
            </div>
          )}
        </DialogContent>
      </Dialog>

      <SuggestRuleDialog suggestion={suggestion} onClose={() => setSuggestion(null)} />
    </>
  );
}

function TransactionMeta({ t }: { t: Transaction }) {
  if (!t.installmentNumber && t.tags.length === 0 && t.source !== "MANUAL") return null;
  return (
    <span className="mt-1 flex flex-wrap items-center gap-1">
      {t.installmentNumber && (
        <Badge variant="muted">
          Parcela {t.installmentNumber}/{t.installmentTotal}
        </Badge>
      )}
      {t.source === "MANUAL" && <Badge variant="outline">Manual</Badge>}
      {t.tags.map((tag) => (
        <ColorBadge key={tag.id} color={tag.color}>
          #{tag.name}
        </ColorBadge>
      ))}
    </span>
  );
}

function CategoryCell({ t }: { t: Transaction }) {
  if (t.kind === "INTERNAL_TRANSFER") {
    return (
      <span className="inline-flex items-center gap-1.5 text-sm text-muted-foreground">
        <ArrowLeftRight className="size-4" /> Transferência
      </span>
    );
  }
  if (!t.category) {
    return <span className="text-sm text-muted-foreground italic">Sem categoria</span>;
  }
  return (
    <span className="inline-flex items-center gap-2 text-sm">
      <CategoryIcon icon={t.category.icon} color={t.category.color} size="sm" />
      {t.category.name}
    </span>
  );
}

function AmountCell({ t }: { t: Transaction }) {
  if (t.kind === "INTERNAL_TRANSFER") {
    return (
      <span className="inline-flex items-center gap-1 text-muted-foreground">
        {Number(t.amount) < 0 ? (
          <ArrowUp className="size-3.5" aria-label="Saída" />
        ) : (
          <ArrowDown className="size-3.5" aria-label="Entrada" />
        )}
        <MoneyValue value={t.amount} signed colored={false} />
      </span>
    );
  }
  return <MoneyValue value={t.amount} signed />;
}

export default function TransactionsPage() {
  return (
    <Suspense fallback={<LoadingRows rows={8} />}>
      <TransactionsView />
    </Suspense>
  );
}
