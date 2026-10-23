"use client";

import { useState } from "react";
import {
  Bar,
  BarChart,
  CartesianGrid,
  Cell,
  Legend,
  Pie,
  PieChart,
  ResponsiveContainer,
  Tooltip,
  XAxis,
  YAxis,
} from "recharts";
import { MoneyValue } from "@/components/money-value";
import type { CategoryTotal, MonthlyTotal, TagTotal } from "@/lib/api/types";
import { formatCurrency, formatMonth, formatPercent, toNumber } from "@/lib/format";
import { usePrivacy } from "@/lib/privacy-context";
import { cn } from "@/lib/utils";

const compact = new Intl.NumberFormat("pt-BR", {
  notation: "compact",
  maximumFractionDigits: 1,
});

/** Tooltip com tokens de texto (nunca a cor da serie) e respeitando "ocultar valores". */
function TooltipBox({
  title,
  rows,
}: {
  title: string;
  rows: { label: string; value: number; color: string }[];
}) {
  const { hidden } = usePrivacy();
  return (
    <div className="rounded-xl border bg-popover px-3 py-2 text-sm text-popover-foreground shadow-lg">
      <p className="mb-1 font-medium">{title}</p>
      {rows.map((r) => (
        <p key={r.label} className="flex items-center gap-2">
          <span className="size-2.5 rounded-sm" style={{ backgroundColor: r.color }} aria-hidden />
          <span className="text-muted-foreground">{r.label}</span>
          <span className="ml-auto pl-3 font-medium tabular-nums">
            {hidden ? "R$ ••••" : formatCurrency(r.value)}
          </span>
        </p>
      ))}
    </div>
  );
}

/**
 * Rosca por categoria. A legenda ao lado e tambem a "tabela" acessivel: nome, valor e % de cada
 * fatia, clicavel para abrir as transacoes.
 */
export function CategoryDonut({
  data,
  totalLabel,
  onSelect,
}: {
  data: CategoryTotal[];
  totalLabel: string;
  onSelect: (category: CategoryTotal) => void;
}) {
  const [active, setActive] = useState<number | null>(null);
  const total = data.reduce((sum, d) => sum + toNumber(d.total), 0);
  const chartData = data.map((d) => ({ ...d, value: toNumber(d.total) }));

  return (
    <div className="grid items-center gap-4 sm:grid-cols-[minmax(0,200px)_1fr]">
      <div className="relative mx-auto aspect-square w-full max-w-[200px]">
        <ResponsiveContainer width="100%" height="100%">
          <PieChart>
            <Pie
              data={chartData}
              dataKey="value"
              nameKey="name"
              innerRadius="64%"
              outerRadius="100%"
              paddingAngle={0}
              stroke="var(--card)"
              strokeWidth={2}
              isAnimationActive={false}
              onMouseEnter={(_, i) => setActive(i)}
              onMouseLeave={() => setActive(null)}
              onClick={(d) => onSelect(d.payload as CategoryTotal)}
              className="cursor-pointer outline-none"
            >
              {chartData.map((d, i) => (
                <Cell
                  key={d.id ?? "none"}
                  fill={d.color}
                  opacity={active === null || active === i ? 1 : 0.45}
                />
              ))}
            </Pie>
            <Tooltip
              content={({ payload }) => {
                const p = payload?.[0]?.payload as (CategoryTotal & { value: number }) | undefined;
                return p ? (
                  <TooltipBox
                    title={`${p.name} · ${formatPercent(toNumber(p.percent))}`}
                    rows={[{ label: totalLabel, value: p.value, color: p.color }]}
                  />
                ) : null;
              }}
            />
          </PieChart>
        </ResponsiveContainer>
        <div className="pointer-events-none absolute inset-0 flex flex-col items-center justify-center">
          <span className="text-xs text-muted-foreground">Total</span>
          <MoneyValue value={total} className="text-base font-semibold" />
        </div>
      </div>
      <ul className="space-y-1" aria-label={`${totalLabel} por categoria`}>
        {data.map((d, i) => (
          <li key={d.id ?? "none"}>
            <button
              type="button"
              onClick={() => onSelect(d)}
              onMouseEnter={() => setActive(i)}
              onMouseLeave={() => setActive(null)}
              onFocus={() => setActive(i)}
              onBlur={() => setActive(null)}
              className={cn(
                "flex w-full items-center gap-2 rounded-lg px-2 py-1.5 text-left text-sm transition-colors outline-none",
                "hover:bg-muted focus-visible:ring-2 focus-visible:ring-ring",
                active === i && "bg-muted",
              )}
            >
              <span
                className="size-2.5 shrink-0 rounded-sm"
                style={{ backgroundColor: d.color }}
                aria-hidden
              />
              <span className="min-w-0 flex-1 truncate">{d.name}</span>
              <span className="text-xs text-muted-foreground tabular-nums">
                {formatPercent(toNumber(d.percent))}
              </span>
              <MoneyValue value={d.total} className="w-28 text-right font-medium" />
            </button>
          </li>
        ))}
      </ul>
    </div>
  );
}

