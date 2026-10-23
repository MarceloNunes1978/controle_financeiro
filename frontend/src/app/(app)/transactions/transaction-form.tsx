"use client";

import { zodResolver } from "@hookform/resolvers/zod";
import { Controller, useForm, useWatch } from "react-hook-form";
import { z } from "zod";
import { CategorySelect } from "@/components/category-select";
import { FormField } from "@/components/form-field";
import { TagPicker } from "@/components/tag-picker";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { NativeSelect } from "@/components/ui/native-select";
import { Textarea } from "@/components/ui/textarea";
import type {
  Account,
  Category,
  CreateTransactionInput,
  Tag,
  Transaction,
  TransactionKind,
  UpdateTransactionInput,
} from "@/lib/api/types";
import { formatCurrency, formatDate, parseMoneyInput, todayIso } from "@/lib/format";

// O usuario digita o valor sempre positivo e escolhe a direcao (entrada/saida).
const schema = z.object({
  accountId: z.string().min(1, "Selecione a conta"),
  transactionDate: z.string().min(1, "Informe a data"),
  competenceDate: z.string(),
  description: z.string().trim().min(1, "Informe a descrição").max(255),
  amount: z.string().refine((v) => {
    const parsed = parseMoneyInput(v);
    return parsed !== null && Number(parsed) > 0;
  }, "Informe um valor maior que zero"),
  direction: z.enum(["out", "in"]),
  kind: z.enum(["EXPENSE", "INCOME", "INTERNAL_TRANSFER"]),
  categoryId: z.string().nullable(),
  tagIds: z.array(z.string()),
  notes: z.string().max(500),
});
type FormValues = z.infer<typeof schema>;

function absAmount(amount: string): string {
  return Math.abs(Number(amount)).toFixed(2).replace(".", ",");
}

