"use client";

import { Pencil, Plus, Trash2, X } from "lucide-react";
import { useState } from "react";
import { CategoryIcon } from "@/components/category-icon";
import { ConfirmDialog } from "@/components/confirm-dialog";
import { DataState, EmptyState } from "@/components/data-state";
import { PageHeader } from "@/components/page-header";
import { Button } from "@/components/ui/button";
import { Card, CardHeader, CardTitle } from "@/components/ui/card";
import {
  Dialog,
  DialogContent,
  DialogDescription,
  DialogHeader,
  DialogTitle,
} from "@/components/ui/dialog";
import { Input } from "@/components/ui/input";
import { Tabs, TabsContent, TabsList, TabsTrigger } from "@/components/ui/tabs";
import { queryKeys, useApiMutation, useCategories, useTags } from "@/hooks/use-resources";
import { categoriesApi, tagsApi } from "@/lib/api/resources";
import type { Category, CategoryInput, CategoryType, Tag } from "@/lib/api/types";
import { buildCategoryTree } from "@/lib/categories";
import { CategoryForm } from "./category-form";

type Editing =
  | { mode: "new"; defaults: Partial<Pick<Category, "type" | "parentId">> }
  | { mode: "edit"; category: Category };

function CategoryColumn({
  title,
  type,
  categories,
  onNew,
  onEdit,
  onDelete,
}: {
  title: string;
  type: CategoryType;
  categories: Category[];
  onNew: (defaults: Partial<Pick<Category, "type" | "parentId">>) => void;
  onEdit: (c: Category) => void;
  onDelete: (c: Category) => void;
}) {
  const tree = buildCategoryTree(categories, type);

  const row = (c: Category, child = false) => (
    <li key={c.id} className={child ? "pl-10" : undefined}>
      <div className="group flex items-center gap-3 rounded-xl px-2 py-1.5 hover:bg-muted/60">
        <CategoryIcon icon={c.icon} color={c.color} size={child ? "sm" : "md"} />
        <span className={child ? "flex-1 text-sm" : "flex-1 font-medium"}>{c.name}</span>
        <div className="flex opacity-100 transition-opacity sm:opacity-0 sm:group-focus-within:opacity-100 sm:group-hover:opacity-100">
          {!child && (
            <Button
              variant="ghost"
              size="icon-sm"
              aria-label={`Nova subcategoria em ${c.name}`}
              onClick={() => onNew({ type, parentId: c.id })}
            >
              <Plus />
            </Button>
          )}
          <Button
            variant="ghost"
            size="icon-sm"
            aria-label={`Editar ${c.name}`}
            onClick={() => onEdit(c)}
          >
            <Pencil />
          </Button>
          <ConfirmDialog
            title={`Excluir “${c.name}”?`}
            description={
              child
                ? "As transações desta subcategoria ficarão sem categoria."
                : "As subcategorias também serão excluídas e as transações ficarão sem categoria. Orçamentos desta categoria serão removidos."
            }
            confirmLabel="Excluir"
            onConfirm={() => onDelete(c)}
            trigger={
              <Button variant="ghost" size="icon-sm" aria-label={`Excluir ${c.name}`}>
                <Trash2 />
              </Button>
            }
          />
        </div>
      </div>
    </li>
  );

  return (
    <Card>
      <CardHeader>
        <CardTitle>{title}</CardTitle>
        <Button size="sm" variant="outline" onClick={() => onNew({ type, parentId: null })}>
          <Plus /> Categoria
        </Button>
      </CardHeader>
      {tree.length === 0 ? (
        <EmptyState title="Nenhuma categoria" />
      ) : (
        <ul className="space-y-0.5">
          {tree.flatMap((root) => [row(root), ...root.children.map((c) => row(c, true))])}
        </ul>
      )}
    </Card>
  );
}

