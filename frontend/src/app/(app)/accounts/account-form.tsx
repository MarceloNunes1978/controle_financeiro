"use client";

import { zodResolver } from "@hookform/resolvers/zod";
import { useForm, useWatch } from "react-hook-form";
import { z } from "zod";
import { FormField } from "@/components/form-field";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { NativeSelect } from "@/components/ui/native-select";
import { BANK_LABEL, type Account, type AccountInput, type Bank } from "@/lib/api/types";

const day = z
  .string()
  .trim()
  .refine((v) => v === "" || (/^\d+$/.test(v) && Number(v) >= 1 && Number(v) <= 31), {
    message: "Dia entre 1 e 31",
  });

const schema = z
  .object({
    kind: z.enum(["bank", "card"]),
    bank: z.enum(["NUBANK", "ITAU"]),
    parentAccountId: z.string(),
    nickname: z.string().trim().min(1, "Informe um apelido").max(80),
    branch: z.string().trim().max(10),
    accountNumber: z.string().trim().max(20),
    cardLastDigits: z
      .string()
      .trim()
      .refine((v) => v === "" || /^\d{4}$/.test(v), { message: "4 dígitos" }),
    closingDay: day,
    dueDay: day,
  })
  .superRefine((v, ctx) => {
    if (v.kind !== "card") return;
    if (!v.closingDay)
      ctx.addIssue({ code: "custom", path: ["closingDay"], message: "Obrigatório" });
    if (!v.dueDay) ctx.addIssue({ code: "custom", path: ["dueDay"], message: "Obrigatório" });
  });

type FormValues = z.infer<typeof schema>;

function toNullable(v: string): string | null {
  return v.trim() === "" ? null : v.trim();
}

/**
 * Cadastro de conta do banco (conta corrente) ou de cartão de crédito. O cartão é vinculado a uma
 * conta do banco e herda o banco dela; cartões antigos sem vínculo continuam editáveis.
 */
export function AccountForm({
  kind,
  account,
  bankAccounts,
  defaultParentId,
  submitting,
  onSubmit,
  onCancel,
}: {
  kind: "bank" | "card";
  account?: Account;
  /** Contas correntes que podem receber o cartão. */
  bankAccounts: Account[];
  defaultParentId?: string;
  submitting: boolean;
  onSubmit: (input: AccountInput) => void;
  onCancel: () => void;
}) {
  const {
    register,
    handleSubmit,
    control,
    formState: { errors },
  } = useForm<FormValues>({
    resolver: zodResolver(schema),
    defaultValues: {
      kind,
      bank: account?.bank ?? "ITAU",
      parentAccountId: account?.parentAccountId ?? defaultParentId ?? "",
      nickname: account?.nickname ?? "",
      branch: account?.branch ?? "",
      accountNumber: account?.accountNumber ?? "",
      cardLastDigits: account?.cardLastDigits ?? "",
      closingDay: account?.closingDay?.toString() ?? "",
      dueDay: account?.dueDay?.toString() ?? "",
    },
  });
  const isCard = kind === "card";
  const parentId = useWatch({ control, name: "parentAccountId" });
  const parent = bankAccounts.find((a) => a.id === parentId);

  const submit = handleSubmit((v) => {
    onSubmit({
      type: isCard ? "CREDIT_CARD" : "CHECKING",
      bank: (parent?.bank ?? v.bank) as Bank,
      nickname: v.nickname,
      branch: isCard ? null : toNullable(v.branch),
      accountNumber: isCard ? null : toNullable(v.accountNumber),
      cardLastDigits: isCard ? toNullable(v.cardLastDigits) : null,
      closingDay: isCard && v.closingDay ? Number(v.closingDay) : null,
      dueDay: isCard && v.dueDay ? Number(v.dueDay) : null,
      active: account?.active ?? true,
      parentAccountId: isCard ? (parent?.id ?? null) : null,
    });
  });

  return (
    <form onSubmit={submit} className="grid gap-4 sm:grid-cols-2" noValidate>
      {isCard ? (
        <FormField
          label="Conta do banco"
          hint={parent ? `Banco: ${BANK_LABEL[parent.bank]}` : "O cartão usa o banco da conta"}
          error={errors.parentAccountId?.message}
        >
          {(a11y) => (
            <NativeSelect {...a11y} {...register("parentAccountId")}>
              {account && !account.parentAccountId && <option value="">Sem vínculo</option>}
              {bankAccounts.map((a) => (
                <option key={a.id} value={a.id}>
                  {a.nickname} ({BANK_LABEL[a.bank]})
                </option>
              ))}
            </NativeSelect>
          )}
        </FormField>
      ) : null}
      {!isCard || !parent ? (
        <FormField label="Banco" error={errors.bank?.message}>
          {(a11y) => (
            <NativeSelect {...a11y} {...register("bank")}>
              {Object.entries(BANK_LABEL).map(([value, label]) => (
                <option key={value} value={value}>
                  {label}
                </option>
              ))}
            </NativeSelect>
          )}
        </FormField>
      ) : null}
      <FormField
        label="Apelido"
        error={errors.nickname?.message}
        hint={
          isCard
            ? "Como o cartão aparece no app, ex.: “Itaú Personnalité”"
            : "Como a conta aparece no app, ex.: “Itaú conta corrente”"
        }
        className="sm:col-span-2"
      >
        {(a11y) => <Input {...a11y} {...register("nickname")} />}
      </FormField>

      {isCard ? (
        <>
          <FormField label="Final do cartão" error={errors.cardLastDigits?.message}>
            {(a11y) => (
              <Input inputMode="numeric" maxLength={4} {...a11y} {...register("cardLastDigits")} />
            )}
          </FormField>
          <div className="grid grid-cols-2 gap-4">
            <FormField label="Fechamento (dia)" error={errors.closingDay?.message}>
              {(a11y) => (
                <Input inputMode="numeric" maxLength={2} {...a11y} {...register("closingDay")} />
              )}
            </FormField>
            <FormField label="Vencimento (dia)" error={errors.dueDay?.message}>
              {(a11y) => (
                <Input inputMode="numeric" maxLength={2} {...a11y} {...register("dueDay")} />
              )}
            </FormField>
          </div>
        </>
      ) : (
        <>
          <FormField label="Agência" error={errors.branch?.message}>
            {(a11y) => <Input inputMode="numeric" {...a11y} {...register("branch")} />}
          </FormField>
          <FormField label="Número da conta" error={errors.accountNumber?.message}>
            {(a11y) => <Input {...a11y} {...register("accountNumber")} />}
          </FormField>
        </>
      )}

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
