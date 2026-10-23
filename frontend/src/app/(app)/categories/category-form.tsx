"use client";

import { zodResolver } from "@hookform/resolvers/zod";
import { Controller, useForm, useWatch } from "react-hook-form";
import { z } from "zod";
import { CATEGORY_ICONS, CategoryIcon } from "@/components/category-icon";
import { FormField } from "@/components/form-field";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { NativeSelect } from "@/components/ui/native-select";
import type { Category, CategoryInput, CategoryType } from "@/lib/api/types";
import { cn } from "@/lib/utils";

const schema = z.object({
  name: z.string().trim().min(1, "Informe o nome").max(60),
  type: z.enum(["EXPENSE", "INCOME"]),
  parentId: z.string(),
  color: z.string().regex(/^#[0-9a-fA-F]{6}$/, "Cor inválida"),
  icon: z.string(),
});
type FormValues = z.infer<typeof schema>;

export function CategoryForm({
  category,
  defaults,
  categories,
  submitting,
  onSubmit,
  onCancel,
}: {
  category?: Category;
  defaults?: Partial<Pick<Category, "type" | "parentId">>;
  categories: Category[];
  submitting: boolean;
  onSubmit: (input: CategoryInput) => void;
  onCancel: () => void;
}) {
  const parentFromDefaults = categories.find((c) => c.id === defaults?.parentId);
  const {
    register,
    handleSubmit,
    control,
    formState: { errors },
  } = useForm<FormValues>({
    resolver: zodResolver(schema),
    defaultValues: {
      name: category?.name ?? "",
      type: category?.type ?? defaults?.type ?? "EXPENSE",
      parentId: category?.parentId ?? defaults?.parentId ?? "",
      color: category?.color ?? parentFromDefaults?.color ?? "#0F4C5C",
      icon: category?.icon ?? parentFromDefaults?.icon ?? "tag",
    },
  });
  const type = useWatch({ control, name: "type" }) as CategoryType;
  const color = useWatch({ control, name: "color" });
  const hasChildren = category ? categories.some((c) => c.parentId === category.id) : false;
  const parents = categories.filter(
    (c) => c.parentId === null && c.type === type && c.id !== category?.id,
  );

  const submit = handleSubmit((v) =>
    onSubmit({
      name: v.name,
      type: v.type as CategoryType,
      parentId: v.parentId || null,
      color: v.color,
      icon: v.icon,
    }),
  );

  return (
    <form onSubmit={submit} className="grid gap-4" noValidate>
      <FormField label="Nome" error={errors.name?.message}>
        {(a11y) => <Input {...a11y} {...register("name")} />}
      </FormField>
      <div className="grid gap-4 sm:grid-cols-2">
        <FormField label="Tipo">
          {(a11y) => (
            <NativeSelect {...a11y} {...register("type")} disabled={hasChildren}>
              <option value="EXPENSE">Despesa</option>
              <option value="INCOME">Receita</option>
            </NativeSelect>
          )}
        </FormField>
        <FormField label="Categoria pai" hint={hasChildren ? "Possui subcategorias" : "Opcional"}>
          {(a11y) => (
            <NativeSelect {...a11y} {...register("parentId")} disabled={hasChildren}>
              <option value="">Nenhuma (categoria principal)</option>
              {parents.map((p) => (
                <option key={p.id} value={p.id}>
                  {p.name}
                </option>
              ))}
            </NativeSelect>
          )}
        </FormField>
      </div>
      <FormField label="Cor" error={errors.color?.message}>
        {(a11y) => (
          <div className="flex items-center gap-3">
            <input
              type="color"
              className="h-10 w-14 cursor-pointer rounded-lg border border-input bg-transparent p-1"
              {...a11y}
              {...register("color")}
            />
            <span className="text-sm text-muted-foreground uppercase tabular-nums">{color}</span>
          </div>
        )}
      </FormField>
      <fieldset className="grid gap-2">
        <legend className="mb-1.5 text-sm font-medium">Ícone</legend>
        <Controller
          control={control}
          name="icon"
          render={({ field }) => (
            <div className="grid grid-cols-7 gap-2 sm:grid-cols-10" role="radiogroup">
              {Object.keys(CATEGORY_ICONS).map((name) => (
                <button
                  key={name}
                  type="button"
                  role="radio"
                  aria-checked={field.value === name}
                  aria-label={name}
                  onClick={() => field.onChange(name)}
                  className={cn(
                    "rounded-xl p-0.5 ring-offset-2 outline-none focus-visible:ring-2 focus-visible:ring-ring",
                    field.value === name && "ring-2 ring-primary",
                  )}
                >
                  <CategoryIcon icon={name} color={color} />
                </button>
              ))}
            </div>
          )}
        />
      </fieldset>
      <div className="flex flex-col-reverse gap-2 pt-2 sm:flex-row sm:justify-end">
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
