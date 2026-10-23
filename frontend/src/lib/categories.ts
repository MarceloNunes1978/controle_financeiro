import type { Category, CategoryType } from "./api/types";

export interface CategoryNode extends Category {
  children: Category[];
}

/** Monta a arvore de dois niveis (categoria > subcategorias), ordenada por nome. */
export function buildCategoryTree(categories: Category[], type?: CategoryType): CategoryNode[] {
  const byName = (a: Category, b: Category) => a.name.localeCompare(b.name, "pt-BR");
  const filtered = type ? categories.filter((c) => c.type === type) : categories;
  return filtered
    .filter((c) => c.parentId === null)
    .sort(byName)
    .map((root) => ({
      ...root,
      children: filtered.filter((c) => c.parentId === root.id).sort(byName),
    }));
}

/** Nome completo para exibicao: "Alimentação › Restaurantes". */
export function categoryLabel(category: Category, all: Category[]): string {
  if (!category.parentId) return category.name;
  const parent = all.find((c) => c.id === category.parentId);
  return parent ? `${parent.name} › ${category.name}` : category.name;
}
