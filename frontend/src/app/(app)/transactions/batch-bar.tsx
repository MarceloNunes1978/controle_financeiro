"use client";

import { X } from "lucide-react";
import { useState } from "react";
import { CategorySelect } from "@/components/category-select";
import { TagPicker } from "@/components/tag-picker";
import { Button } from "@/components/ui/button";
import { NativeSelect } from "@/components/ui/native-select";
import type { BatchUpdateInput, Category, Tag, TransactionKind } from "@/lib/api/types";

/** Barra fixa exibida quando ha transacoes selecionadas: classificacao em lote. */
export function BatchBar({
  count,
  categories,
  tags,
  pending,
  onApply,
  onClear,
}: {
  count: number;
  categories: Category[];
  tags: Tag[];
  pending: boolean;
  onApply: (input: Omit<BatchUpdateInput, "ids">) => void;
  onClear: () => void;
}) {
  const [categoryId, setCategoryId] = useState<string | null>(null);
  const [kind, setKind] = useState<TransactionKind | "">("");
  const [addTagIds, setAddTagIds] = useState<string[]>([]);
  const hasChange = Boolean(categoryId || kind || addTagIds.length);

  return (
    <div
      role="region"
      aria-label="Ações em lote"
      className="fixed inset-x-3 bottom-3 z-40 rounded-2xl border bg-card p-3 shadow-xl lg:left-[calc(16rem+1.5rem)]"
    >
      <div className="flex flex-col gap-3 md:flex-row md:items-center">
        <div className="flex items-center gap-2">
          <Button variant="ghost" size="icon-sm" onClick={onClear} aria-label="Limpar seleção">
            <X />
          </Button>
          <span className="text-sm font-medium whitespace-nowrap">
            {count} selecionada{count > 1 ? "s" : ""}
          </span>
        </div>
        <div className="grid flex-1 gap-2 sm:grid-cols-3">
          <CategorySelect
            aria-label="Definir categoria"
            categories={categories}
            placeholder="Categoria…"
            value={categoryId}
            onValueChange={setCategoryId}
          />
          <NativeSelect
            aria-label="Definir tipo"
            value={kind}
            onChange={(e) => setKind(e.target.value as TransactionKind | "")}
          >
            <option value="">Tipo…</option>
            <option value="EXPENSE">Despesa</option>
            <option value="INCOME">Receita</option>
            <option value="INTERNAL_TRANSFER">Transferência interna</option>
          </NativeSelect>
          <TagPicker
            tags={tags}
            value={addTagIds}
            onChange={setAddTagIds}
            placeholder="Adicionar tags…"
          />
        </div>
        <Button
          disabled={!hasChange || pending}
          onClick={() =>
            onApply({
              categoryId: categoryId ?? undefined,
              kind: kind || undefined,
              addTagIds: addTagIds.length ? addTagIds : undefined,
            })
          }
        >
          {pending ? "Aplicando…" : "Aplicar"}
        </Button>
      </div>
    </div>
  );
}
