"use client";

import { useQuery } from "@tanstack/react-query";
import { ArrowDownRight, ArrowUpRight, CreditCard, Scale, Upload } from "lucide-react";
import Link from "next/link";
import { usePathname, useRouter, useSearchParams } from "next/navigation";
import { Suspense, useMemo } from "react";
import { BankBadge } from "@/components/bank-badge";
import { BudgetProgressItem } from "@/components/budget-progress";
import { CategoryIcon } from "@/components/category-icon";
import { EmptyState, ErrorState } from "@/components/data-state";
import { MoneyValue } from "@/components/money-value";
import { PageHeader } from "@/components/page-header";
import { PeriodFilter } from "@/components/period-filter";
import { Button } from "@/components/ui/button";
import { Card, CardDescription, CardHeader, CardTitle } from "@/components/ui/card";
import { Skeleton } from "@/components/ui/skeleton";
import { queryKeys, useAccounts } from "@/hooks/use-resources";
import { dashboardApi } from "@/lib/api/resources";
import type { CategoryTotal, Dashboard } from "@/lib/api/types";
import { formatDate, formatMonth, toNumber } from "@/lib/format";
import { parsePeriod, type Period } from "@/lib/period";
import { toTransactionParams } from "@/lib/transaction-filters";
import { cn } from "@/lib/utils";
import { CategoryDonut, MonthlyBars, TagBars } from "./charts";

function StatTile({
  label,
  value,
  icon: Icon,
  tone,
  signed,
  hint,
}: {
  label: string;
  value: string;
  icon: React.ElementType;
  tone?: "positive" | "negative" | "neutral";
  signed?: boolean;
  hint?: string;
}) {
  return (
    <Card className="gap-2">
      <div className="flex items-center justify-between">
        <span className="text-sm text-muted-foreground">{label}</span>
        <span
          className={cn(
            "flex size-8 items-center justify-center rounded-lg",
            tone === "positive" && "bg-positive/10 text-positive",
            tone === "negative" && "bg-negative/10 text-negative",
            (!tone || tone === "neutral") && "bg-primary/10 text-primary",
          )}
          aria-hidden="true"
        >
          <Icon className="size-4" />
        </span>
      </div>
      <MoneyValue
        value={value}
        signed={signed}
        colored={signed}
        className="text-2xl font-semibold tracking-tight sm:text-[1.75rem]"
      />
      {hint && <span className="text-xs text-muted-foreground">{hint}</span>}
    </Card>
  );
}

function DashboardSkeleton() {
  return (
    <div className="space-y-4" role="status" aria-label="Carregando dashboard">
      <div className="grid gap-4 sm:grid-cols-2 xl:grid-cols-4">
        {Array.from({ length: 4 }, (_, i) => (
          <Skeleton key={i} className="h-28 rounded-2xl" />
        ))}
      </div>
      <div className="grid gap-4 lg:grid-cols-2">
        <Skeleton className="h-72 rounded-2xl" />
        <Skeleton className="h-72 rounded-2xl" />
      </div>
    </div>
  );
}

function DashboardView() {
  const router = useRouter();
  const pathname = usePathname();
  const searchParams = useSearchParams();
  const period = useMemo(
    () => parsePeriod(new URLSearchParams(searchParams.toString())),
    [searchParams],
  );
  const accountId = searchParams.get("account");
  const accounts = useAccounts();

  const dashboard = useQuery({
    queryKey: [...queryKeys.dashboard, period.from, period.to, accountId],
    queryFn: () =>
      dashboardApi.get({
        from: period.from,
        to: period.to,
        accountIds: accountId ? [accountId] : undefined,
      }),
    placeholderData: (prev) => prev,
  });

  const setParams = (p: Period, account: string | null) => {
    const params = new URLSearchParams();
    if (p.preset !== "current") params.set("period", p.preset);
    if (p.preset === "custom") {
      params.set("from", p.from);
      params.set("to", p.to);
    }
    if (account) params.set("account", account);
    const qs = params.toString();
    router.replace(qs ? `${pathname}?${qs}` : pathname, { scroll: false });
  };

  /** Clique numa fatia/barra abre a lista de transacoes filtrada. */
  const drill = (extra: Parameters<typeof toTransactionParams>[0]) => {
    const params = toTransactionParams({
      from: period.from,
      to: period.to,
      accountIds: accountId ? [accountId] : undefined,
      ...extra,
    });
    router.push(`/transactions?${params.toString()}`);
  };
  const drillCategory = (kind: "EXPENSE" | "INCOME") => (c: CategoryTotal) =>
    drill(c.id ? { categoryIds: [c.id], kinds: [kind] } : { uncategorized: true, kinds: [kind] });

  return (
    <>
      <PageHeader
        title="Dashboard"
        description={`${formatDate(period.from)} a ${formatDate(period.to)} · por competência`}
        actions={
          <PeriodFilter
            period={period}
            accountId={accountId}
            accounts={accounts.data ?? []}
            onPeriodChange={(p) => setParams(p, accountId)}
            onAccountChange={(a) => setParams(period, a)}
          />
        }
      />

      {dashboard.isLoading ? (
        <DashboardSkeleton />
      ) : dashboard.error ? (
        <ErrorState error={dashboard.error} onRetry={() => void dashboard.refetch()} />
      ) : dashboard.data ? (
        <DashboardContent
          data={dashboard.data}
          fetching={dashboard.isFetching}
          onCategory={drillCategory}
          onTag={(tagId) => drill({ tagIds: [tagId], kinds: ["EXPENSE"] })}
          onMonth={(month) => {
            const [y, m] = month.split("-").map(Number);
            const last = new Date(y!, m!, 0).getDate();
            drill({ from: `${month}-01`, to: `${month}-${String(last).padStart(2, "0")}` });
          }}
        />
      ) : null}
    </>
  );
}