export function TransactionForm({
  transaction,
  accounts,
  categories,
  tags,
  submitting,
  onCreate,
  onUpdate,
  onCancel,
}: {
  transaction?: Transaction;
  accounts: Account[];
  categories: Category[];
  tags: Tag[];
  submitting: boolean;
  onCreate: (input: CreateTransactionInput) => void;
  onUpdate: (id: string, input: UpdateTransactionInput) => void;
  onCancel: () => void;
}) {
  const imported = transaction?.source === "IMPORT";
  const {
    register,
    handleSubmit,
    control,
    setValue,
    formState: { errors },
  } = useForm<FormValues>({
    resolver: zodResolver(schema),
    defaultValues: {
      accountId: transaction?.accountId ?? accounts.find((a) => a.active)?.id ?? "",
      transactionDate: transaction?.transactionDate ?? todayIso(),
      competenceDate: transaction?.competenceDate ?? "",
      description: transaction?.description ?? "",
      amount: transaction ? absAmount(transaction.amount) : "",
      direction: transaction && Number(transaction.amount) > 0 ? "in" : "out",
      kind: transaction?.kind ?? "EXPENSE",
      categoryId: transaction?.category?.id ?? null,
      tagIds: transaction?.tags.map((t) => t.id) ?? [],
      notes: transaction?.notes ?? "",
    },
  });
  const kind = useWatch({ control, name: "kind" });

  const submit = handleSubmit((v) => {
    const abs = parseMoneyInput(v.amount) ?? "0";
    const signed = v.direction === "out" ? `-${abs}` : abs;
    const common = {
      description: v.description,
      kind: v.kind as TransactionKind,
      categoryId: v.kind === "INTERNAL_TRANSFER" ? null : v.categoryId,
      tagIds: v.tagIds,
      notes: v.notes || null,
    };
    if (transaction) {
      onUpdate(transaction.id, {
        ...common,
        ...(imported
          ? {}
          : { accountId: v.accountId, transactionDate: v.transactionDate, amount: signed }),
        competenceDate: v.competenceDate || undefined,
      });
    } else {
      onCreate({
        ...common,
        accountId: v.accountId,
        transactionDate: v.transactionDate,
        amount: signed,
      });
    }
  });

  return (
    <form onSubmit={submit} className="grid gap-4 sm:grid-cols-2" noValidate>
      {imported && (
        <p className="rounded-xl bg-muted p-3 text-sm text-muted-foreground sm:col-span-2">
          Importada de extrato: {transaction?.accountNickname},{" "}
          {formatDate(transaction?.transactionDate)},{" "}
          {formatCurrency(transaction?.amount, { signed: true })}. Conta, data e valor seguem o
          banco.
          {transaction?.originalDescription &&
            transaction.originalDescription !== transaction.description && (
              <span className="mt-1 block">
                Descrição original: “{transaction.originalDescription}”
              </span>
            )}
        </p>
      )}

      <FormField label="Tipo" className="sm:col-span-2">
        {(a11y) => (
          <NativeSelect
            {...a11y}
            {...register("kind", {
              onChange: (e: React.ChangeEvent<HTMLSelectElement>) => {
                const next = e.target.value as TransactionKind;
                if (next === "EXPENSE") setValue("direction", "out");
                if (next === "INCOME") setValue("direction", "in");
              },
            })}
          >
            <option value="EXPENSE">Despesa</option>
            <option value="INCOME">Receita</option>
            <option value="INTERNAL_TRANSFER">
              Transferência interna (não entra nos relatórios)
            </option>
          </NativeSelect>
        )}
      </FormField>

      {!imported && (
        <>
          <FormField label="Conta" error={errors.accountId?.message}>
            {(a11y) => (
              <NativeSelect {...a11y} {...register("accountId")}>
                <option value="" disabled>
                  Selecione
                </option>
                {accounts.map((a) => (
                  <option key={a.id} value={a.id}>
                    {a.nickname}
                  </option>
                ))}
              </NativeSelect>
            )}
          </FormField>
          <FormField label="Data" error={errors.transactionDate?.message}>
            {(a11y) => <Input type="date" {...a11y} {...register("transactionDate")} />}
          </FormField>
          <FormField label="Valor (R$)" error={errors.amount?.message}>
            {(a11y) => (
              <Input inputMode="decimal" placeholder="0,00" {...a11y} {...register("amount")} />
            )}
          </FormField>
          {kind === "INTERNAL_TRANSFER" ? (
            <FormField label="Direção">
              {(a11y) => (
                <NativeSelect {...a11y} {...register("direction")}>
                  <option value="out">Saída desta conta</option>
                  <option value="in">Entrada nesta conta</option>
                </NativeSelect>
              )}
            </FormField>
          ) : (
            <div className="hidden sm:block" />
          )}
        </>
      )}

      <FormField label="Descrição" error={errors.description?.message} className="sm:col-span-2">
        {(a11y) => <Input {...a11y} {...register("description")} />}
      </FormField>

      {kind !== "INTERNAL_TRANSFER" && (
        <FormField label="Categoria">
          {(a11y) => (
            <Controller
              control={control}
              name="categoryId"
              render={({ field }) => (
                <CategorySelect
                  {...a11y}
                  categories={categories}
                  value={field.value}
                  onValueChange={field.onChange}
                  type={kind === "INCOME" ? "INCOME" : kind === "EXPENSE" ? "EXPENSE" : undefined}
                />
              )}
            />
          )}
        </FormField>
      )}
      <FormField label="Tags">
        {({ id }) => (
          <Controller
            control={control}
            name="tagIds"
            render={({ field }) => (
              <TagPicker id={id} tags={tags} value={field.value} onChange={field.onChange} />
            )}
          />
        )}
      </FormField>

      {transaction && (
        <FormField
          label="Competência"
          hint="Mês em que entra nos relatórios (para cartões, o vencimento da fatura)."
        >
          {(a11y) => <Input type="date" {...a11y} {...register("competenceDate")} />}
        </FormField>
      )}

      <FormField label="Observações" className="sm:col-span-2">
        {(a11y) => <Textarea rows={2} {...a11y} {...register("notes")} />}
      </FormField>

      <div className="flex flex-col-reverse gap-2 pt-2 sm:col-span-2 sm:flex-row sm:justify-end">
        <Button type="button" variant="outline" onClick={onCancel}>
          Cancelar
        </Button>
        <Button type="submit" disabled={submitting}>
          {submitting ? "Salvando…" : "Salvar"}
        </Button>
      </div>
    </form>
  );
}
