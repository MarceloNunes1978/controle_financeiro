/**
 * Tipos da API, espelhando os DTOs do backend (ver Swagger em /swagger-ui.html).
 * Valores monetarios trafegam como string decimal ("1234.56") para nao perder precisao.
 */

export type Uuid = string;
/** Data ISO sem horario: "yyyy-MM-dd". */
export type IsoDate = string;
/** Decimal serializado como string, ex.: "-123.45". */
export type Decimal = string;

export type UserRole = "USER" | "ADMIN";
/** Cadastros novos ficam PENDING ate um administrador aprovar. */
export type UserStatus = "PENDING" | "APPROVED" | "REJECTED";

export interface User {
  id: Uuid;
  name: string;
  email: string;
  role: UserRole;
}

export interface RegisterResult {
  status: UserStatus;
}

export interface AdminUser {
  id: Uuid;
  name: string;
  email: string;
  role: UserRole;
  status: UserStatus;
  /** Instante ISO (UTC). */
  createdAt: string;
  reviewedAt: string | null;
}

export interface AuthResponse {
  accessToken: string;
  expiresIn: number;
  user: User;
}

export interface Page<T> {
  content: T[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
}

// ---------------------------------------------------------------- Contas
export type AccountType = "CHECKING" | "CREDIT_CARD";
export type Bank = "NUBANK" | "ITAU";

export const ACCOUNT_TYPE_LABEL: Record<AccountType, string> = {
  CHECKING: "Conta corrente",
  CREDIT_CARD: "Cartão de crédito",
};

export const BANK_LABEL: Record<Bank, string> = {
  NUBANK: "Nubank",
  ITAU: "Itaú",
};

export interface Account {
  id: Uuid;
  type: AccountType;
  bank: Bank;
  nickname: string;
  branch: string | null;
  accountNumber: string | null;
  cardLastDigits: string | null;
  closingDay: number | null;
  dueDay: number | null;
  active: boolean;
  /** Conta corrente do banco que emitiu o cartão. */
  parentAccountId: Uuid | null;
}

export interface AccountInput {
  type: AccountType;
  bank: Bank;
  nickname: string;
  branch?: string | null;
  accountNumber?: string | null;
  cardLastDigits?: string | null;
  closingDay?: number | null;
  dueDay?: number | null;
  active?: boolean;
  parentAccountId?: Uuid | null;
}

// ---------------------------------------------------------------- Classificacao
export type CategoryType = "EXPENSE" | "INCOME";

export const CATEGORY_TYPE_LABEL: Record<CategoryType, string> = {
  EXPENSE: "Despesa",
  INCOME: "Receita",
};

export interface Category {
  id: Uuid;
  name: string;
  type: CategoryType;
  parentId: Uuid | null;
  color: string;
  icon: string;
}

export interface CategoryInput {
  name: string;
  type: CategoryType;
  parentId?: Uuid | null;
  color?: string;
  icon?: string;
}

export interface Tag {
  id: Uuid;
  name: string;
  color: string;
}

export interface TagInput {
  name: string;
  color?: string;
}

// ---------------------------------------------------------------- Transacoes
export type TransactionKind = "EXPENSE" | "INCOME" | "INTERNAL_TRANSFER";
export type TransactionSource = "IMPORT" | "MANUAL";

export const KIND_LABEL: Record<TransactionKind, string> = {
  EXPENSE: "Despesa",
  INCOME: "Receita",
  INTERNAL_TRANSFER: "Transferência interna",
};

export interface Transaction {
  id: Uuid;
  accountId: Uuid;
  accountNickname: string;
  accountBank: Bank;
  transactionDate: IsoDate;
  competenceDate: IsoDate;
  description: string;
  originalDescription: string | null;
  amount: Decimal;
  kind: TransactionKind;
  category: Category | null;
  tags: Tag[];
  installmentNumber: number | null;
  installmentTotal: number | null;
  source: TransactionSource;
  notes: string | null;
  transferPairId: Uuid | null;
}

export interface TransactionFilters {
  search?: string;
  accountIds?: Uuid[];
  categoryIds?: Uuid[];
  uncategorized?: boolean;
  tagIds?: Uuid[];
  kinds?: TransactionKind[];
  from?: IsoDate;
  to?: IsoDate;
  minAmount?: string;
  maxAmount?: string;
}

export interface CreateTransactionInput {
  accountId: Uuid;
  transactionDate: IsoDate;
  description: string;
  amount: Decimal;
  kind?: TransactionKind;
  categoryId?: Uuid | null;
  tagIds?: Uuid[];
  notes?: string | null;
}

export interface UpdateTransactionInput {
  accountId?: Uuid;
  transactionDate?: IsoDate;
  competenceDate?: IsoDate;
  description: string;
  amount?: Decimal;
  kind: TransactionKind;
  categoryId?: Uuid | null;
  tagIds?: Uuid[];
  notes?: string | null;
}

export interface BatchUpdateInput {
  ids: Uuid[];
  categoryId?: Uuid | null;
  clearCategory?: boolean;
  kind?: TransactionKind;
  addTagIds?: Uuid[];
  removeTagIds?: Uuid[];
}

// ---------------------------------------------------------------- Regras
export type RuleMatchType = "CONTAINS" | "REGEX";

export interface ClassificationRule {
  id: Uuid;
  pattern: string;
  matchType: RuleMatchType;
  accountId: Uuid | null;
  priority: number;
  categoryId: Uuid | null;
  tagIds: Uuid[];
  markAsTransfer: boolean;
  active: boolean;
}

export interface RuleInput {
  pattern: string;
  matchType: RuleMatchType;
  accountId?: Uuid | null;
  priority?: number;
  categoryId?: Uuid | null;
  tagIds?: Uuid[];
  markAsTransfer?: boolean;
  active?: boolean;
}

export interface ReapplyResult {
  evaluated: number;
  updated: number;
}

// ---------------------------------------------------------------- Importacao
export type StatementFormat = "OFX" | "CSV" | "XLS" | "XLSX";
export type ImportStatus = "PREVIEW" | "CONFIRMED" | "CANCELLED";

export interface ImportItem {
  id: Uuid;
  lineNumber: number;
  transactionDate: IsoDate | null;
  competenceDate: IsoDate | null;
  description: string | null;
  originalDescription: string | null;
  amount: Decimal | null;
  kind: TransactionKind | null;
  categoryId: Uuid | null;
  tagIds: Uuid[];
  installmentNumber: number | null;
  installmentTotal: number | null;
  duplicate: boolean;
  errorMessage: string | null;
}

export interface ImportPreview {
  id: Uuid;
  accountId: Uuid;
  accountNickname: string;
  fileName: string;
  format: StatementFormat;
  status: ImportStatus;
  invoiceDueDate: IsoDate | null;
  summary: { total: number; toImport: number; duplicates: number; errors: number };
  items: ImportItem[];
}

export interface ImportItemOverride {
  id: Uuid;
  categoryId: Uuid | null;
  kind: TransactionKind;
  tagIds: Uuid[];
  skip: boolean;
}

export interface ConfirmImportResult {
  id: Uuid;
  imported: number;
  duplicates: number;
  errors: number;
  skipped: number;
  transfersPaired: number;
}

export interface ImportHistoryItem {
  id: Uuid;
  accountId: Uuid;
  accountNickname: string | null;
  fileName: string;
  format: StatementFormat;
  status: ImportStatus;
  invoiceDueDate: IsoDate | null;
  importedCount: number;
  duplicateCount: number;
  errorCount: number;
  createdAt: string;
}

// ---------------------------------------------------------------- Orcamentos e alertas
export type BudgetStatus = "OK" | "WARNING" | "EXCEEDED";

export interface BudgetProgress {
  id: Uuid;
  categoryId: Uuid | null;
  name: string;
  color: string;
  icon: string;
  amount: Decimal;
  spent: Decimal;
  remaining: Decimal;
  percent: Decimal;
  status: BudgetStatus;
  active: boolean;
}

export interface BudgetInput {
  categoryId: Uuid | null;
  amount: Decimal;
  active?: boolean;
}

export interface Settings {
  alertsEnabled: boolean;
  alertEmail: string | null;
  alertThresholds: number[];
}

// ---------------------------------------------------------------- Dashboard
export interface CategoryTotal {
  id: Uuid | null;
  name: string;
  color: string;
  icon: string;
  total: Decimal;
  percent: Decimal;
}

export interface TagTotal {
  id: Uuid;
  name: string;
  color: string;
  total: Decimal;
}

export interface MonthlyTotal {
  month: string;
  income: Decimal;
  expenses: Decimal;
}

export interface TopExpense {
  id: Uuid;
  description: string;
  transactionDate: IsoDate;
  amount: Decimal;
  accountNickname: string;
  categoryId: Uuid | null;
  categoryName: string | null;
  categoryColor: string | null;
  categoryIcon: string | null;
}

export interface CardInvoice {
  accountId: Uuid;
  nickname: string;
  bank: Bank;
  dueDate: IsoDate;
  amount: Decimal;
}

export interface Dashboard {
  period: { from: IsoDate; to: IsoDate };
  summary: { income: Decimal; expenses: Decimal; balance: Decimal; cardInvoicesTotal: Decimal };
  expensesByCategory: CategoryTotal[];
  incomeByCategory: CategoryTotal[];
  expensesByTag: TagTotal[];
  monthly: MonthlyTotal[];
  topExpenses: TopExpense[];
  cardInvoices: CardInvoice[];
  budgets: BudgetProgress[];
}