function DashboardContent({
  data,
  fetching,
  onCategory,
  onTag,
  onMonth,
}: {
  data: Dashboard;
  fetching: boolean;
  onCategory: (kind: "EXPENSE" | "INCOME") => (c: CategoryTotal) => void;
  onTag: (tagId: string) => void;
  onMonth: (month: string) => void;
}) {
  const s = data.summary;
  const empty =
    toNumber(s.income) === 0 && toNumber(s.expenses) === 0 && data.topExpenses.length === 0;

  return (
    <div
      className={cn("space-y-4 transition-opacity", fetching && "opacity-70")}
      aria-busy={fetching}
    >
      <section aria-label="Resumo" className="grid gap-4 sm:grid-cols-2 xl:grid-cols-4">
        <StatTile label="Receitas" value={s.income} icon={ArrowUpRight} tone="positive" />
        <StatTile label="Despesas" value={s.expenses} icon={ArrowDownRight} tone="negative" />
        <StatTile label="Saldo do período" value={s.balance} icon={Scale} signed />
        <StatTile
          label="Fatura atual dos cartões"
          value={s.cardInvoicesTotal}
          icon={CreditCard}
          hint={
            data.cardInvoices.length
              ? `${data.cardInvoices.length} cartão(ões) · próximo vencimento`
              : "Nenhum cartão cadastrado"
          }
        />
      </section>

      {empty ? (
        <EmptyState
          title="Sem movimentações neste período"
          description="Importe um extrato ou ajuste o período para ver seus gráficos."
          action={
            <Button asChild>
              <Link href="/import">
                <Upload /> Importar extrato
              </Link>
            </Button>
          }
        />
      ) : (
        <>
          <div className="grid gap-4 lg:grid-cols-2">
            <Card>
              <CardHeader>
                <div>
                  <CardTitle>Despesas por categoria</CardTitle>
                  <CardDescription>Clique para ver as transações</CardDescription>
                </div>
              </CardHeader>
              {data.expensesByCategory.length ? (
                <CategoryDonut
                  data={data.expensesByCategory}
                  totalLabel="Despesas"
                  onSelect={onCategory("EXPENSE")}
                />
              ) : (
                <EmptyState title="Sem despesas no período" />
              )}
            </Card>
            <Card>
              <CardHeader>
                <div>
                  <CardTitle>Receitas por categoria</CardTitle>
                  <CardDescription>Clique para ver as transações</CardDescription>
                </div>
              </CardHeader>
              {data.incomeByCategory.length ? (
                <CategoryDonut
                  data={data.incomeByCategory}
                  totalLabel="Receitas"
                  onSelect={onCategory("INCOME")}
                />
              ) : (
                <EmptyState title="Sem receitas no período" />
              )}
            </Card>
          </div>

          <Card>
            <CardHeader>
              <div>
                <CardTitle>Receitas × despesas por mês</CardTitle>
                <CardDescription>Clique num mês para ver as transações</CardDescription>
              </div>
            </CardHeader>
            <MonthlyBars data={data.monthly} onSelect={onMonth} />
            <details className="text-sm">
              <summary className="cursor-pointer text-muted-foreground hover:text-foreground">
                Ver tabela
              </summary>
              <table className="mt-2 w-full text-left">
                <thead className="text-xs text-muted-foreground uppercase">
                  <tr>
                    <th className="py-1 font-medium">Mês</th>
                    <th className="py-1 text-right font-medium">Receitas</th>
                    <th className="py-1 text-right font-medium">Despesas</th>
                    <th className="py-1 text-right font-medium">Saldo</th>
                  </tr>
                </thead>
                <tbody className="tabular-nums">
                  {data.monthly.map((m) => (
                    <tr key={m.month} className="border-t">
                      <td className="py-1.5 capitalize">{formatMonth(m.month)}</td>
                      <td className="py-1.5 text-right">
                        <MoneyValue value={m.income} />
                      </td>
                      <td className="py-1.5 text-right">
                        <MoneyValue value={m.expenses} />
                      </td>
                      <td className="py-1.5 text-right">
                        <MoneyValue value={toNumber(m.income) - toNumber(m.expenses)} signed />
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </details>
          </Card>

          <div className="grid gap-4 lg:grid-cols-2">
            <Card>
              <CardHeader>
                <CardTitle>Despesas por tag</CardTitle>
              </CardHeader>
              {data.expensesByTag.length ? (
                <TagBars data={data.expensesByTag} onSelect={(t) => onTag(t.id)} />
              ) : (
                <EmptyState
                  title="Nenhuma despesa com tag"
                  description="Use tags como “viagem-2026” para acompanhar gastos que cruzam categorias."
                />
              )}
            </Card>
            <Card>
              <CardHeader>
                <CardTitle>Maiores gastos</CardTitle>
              </CardHeader>
              {data.topExpenses.length ? (
                <ol className="divide-y">
                  {data.topExpenses.map((t) => (
                    <li key={t.id} className="flex items-center gap-3 py-2.5">
                      {t.categoryIcon && t.categoryColor ? (
                        <CategoryIcon icon={t.categoryIcon} color={t.categoryColor} size="sm" />
                      ) : (
                        <CategoryIcon icon="circle-ellipsis" color="#94A3B8" size="sm" />
                      )}
                      <div className="min-w-0 flex-1">
                        <p className="truncate text-sm font-medium">{t.description}</p>
                        <p className="truncate text-xs text-muted-foreground">
                          {formatDate(t.transactionDate)} · {t.accountNickname}
                          {t.categoryName ? ` · ${t.categoryName}` : ""}
                        </p>
                      </div>
                      <MoneyValue value={t.amount} signed className="text-sm font-semibold" />
                    </li>
                  ))}
                </ol>
              ) : (
                <EmptyState title="Sem despesas no período" />
              )}
            </Card>
          </div>

          <div className="grid gap-4 lg:grid-cols-2">
            <Card>
              <CardHeader>
                <div>
                  <CardTitle>Orçamentos</CardTitle>
                  <CardDescription>Progresso do mês</CardDescription>
                </div>
                <Button variant="ghost" size="sm" asChild>
                  <Link href="/budgets">Gerenciar</Link>
                </Button>
              </CardHeader>
              {data.budgets.length ? (
                <div className="space-y-4">
                  {data.budgets.map((b) => (
                    <BudgetProgressItem key={b.id} budget={b} />
                  ))}
                </div>
              ) : (
                <EmptyState
                  title="Nenhum orçamento"
                  action={
                    <Button variant="outline" size="sm" asChild>
                      <Link href="/budgets">Criar orçamento</Link>
                    </Button>
                  }
                />
              )}
            </Card>
            <Card>
              <CardHeader>
                <CardTitle>Faturas em aberto</CardTitle>
              </CardHeader>
              {data.cardInvoices.length ? (
                <ul className="divide-y">
                  {data.cardInvoices.map((c) => (
                    <li key={c.accountId} className="flex items-center gap-3 py-3">
                      <BankBadge bank={c.bank} />
                      <div className="min-w-0 flex-1">
                        <p className="truncate text-sm font-medium">{c.nickname}</p>
                        <p className="text-xs text-muted-foreground">
                          Vence em {formatDate(c.dueDate)}
                        </p>
                      </div>
                      <MoneyValue value={c.amount} className="font-semibold" />
                    </li>
                  ))}
                </ul>
              ) : (
                <EmptyState title="Nenhum cartão de crédito cadastrado" />
              )}
            </Card>
          </div>
        </>
      )}
    </div>
  );
}

export default function DashboardPage() {
  return (
    <Suspense fallback={<DashboardSkeleton />}>
      <DashboardView />
    </Suspense>
  );
}
