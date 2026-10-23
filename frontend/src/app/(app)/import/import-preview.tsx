"use client";

import { AlertTriangle, Copy } from "lucide-react";
import { useMemo, useState } from "react";
import { CategorySelect } from "@/components/category-select";
import { MoneyValue } from "@/components/money-value";
import { TagPicker } from "@/components/tag-picker";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { Card } from "@/components/ui/card";
import { Checkbox } from "@/components/ui/checkbox";
import { Input } from "@/components/ui/input";
import { Label } from "@/components/ui/label";
import { NativeSelect } from "@/components/ui/native-select";
import {
  Table,
  TableBody,
  TableCell,
  TableHead,
  TableHeader,
  TableRow,
} from "@/components/ui/table";
import { Tabs, TabsList, TabsTrigger } from "@/components/ui/tabs";
import type {
  Category,
  ImportItem,
  ImportItemOverride,
  ImportPreview as Preview,
  Tag,
  TransactionKind,
} from "@/lib/api/types";
import { formatDate } from "@/lib/format";
import { cn } from "@/lib/utils";

type Filter = "importable" | "duplicates" | "errors" | "all";

function initialOverride(item: ImportItem): ImportItemOverride {
  return {
    id: item.id,
    categoryId: item.categoryId,
    kind: item.kind ?? "EXPENSE",
    tagIds: item.tagIds,
    skip: false,
  };
}

