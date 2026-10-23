"use client";

import { useQuery, useQueryClient } from "@tanstack/react-query";
import { CheckCheck, CheckCircle2, Eye, Files, History, Undo2, X } from "lucide-react";
import Link from "next/link";
import { useSearchParams } from "next/navigation";
import { Suspense, useState } from "react";
import { toast } from "sonner";
import { ConfirmDialog } from "@/components/confirm-dialog";
import { DataState } from "@/components/data-state";
import { PageHeader } from "@/components/page-header";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { Card, CardHeader, CardTitle } from "@/components/ui/card";
import {
  errorMessage,
  queryKeys,
  useAccounts,
  useApiMutation,
  useCategories,
  useTags,
} from "@/hooks/use-resources";
import { importsApi } from "@/lib/api/resources";
import type {
  ConfirmImportResult,
  ImportItemOverride,
  ImportPreview as Preview,
} from "@/lib/api/types";
import { formatDate } from "@/lib/format";
import { ImportPreview } from "./import-preview";
import { UploadCard, type UploadInput } from "./upload-card";

function ResultCard({ result, onNew }: { result: ConfirmImportResult; onNew: () => void }) {
  const stats = [
    { label: "Importadas", value: result.imported, tone: "text-positive" },
    { label: "Duplicadas ignoradas", value: result.duplicates },
    { label: "Com erro", value: result.errors, tone: result.errors ? "text-destructive" : "" },
    { label: "Puladas por você", value: result.skipped },
    { label: "Transferências pareadas", value: result.transfersPaired },
  ];
  return (
    <Card role="status" aria-live="polite">
      <div className="flex items-center gap-3">
        <CheckCircle2 className="size-8 text-positive" aria-hidden="true" />
        <div>
          <h2 className="text-lg font-semibold">Importação concluída</h2>
          <p className="text-sm text-muted-foreground">
            Os orçamentos foram verificados e alertas enviados, se necessário.
          </p>
        </div>
      </div>
      <dl className="grid grid-cols-2 gap-3 sm:grid-cols-5">
        {stats.map((s) => (
          <div key={s.label} className="rounded-xl bg-muted/60 p-3">
            <dt className="text-xs text-muted-foreground">{s.label}</dt>
            <dd className={`text-2xl font-semibold tabular-nums ${s.tone ?? ""}`}>{s.value}</dd>
          </div>
        ))}
      </dl>
      <div className="flex flex-wrap gap-2">
        <Button asChild>
          <Link href="/transactions">Ver transações</Link>
        </Button>
        <Button variant="outline" onClick={onNew}>
          Importar mais arquivos
        </Button>
      </div>
    </Card>
  );
}

function ImportHistory() {
  const history = useQuery({ queryKey: queryKeys.imports, queryFn: importsApi.history });
  const undo = useApiMutation(importsApi.cancel, {
    invalidate: [
      queryKeys.imports,
      queryKeys.transactions(),
      queryKeys.dashboard,
      queryKeys.budgets,
    ],
    success: "Importação desfeita.",
  });

  return (
    <Card>
      <CardHeader>
        <CardTitle className="flex items-center gap-2">
          <History className="size-4" /> Importações recentes
        </CardTitle>
      </CardHeader>
      <DataState
        {...history}
        onRetry={() => void history.refetch()}
        isEmpty={(d) => d.length === 0}
        emptyTitle="Nenhuma importação ainda"
      >
        {(list) => (
          <ul className="divide-y">
            {list.map((h) => (
              <li key={h.id} className="flex flex-wrap items-center gap-3 py-3">
                <div className="min-w-0 flex-1">
                  <p className="truncate font-medium">{h.fileName}</p>
                  <p className="text-xs text-muted-foreground">
                    {h.accountNickname} · {new Date(h.createdAt).toLocaleString("pt-BR")}
                    {h.invoiceDueDate && ` · fatura ${formatDate(h.invoiceDueDate)}`}
                  </p>
                </div>
                {h.status === "PREVIEW" ? (
                  <Badge variant="outline">Não confirmada</Badge>
                ) : (
                  <span className="text-sm text-muted-foreground">
                    {h.importedCount} importadas · {h.duplicateCount} duplicadas
                    {h.errorCount > 0 && ` · ${h.errorCount} erros`}
                  </span>
                )}
                {h.status === "CONFIRMED" && (
                  <ConfirmDialog
                    title="Desfazer importação?"
                    description={`As ${h.importedCount} transações criadas por “${h.fileName}” serão excluídas, inclusive classificações feitas depois.`}
                    confirmLabel="Desfazer"
                    onConfirm={() => undo.mutate(h.id)}
                    trigger={
                      <Button variant="ghost" size="sm">
                        <Undo2 /> Desfazer
                      </Button>
                    }
                  />
                )}
              </li>
            ))}
          </ul>
        )}
      </DataState>
    </Card>
  );
}

type QueueStatus = "uploading" | "preview" | "confirming" | "confirmed" | "discarded" | "error";

