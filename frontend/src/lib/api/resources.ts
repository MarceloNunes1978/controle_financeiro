import { api, download } from "./client";
import type {
  Account,
  AdminUser,
  AccountInput,
  BatchUpdateInput,
  BudgetInput,
  BudgetProgress,
  Category,
  ClassificationRule,
  CategoryInput,
  ConfirmImportResult,
  CreateTransactionInput,
  Dashboard,
  ImportHistoryItem,
  ImportItemOverride,
  ImportPreview,
  Page,
  ReapplyResult,
  RuleInput,
  RuleMatchType,
  Settings,
  Tag,
  TagInput,
  Transaction,
  TransactionFilters,
  UpdateTransactionInput,
  UserStatus,
  Uuid,
} from "./types";

export const accountsApi = {
  list: () => api<Account[]>("/accounts"),
  create: (input: AccountInput) => api<Account>("/accounts", { method: "POST", body: input }),
  update: (id: Uuid, input: AccountInput) =>
    api<Account>(`/accounts/${id}`, { method: "PUT", body: input }),
  remove: (id: Uuid) => api<void>(`/accounts/${id}`, { method: "DELETE" }),
};

export const categoriesApi = {
  list: () => api<Category[]>("/categories"),
  create: (input: CategoryInput) => api<Category>("/categories", { method: "POST", body: input }),
  update: (id: Uuid, input: CategoryInput) =>
    api<Category>(`/categories/${id}`, { method: "PUT", body: input }),
  remove: (id: Uuid) => api<void>(`/categories/${id}`, { method: "DELETE" }),
};

export const tagsApi = {
  list: () => api<Tag[]>("/tags"),
  create: (input: TagInput) => api<Tag>("/tags", { method: "POST", body: input }),
  update: (id: Uuid, input: TagInput) => api<Tag>(`/tags/${id}`, { method: "PUT", body: input }),
  remove: (id: Uuid) => api<void>(`/tags/${id}`, { method: "DELETE" }),
};

export interface TransactionQuery extends TransactionFilters {
  page?: number;
  size?: number;
  sort?: string;
}

export const transactionsApi = {
  search: (query: TransactionQuery) =>
    api<Page<Transaction>>("/transactions", { query: { ...query } }),
  create: (input: CreateTransactionInput) =>
    api<Transaction>("/transactions", { method: "POST", body: input }),
  update: (id: Uuid, input: UpdateTransactionInput) =>
    api<Transaction>(`/transactions/${id}`, { method: "PUT", body: input }),
  batch: (input: BatchUpdateInput) =>
    api<{ updated: number }>("/transactions/batch", { method: "PATCH", body: input }),
  remove: (id: Uuid) => api<void>(`/transactions/${id}`, { method: "DELETE" }),
  exportCsv: (filters: TransactionFilters) => download("/transactions/export", { ...filters }),
};

export const rulesApi = {
  list: () => api<ClassificationRule[]>("/rules"),
  create: (input: RuleInput) => api<ClassificationRule>("/rules", { method: "POST", body: input }),
  update: (id: Uuid, input: RuleInput) =>
    api<ClassificationRule>(`/rules/${id}`, { method: "PUT", body: input }),
  remove: (id: Uuid) => api<void>(`/rules/${id}`, { method: "DELETE" }),
  reapply: (options: { onlyUncategorized: boolean; ruleId?: Uuid }) =>
    api<ReapplyResult>("/rules/reapply", { method: "POST", body: options }),
  preview: (pattern: string, matchType: RuleMatchType) =>
    api<{ matches: number; samples: string[] }>("/rules/preview", {
      method: "POST",
      body: { pattern, matchType },
    }),
};

export const importsApi = {
  upload: (input: { accountId: Uuid; file: File; invoiceDueDate?: string }) => {
    const form = new FormData();
    form.append("accountId", input.accountId);
    form.append("file", input.file);
    if (input.invoiceDueDate) form.append("invoiceDueDate", input.invoiceDueDate);
    return api<ImportPreview>("/imports", { method: "POST", body: form });
  },
  history: () => api<ImportHistoryItem[]>("/imports"),
  confirm: (id: Uuid, input: { items: ImportItemOverride[]; invoiceDueDate?: string | null }) =>
    api<ConfirmImportResult>(`/imports/${id}/confirm`, { method: "POST", body: input }),
  cancel: (id: Uuid) => api<void>(`/imports/${id}`, { method: "DELETE" }),
};

export const budgetsApi = {
  list: (month?: string) => api<BudgetProgress[]>("/budgets", { query: { month } }),
  create: (input: BudgetInput) => api<BudgetProgress>("/budgets", { method: "POST", body: input }),
  update: (id: Uuid, input: BudgetInput) =>
    api<BudgetProgress>(`/budgets/${id}`, { method: "PUT", body: input }),
  remove: (id: Uuid) => api<void>(`/budgets/${id}`, { method: "DELETE" }),
};

export const settingsApi = {
  get: () => api<Settings>("/settings"),
  update: (input: Settings) => api<Settings>("/settings", { method: "PUT", body: input }),
  testEmail: () => api<void>("/settings/test-email", { method: "POST" }),
};

export const adminUsersApi = {
  list: (status?: UserStatus) => api<AdminUser[]>("/admin/users", { query: { status } }),
  approve: (id: Uuid) => api<AdminUser>(`/admin/users/${id}/approve`, { method: "POST" }),
  reject: (id: Uuid) => api<AdminUser>(`/admin/users/${id}/reject`, { method: "POST" }),
};

export const dashboardApi = {
  get: (query: { from: string; to: string; accountIds?: Uuid[] }) =>
    api<Dashboard>("/dashboard", { query: { ...query } }),
};
