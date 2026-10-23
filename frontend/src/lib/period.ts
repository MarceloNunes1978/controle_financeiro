import type { IsoDate } from "./api/types";

export type PeriodPreset = "current" | "3m" | "6m" | "12m" | "custom";

export const PERIOD_LABEL: Record<PeriodPreset, string> = {
  current: "Mês atual",
  "3m": "Últimos 3 meses",
  "6m": "Últimos 6 meses",
  "12m": "Últimos 12 meses",
  custom: "Personalizado",
};

export interface Period {
  preset: PeriodPreset;
  from: IsoDate;
  to: IsoDate;
}

function iso(d: Date): IsoDate {
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, "0")}-${String(d.getDate()).padStart(2, "0")}`;
}

/**
 * Intervalo de um preset. "Ultimos N meses" inclui o mes atual: em marco, 3 meses = jan..mar.
 * O fim e o ultimo dia do mes atual porque faturas de cartao vencem dentro do mes.
 */
export function rangeFor(preset: Exclude<PeriodPreset, "custom">, today = new Date()): Period {
  const months = { current: 1, "3m": 3, "6m": 6, "12m": 12 }[preset];
  const from = new Date(today.getFullYear(), today.getMonth() - (months - 1), 1);
  const to = new Date(today.getFullYear(), today.getMonth() + 1, 0);
  return { preset, from: iso(from), to: iso(to) };
}

export function parsePeriod(params: URLSearchParams, today = new Date()): Period {
  const preset = (params.get("period") as PeriodPreset | null) ?? "current";
  const from = params.get("from");
  const to = params.get("to");
  if (preset === "custom" && from && to) return { preset, from, to };
  if (preset !== "custom" && preset in PERIOD_LABEL) return rangeFor(preset, today);
  return rangeFor("current", today);
}