/** Barras horizontais por tag (uma serie, uma cor). */
export function TagBars({
  data,
  onSelect,
}: {
  data: TagTotal[];
  onSelect: (tag: TagTotal) => void;
}) {
  const { hidden } = usePrivacy();
  const chartData = data.map((d) => ({ ...d, value: toNumber(d.total), label: `#${d.name}` }));
  return (
    <div style={{ height: Math.max(160, chartData.length * 36) }}>
      <ResponsiveContainer width="100%" height="100%">
        <BarChart
          data={chartData}
          layout="vertical"
          margin={{ left: 8, right: 16 }}
          barCategoryGap={8}
        >
          <CartesianGrid horizontal={false} stroke="var(--border)" />
          <XAxis
            type="number"
            tickLine={false}
            axisLine={false}
            tick={{ fill: "var(--muted-foreground)", fontSize: 12 }}
            tickFormatter={(v: number) => (hidden ? "•••" : compact.format(v))}
          />
          <YAxis
            type="category"
            dataKey="label"
            width={110}
            tickLine={false}
            axisLine={false}
            tick={{ fill: "var(--foreground)", fontSize: 12 }}
          />
          <Tooltip
            cursor={{ fill: "var(--muted)", opacity: 0.6 }}
            content={({ payload }) => {
              const p = payload?.[0]?.payload as (TagTotal & { value: number }) | undefined;
              return p ? (
                <TooltipBox
                  title={`#${p.name}`}
                  rows={[{ label: "Despesas", value: p.value, color: "var(--series-expense)" }]}
                />
              ) : null;
            }}
          />
          <Bar
            dataKey="value"
            fill="var(--series-expense)"
            radius={[0, 4, 4, 0]}
            maxBarSize={22}
            isAnimationActive={false}
            className="cursor-pointer"
            onClick={(d) => onSelect(d.payload as TagTotal)}
          />
        </BarChart>
      </ResponsiveContainer>
    </div>
  );
}

/** Evolucao mensal: barras agrupadas receitas x despesas num unico eixo. */
export function MonthlyBars({
  data,
  onSelect,
}: {
  data: MonthlyTotal[];
  onSelect: (month: string) => void;
}) {
  const { hidden } = usePrivacy();
  const chartData = data.map((d) => ({
    month: d.month,
    label: formatMonth(d.month),
    income: toNumber(d.income),
    expenses: toNumber(d.expenses),
  }));
  return (
    <div className="h-72">
      <ResponsiveContainer width="100%" height="100%">
        <BarChart
          data={chartData}
          margin={{ top: 8, right: 8, left: 0, bottom: 0 }}
          barGap={2}
          barCategoryGap="24%"
          onClick={(state) => {
            const label = state?.activeLabel;
            const row = chartData.find((d) => d.label === label);
            if (row) onSelect(row.month);
          }}
        >
          <CartesianGrid vertical={false} stroke="var(--border)" />
          <XAxis
            dataKey="label"
            tickLine={false}
            axisLine={false}
            tick={{ fill: "var(--muted-foreground)", fontSize: 12 }}
          />
          <YAxis
            width={56}
            tickLine={false}
            axisLine={false}
            tick={{ fill: "var(--muted-foreground)", fontSize: 12 }}
            tickFormatter={(v: number) => (hidden ? "•••" : compact.format(v))}
          />
          <Tooltip
            cursor={{ fill: "var(--muted)", opacity: 0.6 }}
            content={({ payload, label }) =>
              payload?.length ? (
                <TooltipBox
                  title={String(label)}
                  rows={[
                    {
                      label: "Receitas",
                      value: Number(payload.find((p) => p.dataKey === "income")?.value ?? 0),
                      color: "var(--series-income)",
                    },
                    {
                      label: "Despesas",
                      value: Number(payload.find((p) => p.dataKey === "expenses")?.value ?? 0),
                      color: "var(--series-expense)",
                    },
                  ]}
                />
              ) : null
            }
          />
          <Legend
            verticalAlign="top"
            align="right"
            iconType="square"
            iconSize={10}
            wrapperStyle={{ fontSize: 12, paddingBottom: 8, color: "var(--foreground)" }}
            formatter={(value) => <span className="text-foreground">{value}</span>}
          />
          <Bar
            name="Receitas"
            dataKey="income"
            fill="var(--series-income)"
            radius={[4, 4, 0, 0]}
            maxBarSize={28}
            isAnimationActive={false}
            className="cursor-pointer"
          />
          <Bar
            name="Despesas"
            dataKey="expenses"
            fill="var(--series-expense)"
            radius={[4, 4, 0, 0]}
            maxBarSize={28}
            isAnimationActive={false}
            className="cursor-pointer"
          />
        </BarChart>
      </ResponsiveContainer>
    </div>
  );
}