/** Um arquivo enviado: cada um vira uma pre-visualizacao (lote) propria no backend. */
interface QueueEntry {
  key: string;
  fileName: string;
  status: QueueStatus;
  preview?: Preview;
  result?: ConfirmImportResult;
  error?: string;
}

function sumResults(entries: QueueEntry[]): ConfirmImportResult | null {
  const results = entries.flatMap((e) => (e.result ? [e.result] : []));
  if (results.length === 0) return null;
  return results.reduce((acc, r) => ({
    id: acc.id,
    imported: acc.imported + r.imported,
    duplicates: acc.duplicates + r.duplicates,
    errors: acc.errors + r.errors,
    skipped: acc.skipped + r.skipped,
    transfersPaired: acc.transfersPaired + r.transfersPaired,
  }));
}

function QueueCard({
  entries,
  busy,
  onReview,
  onDiscard,
  onConfirmAll,
  onDiscardAll,
}: {
  entries: QueueEntry[];
  busy: boolean;
  onReview: (key: string) => void;
  onDiscard: (key: string) => void;
  onConfirmAll: () => void;
  onDiscardAll: () => void;
}) {
  const ready = entries.filter((e) => e.status === "preview");
  const uploading = entries.some((e) => e.status === "uploading");
  return (
    <Card>
      <CardHeader className="flex-wrap">
        <div>
          <CardTitle className="flex items-center gap-2">
            <Files className="size-4" /> Arquivos enviados
          </CardTitle>
          <p className="text-sm text-muted-foreground">
            {uploading
              ? "Processando os arquivos…"
              : "Revise cada fatura ou confirme todas com as classificações sugeridas."}
          </p>
        </div>
        <div className="flex flex-wrap gap-2">
          <Button variant="outline" onClick={onDiscardAll} disabled={busy || uploading}>
            Descartar pendentes
          </Button>
          <Button onClick={onConfirmAll} disabled={busy || uploading || ready.length === 0}>
            <CheckCheck /> Confirmar todas ({ready.length})
          </Button>
        </div>
      </CardHeader>
      <ul className="divide-y" aria-live="polite">
        {entries.map((e) => (
          <li key={e.key} className="flex flex-wrap items-center gap-3 py-3">
            <div className="min-w-0 flex-1">
              <p className="truncate font-medium">{e.fileName}</p>
              <p className="text-xs text-muted-foreground">
                {e.status === "uploading" && "Enviando…"}
                {e.status === "confirming" && "Confirmando…"}
                {e.status === "error" && <span className="text-destructive">{e.error}</span>}
                {e.status === "discarded" && "Descartado"}
                {e.status === "confirmed" &&
                  e.result &&
                  `${e.result.imported} importadas · ${e.result.duplicates} duplicadas`}
                {e.status === "preview" && e.preview && (
                  <>
                    {e.preview.invoiceDueDate &&
                      `fatura ${formatDate(e.preview.invoiceDueDate)} · `}
                    {e.preview.summary.toImport} a importar · {e.preview.summary.duplicates}{" "}
                    duplicadas
                    {e.preview.summary.errors > 0 && ` · ${e.preview.summary.errors} com erro`}
                  </>
                )}
              </p>
            </div>
            {e.status === "confirmed" && <Badge variant="outline">Importado</Badge>}
            {e.status === "error" && <Badge variant="muted">Erro</Badge>}
            {e.status === "preview" && (
              <div className="flex gap-1">
                <Button variant="outline" size="sm" onClick={() => onReview(e.key)} disabled={busy}>
                  <Eye /> Revisar
                </Button>
                <Button
                  variant="ghost"
                  size="sm"
                  onClick={() => onDiscard(e.key)}
                  disabled={busy}
                  aria-label={`Descartar ${e.fileName}`}
                >
                  <X />
                </Button>
              </div>
            )}
          </li>
        ))}
      </ul>
    </Card>
  );
}

