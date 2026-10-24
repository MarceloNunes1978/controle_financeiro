"use client";

import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { toast } from "sonner";
import { ApiError } from "@/lib/api/client";
import {
  accountsApi,
  categoriesApi,
  tagsApi,
  transactionsApi,
  type TransactionQuery,
} from "@/lib/api/resources";

export const queryKeys = {
  accounts: ["accounts"] as const,
  categories: ["categories"] as const,
  tags: ["tags"] as const,
  transactions: (query?: TransactionQuery) =>
    query ? (["transactions", query] as const) : (["transactions"] as const),
  dashboard: ["dashboard"] as const,
  budgets: ["budgets"] as const,
  rules: ["rules"] as const,
  imports: ["imports"] as const,
  adminUsers: ["admin-users"] as const,
};

export function useAccounts() {
  return useQuery({ queryKey: queryKeys.accounts, queryFn: accountsApi.list });
}

export function useCategories() {
  return useQuery({ queryKey: queryKeys.categories, queryFn: categoriesApi.list });
}

export function useTags() {
  return useQuery({ queryKey: queryKeys.tags, queryFn: tagsApi.list });
}

export function useTransactions(query: TransactionQuery) {
  return useQuery({
    queryKey: queryKeys.transactions(query),
    queryFn: () => transactionsApi.search(query),
    placeholderData: (prev) => prev,
  });
}

export function errorMessage(error: unknown, fallback = "Não foi possível concluir a operação.") {
  return error instanceof ApiError ? error.message : fallback;
}

/**
 * Mutacao com toast de sucesso/erro e invalidacao das consultas afetadas. Alteracoes em
 * transacoes tambem invalidam dashboard e orcamentos.
 */
export function useApiMutation<TVars, TResult>(
  fn: (vars: TVars) => Promise<TResult>,
  options: {
    invalidate: readonly (readonly unknown[])[];
    success?: string | ((result: TResult) => string);
    onSuccess?: (result: TResult) => void;
  },
) {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: fn,
    onSuccess: (result) => {
      options.invalidate.forEach((key) => queryClient.invalidateQueries({ queryKey: key }));
      if (options.success) {
        toast.success(
          typeof options.success === "function" ? options.success(result) : options.success,
        );
      }
      options.onSuccess?.(result);
    },
    onError: (error) => toast.error(errorMessage(error)),
  });
}
