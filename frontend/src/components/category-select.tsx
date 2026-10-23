"use client";

import { NativeSelect } from "@/components/ui/native-select";
import type { Category, CategoryType } from "@/lib/api/types";
import { buildCategoryTree } from "@/lib/categories";

interface CategorySelectProps extends Omit<React.ComponentProps<"select">, "value" | "onChange"> {
  categories: Category[];
  value: string | null | undefined;
  onValueChange: (value: string | null) => void;
  /** Restringe a um tipo; sem tipo, mostra despesas e receitas em grupos. */
  type?: CategoryType;
  placeholder?: string;
}

/** Select hierarquico de categorias (subcategorias indentadas). */
export function CategorySelect({
  categories,
  value,
  onValueChange,
  type,
  placeholder = "Sem categoria",
  ...props
}: CategorySelectProps) {
  const groups: { label: string; type: CategoryType }[] = type
    ? [{ label: type === "EXPENSE" ? "Despesas" : "Receitas", type }]
    : [
        { label: "Despesas", type: "EXPENSE" },
        { label: "Receitas", type: "INCOME" },
      ];

  return (
    <NativeSelect
      value={value ?? ""}
      onChange={(e) => onValueChange(e.target.value || null)}
      {...props}
    >
      <option value="">{placeholder}</option>
      {groups.map((g) => (
        <optgroup key={g.type} label={g.label}>
          {buildCategoryTree(categories, g.type).flatMap((root) => [
            <option key={root.id} value={root.id}>
              {root.name}
            </option>,
            ...root.children.map((child) => (
              <option key={child.id} value={child.id}>
                {"    "}
                {child.name}
              </option>
            )),
          ])}
        </optgroup>
      ))}
    </NativeSelect>
  );
}