function ImportPageContent() {
  const searchParams = useSearchParams();
  const queryClient = useQueryClient();
  const accounts = useAccounts();
  const categories = useCategories();
  const tags = useTags();
  const [queue, setQueue] = useState<QueueEntry[]>([]);
  const [reviewing, setReviewing] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);

  const patch = (key: string, value: Partial<QueueEntry>) =>
    setQueue((q) => q.map((e) => (e.key === key ? { ...e, ...value } : e)));
  const invalidate = (...keys: (readonly unknown[])[]) =>
    keys.forEach((key) => void queryClient.invalidateQueries({ queryKey: key }));
  const refreshAfterConfirm = () =>
    invalidate(queryKeys.imports, queryKeys.transactions(), queryKeys.dashboard, queryKeys.budgets);

  const upload = async ({ accountId, files, invoiceDueDate }: UploadInput) => {
    const stamp = Date.now();
    const jobs = files.map((file, i) => ({ file, key: `${stamp}-${i}` }));
    setQueue(jobs.map(({ file, key }) => ({ key, fileName: file.name, status: "uploading" })));
    setReviewing(null);
    setBusy(true);
    let lastPreview: string | null = null;
    let previews = 0;
    // sequencial: mantem a ordem dos arquivos e nao sobrecarrega o backend
    for (const { file, key } of jobs) {
      try {
        const preview = await importsApi.upload({ accountId, file, invoiceDueDate });
        patch(key, { status: "preview", preview });
        lastPreview = key;
        previews++;
      } catch (error) {
        patch(key, { status: "error", error: errorMessage(error) });
      }
    }
    setBusy(false);
    invalidate(queryKeys.imports);
    // um unico arquivo: abre direto a pre-visualizacao
    if (jobs.length === 1 && lastPreview) setReviewing(lastPreview);
    else if (previews === 0) toast.error("Nenhum arquivo pôde ser lido.");
  };

  const confirmOne = async (
    entry: QueueEntry,
    items: ImportItemOverride[],
    invoiceDueDate?: string | null,
  ) => {
    if (!entry.preview) return;
    patch(entry.key, { status: "confirming" });
    try {
      const result = await importsApi.confirm(entry.preview.id, { items, invoiceDueDate });
      patch(entry.key, { status: "confirmed", result });
    } catch (error) {
      patch(entry.key, { status: "preview" });
      toast.error(`${entry.fileName}: ${errorMessage(error)}`);
    }
  };

  const confirmAll = async () => {
    setBusy(true);
    for (const entry of queue.filter((e) => e.status === "preview")) {
      await confirmOne(entry, []);
    }
    setBusy(false);
    refreshAfterConfirm();
  };

  const discard = async (entry: QueueEntry) => {
    if (!entry.preview) return;
    try {
      await importsApi.cancel(entry.preview.id);
      patch(entry.key, { status: "discarded" });
    } catch (error) {
      toast.error(errorMessage(error));
    }
  };

  const discardAll = async () => {
    setBusy(true);
    for (const entry of queue.filter((e) => e.status === "preview")) await discard(entry);
    setBusy(false);
    setQueue([]);
    invalidate(queryKeys.imports);
  };

  const reset = () => {
    setQueue([]);
    setReviewing(null);
  };

  const current = queue.find((e) => e.key === reviewing && e.status !== "discarded");
  const settled =
    queue.length > 0 && queue.every((e) => ["confirmed", "discarded", "error"].includes(e.status));
  const total = settled ? sumResults(queue) : null;
  const failed = queue.filter((e) => e.status === "error");

  return (
    <>
      <PageHeader
        title="Importar"
        description="Importe extratos de conta e faturas de cartão. Duplicadas são ignoradas automaticamente."
      />
      <div className="space-y-6">
        <DataState
          {...accounts}
          onRetry={() => void accounts.refetch()}
          isEmpty={(d) => d.filter((a) => a.active).length === 0}
          emptyTitle="Cadastre uma conta primeiro"
          emptyDescription="A importação precisa saber a qual conta ou cartão o arquivo pertence."
          emptyAction={
            <Button asChild>
              <Link href="/accounts">Cadastrar conta</Link>
            </Button>
          }
        >
          {(list) => {
            if (total) {
              return (
                <div className="space-y-3">
                  <ResultCard result={total} onNew={reset} />
                  {failed.length > 0 && (
                    <Card role="alert">
                      <CardTitle className="text-base">Arquivos não importados</CardTitle>
                      <ul className="space-y-1 text-sm">
                        {failed.map((e) => (
                          <li key={e.key}>
                            <span className="font-medium">{e.fileName}</span>:{" "}
                            <span className="text-muted-foreground">{e.error}</span>
                          </li>
                        ))}
                      </ul>
                    </Card>
                  )}
                </div>
              );
            }
            const preview = current?.preview;
            if (
              current &&
              preview &&
              current.status !== "confirmed" &&
              categories.data &&
              tags.data
            ) {
              return (
                <ImportPreview
                  key={preview.id}
                  preview={preview}
                  isCreditCard={list.some(
                    (a) => a.id === preview.accountId && a.type === "CREDIT_CARD",
                  )}
                  categories={categories.data}
                  tags={tags.data}
                  pending={current.status === "confirming"}
                  onCancel={async () => {
                    await discard(current);
                    setReviewing(null);
                    if (queue.length === 1) setQueue([]);
                    invalidate(queryKeys.imports);
                  }}
                  onConfirm={async (items, invoiceDueDate) => {
                    await confirmOne(current, items, invoiceDueDate);
                    setReviewing(null);
                    refreshAfterConfirm();
                  }}
                />
              );
            }
            if (queue.length > 0) {
              return (
                <QueueCard
                  entries={queue}
                  busy={busy}
                  onReview={setReviewing}
                  onDiscard={(key) => {
                    const entry = queue.find((e) => e.key === key);
                    if (entry) void discard(entry);
                  }}
                  onConfirmAll={() => void confirmAll()}
                  onDiscardAll={() => void discardAll()}
                />
              );
            }
            return (
              <UploadCard
                accounts={list}
                initialAccountId={searchParams.get("accountId") ?? undefined}
                pending={busy}
                onUpload={(input) => void upload(input)}
              />
            );
          }}
        </DataState>
        <ImportHistory />
      </div>
    </>
  );
}

export default function ImportPage() {
  return (
    <Suspense>
      <ImportPageContent />
    </Suspense>
  );
}