/** Pre-visualizacao editavel: o usuario ajusta tipo, categoria e tags e escolhe o que importar. */
export function ImportPreview({
  preview,
  isCreditCard,
  categories,
  tags,
  pending,
  onConfirm,
  onCancel,
}: {
  preview: Preview;
  isCreditCard: boolean;
  categories: Category[];
  tags: Tag[];
  pending: boolean;
  onConfirm: (items: ImportItemOverride[], invoiceDueDate: string | null) => void;
  onCancel: () => void;
}) {
  const importable = useMemo(
    () => preview.items.filter((i) => !i.duplicate && !i.errorMessage),
    [preview.items],
  );
  const [overrides, setOverrides] = useState<Record<string, ImportItemOverride>>(() =>
    Object.fromEntries(importable.map((i) => [i.id, initialOverride(i)])),
  );
  const [dueDate, setDueDate] = useState(preview.invoiceDueDate ?? "");
  const [filter, setFilter] = useState<Filter>(preview.summary.toImport > 0 ? "importable" : "all");

  const update = (id: string, patch: Partial<ImportItemOverride>) =>
    setOverrides((prev) => {
      const current = prev[id];
      return current ? { ...prev, [id]: { ...current, ...patch } } : prev;
    });

  const selectedCount = Object.values(overrides).filter((o) => !o.skip).length;
  const allSelected = selectedCount === importable.length;
  const uncategorized = Object.values(overrides).filter(
    (o) => !o.skip && o.kind !== "INTERNAL_TRANSFER" && !o.categoryId,
  ).length;

  const visible = preview.items.filter((i) => {
    if (filter === "importable") return !i.duplicate && !i.errorMessage;
    if (filter === "duplicates") return i.duplicate;
    if (filter === "errors") return Boolean(i.errorMessage);
    return true;
  });

  return (
    <Card className="p-0 sm:p-0">
      <div className="flex flex-col gap-4 border-b p-5 lg:flex-row lg:items-end lg:justify-between">
        <div className="space-y-1">
          <h2 className="text-lg font-semibold">Pré-visualização</h2>
          <p className="text-sm text-muted-foreground">
            {preview.fileName} · {preview.accountNickname} · {preview.format}
          </p>
          <div className="flex flex-wrap gap-2 pt-1">
            <Badge variant="secondary">{preview.summary.total} linhas</Badge>
            <Badge className="bg-positive/15 text-positive">{preview.summary.toImport} novas</Badge>
            {preview.summary.duplicates > 0 && (
              <Badge variant="muted">{preview.summary.duplicates} já importadas</Badge>
            )}
            {preview.summary.errors > 0 && (
              <Badge className="bg-destructive/10 text-destructive">
                {preview.summary.errors} com erro
              </Badge>
            )}
          </div>
        </div>
        {isCreditCard ? (
          <div className="flex flex-col gap-1.5">
            <Label htmlFor="preview-due">Vencimento da fatura (competência)</Label>
            <Input
              id="preview-due"
              type="date"
              className="w-48"
              value={dueDate}
              onChange={(e) => setDueDate(e.target.value)}
            />
          </div>
        ) : null}
      </div>

      <div className="flex flex-col gap-3 px-5 pt-4 sm:flex-row sm:items-center sm:justify-between">
        <Tabs value={filter} onValueChange={(v) => setFilter(v as Filter)}>
          <TabsList>
            <TabsTrigger value="importable">Novas ({preview.summary.toImport})</TabsTrigger>
            <TabsTrigger value="duplicates">Duplicadas ({preview.summary.duplicates})</TabsTrigger>
            <TabsTrigger value="errors">Erros ({preview.summary.errors})</TabsTrigger>
            <TabsTrigger value="all">Todas</TabsTrigger>
          </TabsList>
        </Tabs>
        {uncategorized > 0 && (
          <p className="text-sm text-muted-foreground">
            {uncategorized} sem categoria. Você pode classificar depois.
          </p>
        )}
      </div>

      <div className="p-2 sm:p-3">
        <Table>
          <TableHeader>
            <TableRow className="hover:bg-transparent">
              <TableHead className="w-10">
                <Checkbox
                  aria-label="Importar todas"
                  checked={allSelected ? true : selectedCount > 0 ? "indeterminate" : false}
                  onCheckedChange={() =>
                    setOverrides((prev) =>
                      Object.fromEntries(
                        Object.entries(prev).map(([k, o]) => [k, { ...o, skip: allSelected }]),
                      ),
                    )
                  }
                />
              </TableHead>
              <TableHead>Data</TableHead>
              <TableHead>Descrição</TableHead>
              <TableHead className="text-right">Valor</TableHead>
              <TableHead className="min-w-40">Tipo</TableHead>
              <TableHead className="min-w-52">Categoria</TableHead>
              <TableHead className="min-w-40">Tags</TableHead>
            </TableRow>
          </TableHeader>
          <TableBody>
            {visible.map((item) => {
              const o = overrides[item.id];
              if (item.errorMessage) {
                return (
                  <TableRow key={item.id} className="bg-destructive/5">
                    <TableCell>
                      <AlertTriangle className="size-4 text-destructive" aria-label="Erro" />
                    </TableCell>
                    <TableCell colSpan={6} className="text-sm">
                      <span className="font-medium">Linha {item.lineNumber}:</span>{" "}
                      {item.errorMessage}
                      <span className="block truncate text-xs text-muted-foreground">
                        {item.originalDescription}
                      </span>
                    </TableCell>
                  </TableRow>
                );
              }
              return (
                <TableRow key={item.id} className={cn((item.duplicate || o?.skip) && "opacity-55")}>
                  <TableCell>
                    {item.duplicate ? (
                      <Copy className="size-4 text-muted-foreground" aria-label="Duplicada" />
                    ) : (
                      <Checkbox
                        aria-label={`Importar ${item.description}`}
                        checked={!o?.skip}
                        onCheckedChange={(checked) => update(item.id, { skip: checked !== true })}
                      />
                    )}
                  </TableCell>
                  <TableCell className="whitespace-nowrap tabular-nums">
                    {formatDate(item.transactionDate)}
                  </TableCell>
                  <TableCell className="max-w-[18rem]">
                    <span
                      className="block truncate font-medium"
                      title={item.originalDescription ?? ""}
                    >
                      {item.description}
                    </span>
                    <span className="flex flex-wrap gap-1 pt-0.5">
                      {item.installmentNumber && (
                        <Badge variant="muted">
                          Parcela {item.installmentNumber}/{item.installmentTotal}
                        </Badge>
                      )}
                      {item.duplicate && <Badge variant="outline">Já importada</Badge>}
                    </span>
                  </TableCell>
                  <TableCell className="text-right font-medium">
                    <MoneyValue value={item.amount} signed />
                  </TableCell>
                  {item.duplicate || !o ? (
                    <TableCell colSpan={3} className="text-sm text-muted-foreground">
                      Ignorada: esta transação já existe nesta conta.
                    </TableCell>
                  ) : (
                    <>
                      <TableCell>
                        <NativeSelect
                          aria-label="Tipo"
                          value={o.kind}
                          disabled={o.skip}
                          onChange={(e) =>
                            update(item.id, { kind: e.target.value as TransactionKind })
                          }
                        >
                          <option value="EXPENSE">Despesa</option>
                          <option value="INCOME">Receita</option>
                          <option value="INTERNAL_TRANSFER">Transferência</option>
                        </NativeSelect>
                      </TableCell>
                      <TableCell>
                        {o.kind === "INTERNAL_TRANSFER" ? (
                          <span className="text-sm text-muted-foreground">Fora dos relatórios</span>
                        ) : (
                          <CategorySelect
                            aria-label="Categoria"
                            categories={categories}
                            disabled={o.skip}
                            type={o.kind === "INCOME" ? "INCOME" : "EXPENSE"}
                            value={o.categoryId}
                            onValueChange={(categoryId) => update(item.id, { categoryId })}
                          />
                        )}
                      </TableCell>
                      <TableCell>
                        <TagPicker
                          tags={tags}
                          value={o.tagIds}
                          onChange={(tagIds) => update(item.id, { tagIds })}
                          placeholder="—"
                        />
                      </TableCell>
                    </>
                  )}
                </TableRow>
              );
            })}
          </TableBody>
        </Table>
      </div>

      <div className="flex flex-col-reverse gap-2 border-t p-5 sm:flex-row sm:items-center sm:justify-end">
        <Button variant="outline" onClick={onCancel} disabled={pending}>
          Cancelar
        </Button>
        <Button
          disabled={pending || selectedCount === 0}
          onClick={() =>
            onConfirm(
              Object.values(overrides).map((o) =>
                o.kind === "INTERNAL_TRANSFER" ? { ...o, categoryId: null } : o,
              ),
              dueDate || null,
            )
          }
        >
          {pending ? "Importando…" : `Importar ${selectedCount} transações`}
        </Button>
      </div>
    </Card>
  );
}
