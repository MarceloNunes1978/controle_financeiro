"use client";

import { useQuery } from "@tanstack/react-query";
import { ArrowLeftRight, ArrowRight, Pencil, Plus, RefreshCw, Trash2 } from "lucide-react";
import { useState } from "react";
import { CategoryIcon } from "@/components/category-icon";
import { ConfirmDialog } from "@/components/confirm-dialog";
import { DataState } from "@/components/data-state";
import { PageHeader } from "@/components/page-header";
import { Badge, ColorBadge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { Card } from "@/components/ui/card";
import {
  Dialog,
  DialogContent,
  DialogDescription,
  DialogHeader,
  DialogTitle,
} from "@/components/ui/dialog";
import {
  queryKeys,
  useAccounts,
  useApiMutation,
  useCategories,
  useTags,
} from "@/hooks/use-resources";
import { rulesApi } from "@/lib/api/resources";
import type { ClassificationRule, RuleInput } from "@/lib/api/types";
import { categoryLabel } from "@/lib/categories";
import { RuleForm } from "./rule-form";

export default function RulesPage() {
  const rules = useQuery({ queryKey: queryKeys.rules, queryFn: rulesApi.list });
  const accounts = useAccounts();
  const categories = useCategories();
  const tags = useTags();
  const [editing, setEditing] = useState<ClassificationRule | "new" | null>(null);

  const save = useApiMutation(
    ({ id, input }: { id?: string; input: RuleInput }) =>
      id ? rulesApi.update(id, input) : rulesApi.create(input),
    { invalidate: [queryKeys.rules], success: "Regra salva.", onSuccess: () => setEditing(null) },
  );
  const remove = useApiMutation(rulesApi.remove, {
    invalidate: [queryKeys.rules],
    success: "Regra excluída.",
  });
  const reapply = useApiMutation(rulesApi.reapply, {
    invalidate: [queryKeys.transactions(), queryKeys.dashboard, queryKeys.budgets],
    success: (r) => `${r.updated} de ${r.evaluated} transações reclassificadas.`,
  });

  const ready = accounts.data && categories.data && tags.data;

  return (
    <>
      <PageHeader
        title="Regras"
        description="Classifique automaticamente: “se a descrição contém X, então categoria Y + tags Z”. Aplicadas em toda importação."
        actions={
          <>
            <ConfirmDialog
              title="Reaplicar regras?"
              description="As regras ativas serão aplicadas às transações que ainda estão sem categoria. Classificações existentes não são alteradas."
              confirmLabel="Reaplicar"
              destructive={false}
              onConfirm={() => reapply.mutate({ onlyUncategorized: true })}
              trigger={
                <Button variant="outline" disabled={reapply.isPending}>
                  <RefreshCw className={reapply.isPending ? "animate-spin" : undefined} /> Reaplicar
                </Button>
              }
            />
            <Button onClick={() => setEditing("new")}>
              <Plus /> Nova regra
            </Button>
          </>
        }
      />

      <DataState
        {...rules}
        onRetry={() => void rules.refetch()}
        isEmpty={(d) => d.length === 0}
        emptyTitle="Nenhuma regra criada"
        emptyDescription="Ao classificar uma transação manualmente, sugerimos criar uma regra para as próximas."
        emptyAction={
          <Button onClick={() => setEditing("new")}>
            <Plus /> Criar regra
          </Button>
        }
      >
        {(list) => (
          <Card className="p-0 sm:p-0">
            <ul className="divide-y">
              {list.map((r) => {
                const category = categories.data?.find((c) => c.id === r.categoryId);
                const ruleTags = tags.data?.filter((t) => r.tagIds.includes(t.id)) ?? [];
                const account = accounts.data?.find((a) => a.id === r.accountId);
                return (
                  <li
                    key={r.id}
                    className={`flex flex-col gap-3 p-4 sm:flex-row sm:items-center ${r.active ? "" : "opacity-60"}`}
                  >
                    <div className="flex min-w-0 flex-1 flex-wrap items-center gap-2 text-sm">
                      <Badge variant="muted" className="tabular-nums">
                        #{r.priority}
                      </Badge>
                      <span className="text-muted-foreground">
                        {r.matchType === "REGEX" ? "regex" : "contém"}
                      </span>
                      <code className="rounded-md bg-muted px-1.5 py-0.5 font-mono text-[13px]">
                        {r.pattern}
                      </code>
                      <ArrowRight className="size-4 text-muted-foreground" aria-label="então" />
                      {r.markAsTransfer ? (
                        <span className="inline-flex items-center gap-1">
                          <ArrowLeftRight className="size-4" /> Transferência interna
                        </span>
                      ) : category ? (
                        <span className="inline-flex items-center gap-1.5">
                          <CategoryIcon icon={category.icon} color={category.color} size="sm" />
                          {categoryLabel(category, categories.data ?? [])}
                        </span>
                      ) : null}
                      {ruleTags.map((t) => (
                        <ColorBadge key={t.id} color={t.color}>
                          #{t.name}
                        </ColorBadge>
                      ))}
                      {account && <Badge variant="outline">só {account.nickname}</Badge>}
                      {!r.active && <Badge variant="muted">Inativa</Badge>}
                    </div>
                    <div className="flex gap-1 self-end sm:self-auto">
                      <Button
                        variant="ghost"
                        size="icon-sm"
                        aria-label={`Editar regra ${r.pattern}`}
                        onClick={() => setEditing(r)}
                      >
                        <Pencil />
                      </Button>
                      <ConfirmDialog
                        title="Excluir regra?"
                        description="Transações já classificadas por ela não são alteradas."
                        confirmLabel="Excluir"
                        onConfirm={() => remove.mutate(r.id)}
                        trigger={
                          <Button
                            variant="ghost"
                            size="icon-sm"
                            aria-label={`Excluir regra ${r.pattern}`}
                          >
                            <Trash2 />
                          </Button>
                        }
                      />
                    </div>
                  </li>
                );
              })}
            </ul>
          </Card>
        )}
      </DataState>

      <Dialog open={editing !== null} onOpenChange={(open) => !open && setEditing(null)}>
        <DialogContent className="max-w-2xl">
          <DialogHeader>
            <DialogTitle>{editing === "new" ? "Nova regra" : "Editar regra"}</DialogTitle>
            <DialogDescription>
              Maiúsculas e acentos são ignorados na comparação “contém”.
            </DialogDescription>
          </DialogHeader>
          {editing !== null && ready && (
            <RuleForm
              rule={editing === "new" ? undefined : editing}
              accounts={accounts.data}
              categories={categories.data}
              tags={tags.data}
              submitting={save.isPending}
              onCancel={() => setEditing(null)}
              onSubmit={(input) =>
                save.mutate({ id: editing === "new" ? undefined : editing.id, input })
              }
            />
          )}
        </DialogContent>
      </Dialog>
    </>
  );
}
