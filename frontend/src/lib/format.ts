import type { Decimal, IsoDate } from "./api/types";

const currency = new Intl.NumberFormat("pt-BR", { style: "currency", currency: "BRL" });
const percent = new Intl.NumberFormat("pt-BR", { maximumFractionDigits: 0 });
const monthYear = new Intl.DateTimeFormat("pt-BR", {
  month: "short",
  year: "2-digit",
  timeZone: "UTC",
});

export function toNumber(value: Decimal | number | null | undefined): number {
  if (value === null || value === undefined || value === "") return 0;
  return typeof value === "number" ? value : Number(value);
}

/**
 * Formata em R$. Com {@code signed}, valores positivos recebem "+" e negativos "−" explicito,
 * como nos extratos bancarios.
 */
export function formatCurrency(
  value: Decimal | number | null | undefined,
  options: { signed?: boolean } = {},
): string {
  const n = toNumber(value);
  const abs = currency.format(Math.abs(n));
  if (!options.signed) return n < 0 ? `-${abs}` : abs;
  if (n > 0) return `+${abs}`;
  if (n < 0) return `-${abs}`;
  return abs;
}

/** "2026-03-07" -> "07/03/2026" sem conversao de fuso horario. */
export function formatDate(iso: IsoDate | null | undefined): string {
  if (!iso) return "";
  const [y, m, d] = iso.slice(0, 10).split("-");
  return `${d}/${m}/${y}`;
}

/** "2026-03" ou "2026-03-01" -> "mar. 26" */
export function formatMonth(iso: string): string {
  const [y, m] = iso.split("-");
  return monthYear.format(new Date(Date.UTC(Number(y), Number(m) - 1, 1)));
}

export function formatPercent(value: number): string {
  return `${percent.format(value)}%`;
}

/** Converte "1.234,56" ou "1234.56" para string decimal da API ("1234.56"). */
export function parseMoneyInput(input: string): Decimal | null {
  const cleaned = input.replace(/[R$\s]/g, "");
  if (!cleaned) return null;
  const normalized = cleaned.includes(",") ? cleaned.replace(/\./g, "").replace(",", ".") : cleaned;
  const n = Number(normalized);
  return Number.isFinite(n) ? n.toFixed(2) : null;
}

/** Data local de hoje em ISO (yyyy-MM-dd). */
export function todayIso(): IsoDate {
  const now = new Date();
  const tz = now.getTimezoneOffset() * 60_000;
  return new Date(now.getTime() - tz).toISOString().slice(0, 10);
}
