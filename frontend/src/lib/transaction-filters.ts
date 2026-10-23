import type { TransactionFilters, TransactionKind } from "./api/types";

const LIST_KEYS = ["accountIds", "categoryIds", "tagIds", "kinds"] as const;
const SCALAR_KEYS = ["search", "from", "to", "minAmount", "maxAmount"] as const;

export interface TransactionListState extends TransactionFilters {
  page: number;
  sort: string;
}

export const DEFAULT_SORT = "competenceDate,desc";

/** Le filtros da URL (permite links diretos a partir dos graficos do dashboard). */
export function parseTransactionParams(params: URLSearchParams): TransactionListState {
  const state: TransactionListState = {
    page: Math.max(0, Number(params.get("page") ?? 0) || 0),
    sort: params.get("sort") ?? DEFAULT_SORT,
  };
  for (const key of SCALAR_KEYS) {
    const v = params.get(key);
    if (v) state[key] = v;
  }
  for (const key of LIST_KEYS) {
    const values = params.getAll(key).filter(Boolean);
    if (values.length) {
      if (key === "kinds") state.kinds = values as TransactionKind[];
      else state[key] = values;
    }
  }
  if (params.get("uncategorized") === "true") state.uncategorized = true;
  return state;
}

export function toTransactionParams(state: Partial<TransactionListState>): URLSearchParams {
  const params = new URLSearchParams();
  for (const key of SCALAR_KEYS) {
    const v = state[key];
    if (v) params.set(key, v);
  }
  for (const key of LIST_KEYS) {
    state[key]?.forEach((v) => params.append(key, v));
  }
  if (state.uncategorized) params.set("uncategorized", "true");
  if (state.page) params.set("page", String(state.page));
  if (state.sort && state.sort !== DEFAULT_SORT) params.set("sort", state.sort);
  return params;
}

export function activeFilterCount(state: TransactionFilters): number {
  return (
    LIST_KEYS.filter((k) => state[k]?.length).length +
    (["minAmount", "maxAmount"] as const).filter((k) => state[k]).length +
    (state.uncategorized ? 1 : 0)
  );
}
