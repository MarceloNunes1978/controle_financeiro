"use client";

import { zodResolver } from "@hookform/resolvers/zod";
import { useQuery } from "@tanstack/react-query";
import { Controller, useForm, useWatch } from "react-hook-form";
import { z } from "zod";
import { CategorySelect } from "@/components/category-select";
import { FormField } from "@/components/form-field";
import { TagPicker } from "@/components/tag-picker";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { NativeSelect } from "@/components/ui/native-select";
import { Switch } from "@/components/ui/switch";
import { useDebouncedValue } from "@/hooks/use-debounced-value";
import { rulesApi } from "@/lib/api/resources";
import type {
  Account,
  Category,
  ClassificationRule,
  RuleInput,
  RuleMatchType,
  Tag,
} from "@/lib/api/types";

const schema = z
  .object({
    pattern: z.string().trim().min(1, "Informe o texto").max(200),
    matchType: z.enum(["CONTAINS", "REGEX"]),
    accountId: z.string(),
    priority: z.string().regex(/^\d{1,5}$/, "Número de 1 a 10000"),
    categoryId: z.string().nullable(),
    tagIds: z.array(z.string()),
    markAsTransfer: z.boolean(),
    active: z.boolean(),
  })
  .refine((v) => v.markAsTransfer || v.categoryId || v.tagIds.length > 0, {
    path: ["categoryId"],
    message: "Defina uma categoria, tags ou marque como transferência",
  });
type FormValues = z.infer<typeof schema>;

function PatternPreview({ pattern, matchType }: { pattern: string; matchType: RuleMatchType }) {
  const debounced = useDebouncedValue(pattern.trim(), 400);
  const preview = useQuery({
    queryKey: ["rules", "preview", debounced, matchType],
    queryFn: () => rulesApi.preview(debounced, matchType),
    enabled: debounced.length > 1,
    retry: false,
  });
  if (debounced.length < 2) return null;
  if (preview.isError) {
    return <p className="text-xs text-destructive">{(preview.error as Error).message}</p>;
  }
  if (!preview.data) return <p className="text-xs text-muted-foreground">Verificando…</p>;
  return (
    <div className="rounded-lg bg-muted/60 p-2 text-xs" aria-live="polite">
      <p className="font-medium">{preview.data.matches} transações existentes correspondem</p>
      {preview.data.samples.length > 0 && (
        <ul className="mt-1 list-inside list-disc text-muted-foreground">
          {preview.data.samples.map((s) => (
            <li key={s} className="truncate">
              {s}
            </li>
          ))}
        </ul>
      )}
    </div>
  );
}

export function RuleForm({
  rule,
  accounts,
  categories,
  tags,
  submitting,
  onSubmit,
  onCancel,
}: {
  rule?: ClassificationRule;
  accounts: Account[];
  categories: Category[];
  tags: Tag[];
  submitting: boolean;
  onSubmit: (input: RuleInput) => void;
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
      pattern: rule?.pattern ?? "",
      matchType: rule?.matchType ?? "CONTAINS",
      accountId: rule?.accountId ?? "",
      priority: String(rule?.priority ?? 100),
      categoryId: rule?.categoryId ?? null,
      tagIds: rule?.tagIds ?? [],
      markAsTransfer: rule?.markAsTransfer ?? false,
      active: rule?.active ?? true,
    },
  });
  const [pattern, matchType, markAsTransfer] = useWatch({
    control,
    name: ["pattern", "matchType", "markAsTransfer"],
  });

  const submit = handleSubmit((v) =>
    onSubmit({
      pattern: v.pattern,
      matchType: v.matchType as RuleMatchType,
      accountId: v.accountId || null,
      priority: Number(v.priority),
      categoryId: v.markAsTransfer ? null : v.categoryId,
      tagIds: v.tagIds,
      markAsTransfer: v.markAsTransfer,
      active: v.active,
    }),
  );

  return (
    <form onSubmit={submit} className="grid gap-4 sm:grid-cols-2" noValidate>
      <FormField label="Se a descrição…" error={errors.pattern?.message} className="sm:col-span-2">
        {(a11y) => (
          <div className="flex flex-col gap-2 sm:flex-row">
            <NativeSelect
              className="sm:w-44"
              aria-label="Tipo de comparação"
              {...register("matchType")}
            >
              <option value="CONTAINS">contém</option>
              <option value="REGEX">casa com a regex</option>
            </NativeSelect>
            <Input
              className="flex-1"
              placeholder="ex.: UBER, IFOOD, SUA ACADEMIA"
              {...a11y}
              {...register("pattern")}
            />
          </div>
        )}
      </FormField>
      <div className="sm:col-span-2">
        <PatternPreview pattern={pattern} matchType={matchType as RuleMatchType} />
      </div>

      <div className="flex items-center justify-between gap-3 rounded-xl border p-3 sm:col-span-2">
        <div>
          <p className="text-sm font-medium">Marcar como transferência interna</p>
          <p className="text-xs text-muted-foreground">
            Ex.: pagamento de fatura, aplicação, Pix para conta própria. Fica fora dos relatórios.
          </p>
        </div>
        <Controller
          control={control}
          name="markAsTransfer"
          render={({ field }) => (
            <Switch
              aria-label="Marcar como transferência interna"
              checked={field.value}
              onCheckedChange={field.onChange}
            />
          )}
        />
      </div>

      {!markAsTransfer && (
        <FormField label="…então a categoria é" error={errors.categoryId?.message}>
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
                  placeholder="Não alterar"
                />
              )}
            />
          )}
        </FormField>
      )}
      <FormField label="…e as tags">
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
      <FormField label="Apenas na conta" hint="Opcional">
        {(a11y) => (
          <NativeSelect {...a11y} {...register("accountId")}>
            <option value="">Todas as contas</option>
            {accounts.map((a) => (
              <option key={a.id} value={a.id}>
                {a.nickname}
              </option>
            ))}
          </NativeSelect>
        )}
      </FormField>
      <FormField
        label="Prioridade"
        error={errors.priority?.message}
        hint="Menor número vence quando várias regras casam"
      >
        {(a11y) => <Input inputMode="numeric" {...a11y} {...register("priority")} />}
      </FormField>

      <label className="flex items-center gap-2 text-sm sm:col-span-2">
        <input type="checkbox" className="size-4 accent-primary" {...register("active")} />
        Regra ativa
      </label>

      <div className="flex flex-col-reverse gap-2 pt-2 sm:col-span-2 sm:flex-row sm:justify-end">
        <Button type="button" variant="outline" onClick={onCancel}>
          Cancelar
        </Button>
        <Button type="submit" disabled={submitting}>
          {submitting ? "Salvando…" : "Salvar regra"}
        </Button>
      </div>
    </form>
  );
}