function TagsPanel() {
  const tags = useTags();
  const [name, setName] = useState("");
  const [editing, setEditing] = useState<Tag | null>(null);
  const invalidate = [queryKeys.tags, queryKeys.transactions(), queryKeys.dashboard];
  const create = useApiMutation(tagsApi.create, {
    invalidate,
    success: "Tag criada.",
    onSuccess: () => setName(""),
  });
  const update = useApiMutation(
    ({ id, ...input }: Tag) => tagsApi.update(id, { name: input.name, color: input.color }),
    { invalidate, success: "Tag atualizada.", onSuccess: () => setEditing(null) },
  );
  const remove = useApiMutation(tagsApi.remove, { invalidate, success: "Tag excluída." });

  return (
    <Card>
      <form
        className="flex flex-col gap-2 sm:flex-row"
        onSubmit={(e) => {
          e.preventDefault();
          if (name.trim()) create.mutate({ name });
        }}
      >
        <label htmlFor="new-tag" className="sr-only">
          Nova tag
        </label>
        <Input
          id="new-tag"
          placeholder="Nova tag, ex.: viagem-2026, reembolsável"
          value={name}
          onChange={(e) => setName(e.target.value)}
          maxLength={40}
        />
        <Button type="submit" disabled={create.isPending || !name.trim()}>
          <Plus /> Adicionar
        </Button>
      </form>
      <DataState
        {...tags}
        isEmpty={(d) => d.length === 0}
        onRetry={() => void tags.refetch()}
        emptyTitle="Nenhuma tag ainda"
        emptyDescription="Tags são marcadores livres; uma transação pode ter várias."
      >
        {(list) => (
          <ul className="flex flex-wrap gap-2">
            {list.map((t) => (
              <li key={t.id}>
                {editing?.id === t.id ? (
                  <form
                    className="flex items-center gap-1"
                    onSubmit={(e) => {
                      e.preventDefault();
                      update.mutate(editing);
                    }}
                  >
                    <input
                      type="color"
                      aria-label="Cor da tag"
                      value={editing.color}
                      onChange={(e) => setEditing({ ...editing, color: e.target.value })}
                      className="size-8 cursor-pointer rounded-md border bg-transparent p-0.5"
                    />
                    <Input
                      aria-label="Nome da tag"
                      className="h-8 w-40"
                      value={editing.name}
                      onChange={(e) => setEditing({ ...editing, name: e.target.value })}
                      autoFocus
                    />
                    <Button type="submit" size="sm">
                      Salvar
                    </Button>
                    <Button
                      type="button"
                      variant="ghost"
                      size="icon-sm"
                      aria-label="Cancelar"
                      onClick={() => setEditing(null)}
                    >
                      <X />
                    </Button>
                  </form>
                ) : (
                  <span
                    className="group inline-flex items-center gap-1 rounded-full border py-1 pr-1 pl-3 text-sm"
                    style={{ borderColor: `${t.color}66`, backgroundColor: `${t.color}14` }}
                  >
                    <span
                      className="size-2 rounded-full"
                      style={{ backgroundColor: t.color }}
                      aria-hidden="true"
                    />
                    #{t.name}
                    <Button
                      variant="ghost"
                      size="icon-sm"
                      className="size-6 rounded-full"
                      aria-label={`Editar tag ${t.name}`}
                      onClick={() => setEditing(t)}
                    >
                      <Pencil className="size-3" />
                    </Button>
                    <ConfirmDialog
                      title={`Excluir a tag “${t.name}”?`}
                      description="Ela será removida de todas as transações e regras."
                      confirmLabel="Excluir"
                      onConfirm={() => remove.mutate(t.id)}
                      trigger={
                        <Button
                          variant="ghost"
                          size="icon-sm"
                          className="size-6 rounded-full"
                          aria-label={`Excluir tag ${t.name}`}
                        >
                          <Trash2 className="size-3" />
                        </Button>
                      }
                    />
                  </span>
                )}
              </li>
            ))}
          </ul>
        )}
      </DataState>
    </Card>
  );
}

export default function CategoriesPage() {
  const categories = useCategories();
  const [editing, setEditing] = useState<Editing | null>(null);
  const invalidate = [queryKeys.categories, queryKeys.transactions(), queryKeys.dashboard];

  const save = useApiMutation(
    ({ id, input }: { id?: string; input: CategoryInput }) =>
      id ? categoriesApi.update(id, input) : categoriesApi.create(input),
    { invalidate, success: "Categoria salva.", onSuccess: () => setEditing(null) },
  );
  const remove = useApiMutation((c: Category) => categoriesApi.remove(c.id), {
    invalidate: [...invalidate, queryKeys.budgets],
    success: "Categoria excluída.",
  });

  return (
    <>
      <PageHeader
        title="Categorias & Tags"
        description="Organize suas transações. Categorias têm dois níveis; tags são livres."
      />
      <Tabs defaultValue="categories">
        <TabsList>
          <TabsTrigger value="categories">Categorias</TabsTrigger>
          <TabsTrigger value="tags">Tags</TabsTrigger>
        </TabsList>
        <TabsContent value="categories">
          <DataState {...categories} onRetry={() => void categories.refetch()}>
            {(list) => (
              <div className="grid gap-4 lg:grid-cols-2">
                <CategoryColumn
                  title="Despesas"
                  type="EXPENSE"
                  categories={list}
                  onNew={(defaults) => setEditing({ mode: "new", defaults })}
                  onEdit={(category) => setEditing({ mode: "edit", category })}
                  onDelete={(c) => remove.mutate(c)}
                />
                <CategoryColumn
                  title="Receitas"
                  type="INCOME"
                  categories={list}
                  onNew={(defaults) => setEditing({ mode: "new", defaults })}
                  onEdit={(category) => setEditing({ mode: "edit", category })}
                  onDelete={(c) => remove.mutate(c)}
                />
              </div>
            )}
          </DataState>
        </TabsContent>
        <TabsContent value="tags">
          <TagsPanel />
        </TabsContent>
      </Tabs>

      <Dialog open={editing !== null} onOpenChange={(open) => !open && setEditing(null)}>
        <DialogContent>
          <DialogHeader>
            <DialogTitle>
              {editing?.mode === "edit" ? "Editar categoria" : "Nova categoria"}
            </DialogTitle>
            <DialogDescription>Cor e ícone aparecem nos gráficos e na listagem.</DialogDescription>
          </DialogHeader>
          {editing && categories.data && (
            <CategoryForm
              category={editing.mode === "edit" ? editing.category : undefined}
              defaults={editing.mode === "new" ? editing.defaults : undefined}
              categories={categories.data}
              submitting={save.isPending}
              onCancel={() => setEditing(null)}
              onSubmit={(input) =>
                save.mutate({
                  id: editing.mode === "edit" ? editing.category.id : undefined,
                  input,
                })
              }
            />
          )}
        </DialogContent>
      </Dialog>
    </>
  );
}
