"use client";

import { FileText, FileUp, UploadCloud, X } from "lucide-react";
import { useId, useRef, useState } from "react";
import { Button } from "@/components/ui/button";
import { Card, CardDescription, CardHeader, CardTitle } from "@/components/ui/card";
import { Input } from "@/components/ui/input";
import { Label } from "@/components/ui/label";
import { NativeSelect } from "@/components/ui/native-select";
import type { Account } from "@/lib/api/types";
import { cn } from "@/lib/utils";

const ACCEPT = ".ofx,.csv,.xls,.xlsx";
const EXTENSIONS = ["ofx", "csv", "xls", "xlsx"];
const MAX_BYTES = 5 * 1024 * 1024;
const MAX_FILES = 24;

export interface UploadInput {
  accountId: string;
  files: File[];
  invoiceDueDate?: string;
}

function accountLabel(a: Account): string {
  return a.type === "CREDIT_CARD" && a.cardLastDigits
    ? `${a.nickname} (final ${a.cardLastDigits})`
    : a.nickname;
}

export function UploadCard({
  accounts,
  initialAccountId,
  pending,
  onUpload,
}: {
  accounts: Account[];
  initialAccountId?: string;
  pending: boolean;
  onUpload: (input: UploadInput) => void;
}) {
  const active = accounts.filter((a) => a.active);
  const banks = active.filter((a) => a.type === "CHECKING");
  const cards = active.filter((a) => a.type === "CREDIT_CARD");
  const [accountId, setAccountId] = useState(
    active.some((a) => a.id === initialAccountId) ? initialAccountId! : (active[0]?.id ?? ""),
  );
  const [files, setFiles] = useState<File[]>([]);
  const [dueDate, setDueDate] = useState("");
  const [dragging, setDragging] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const inputRef = useRef<HTMLInputElement>(null);
  const ids = { account: useId(), file: useId(), due: useId() };
  const account = active.find((a) => a.id === accountId);
  const isCard = account?.type === "CREDIT_CARD";

  const pick = (list: FileList | null | undefined) => {
    setError(null);
    if (!list || list.length === 0) return;
    const rejected: string[] = [];
    const accepted: File[] = [];
    for (const f of Array.from(list)) {
      const ext = f.name.split(".").pop()?.toLowerCase();
      if (!ext || !EXTENSIONS.includes(ext)) rejected.push(`${f.name}: formato não suportado`);
      else if (f.size > MAX_BYTES) rejected.push(`${f.name}: maior que 5 MB`);
      else accepted.push(f);
    }
    const merged = [...files];
    for (const f of accepted) {
      if (!merged.some((m) => m.name === f.name && m.size === f.size)) merged.push(f);
    }
    if (merged.length > MAX_FILES) rejected.push(`Envie no máximo ${MAX_FILES} arquivos por vez.`);
    setFiles(merged.slice(0, MAX_FILES));
    if (rejected.length) setError(rejected.join(" · "));
    if (inputRef.current) inputRef.current.value = "";
  };

  return (
    <Card>
      <CardHeader>
        <div>
          <CardTitle>
            {isCard ? "Importar faturas do cartão" : "Enviar extrato ou fatura"}
          </CardTitle>
          <CardDescription>
            OFX (recomendado), CSV do Nubank e do Itaú (fatura) ou XLS/XLSX do Itaú. Você pode
            selecionar vários arquivos; nada é gravado antes da sua confirmação.
          </CardDescription>
        </div>
      </CardHeader>
      <form
        className="grid gap-4 md:grid-cols-[1fr_1fr_auto] md:items-end"
        onSubmit={(e) => {
          e.preventDefault();
          if (files.length === 0 || !accountId) {
            setError(!accountId ? "Selecione a conta ou o cartão." : "Selecione os arquivos.");
            return;
          }
          onUpload({
            accountId,
            files,
            invoiceDueDate: isCard && files.length === 1 && dueDate ? dueDate : undefined,
          });
        }}
      >
        <div className="flex flex-col gap-1.5">
          <Label htmlFor={ids.account}>Conta ou cartão</Label>
          <NativeSelect
            id={ids.account}
            value={accountId}
            onChange={(e) => setAccountId(e.target.value)}
          >
            {banks.length > 0 && (
              <optgroup label="Contas">
                {banks.map((a) => (
                  <option key={a.id} value={a.id}>
                    {accountLabel(a)}
                  </option>
                ))}
              </optgroup>
            )}
            {cards.length > 0 && (
              <optgroup label="Cartões de crédito">
                {cards.map((a) => (
                  <option key={a.id} value={a.id}>
                    {accountLabel(a)}
                  </option>
                ))}
              </optgroup>
            )}
          </NativeSelect>
        </div>
        {isCard && files.length <= 1 ? (
          <div className="flex flex-col gap-1.5">
            <Label htmlFor={ids.due}>Vencimento da fatura (opcional)</Label>
            <Input
              id={ids.due}
              type="date"
              value={dueDate}
              onChange={(e) => setDueDate(e.target.value)}
              aria-describedby={`${ids.due}-hint`}
            />
            <p id={`${ids.due}-hint`} className="text-xs text-muted-foreground">
              Detectado pelo arquivo (ex.: fatura-20250611.csv ou a planilha da fatura).
            </p>
          </div>
        ) : isCard ? (
          <p className="text-xs text-muted-foreground md:pb-2">
            Com vários arquivos, o vencimento de cada fatura é detectado pelo próprio arquivo.
          </p>
        ) : (
          <div className="hidden md:block" />
        )}
        <Button type="submit" disabled={pending || files.length === 0} className="md:mb-[1px]">
          <FileUp />{" "}
          {pending
            ? "Processando…"
            : files.length > 1
              ? `Pré-visualizar ${files.length} arquivos`
              : "Pré-visualizar"}
        </Button>

        <div className="space-y-3 md:col-span-3">
          <label
            htmlFor={ids.file}
            onDragOver={(e) => {
              e.preventDefault();
              setDragging(true);
            }}
            onDragLeave={() => setDragging(false)}
            onDrop={(e) => {
              e.preventDefault();
              setDragging(false);
              pick(e.dataTransfer.files);
            }}
            className={cn(
              "flex cursor-pointer flex-col items-center justify-center gap-2 rounded-2xl border-2 border-dashed px-6 py-10 text-center transition-colors",
              "focus-within:ring-2 focus-within:ring-ring hover:bg-muted/50",
              dragging && "border-primary bg-primary/5",
            )}
          >
            <UploadCloud className="size-9 text-primary" aria-hidden="true" />
            <span className="font-medium">
              {files.length > 0
                ? "Adicionar mais arquivos"
                : "Arraste os arquivos aqui ou clique para escolher"}
            </span>
            <span className="text-sm text-muted-foreground">
              Até {MAX_FILES} arquivos, 5 MB cada
            </span>
            <input
              ref={inputRef}
              id={ids.file}
              type="file"
              multiple
              accept={ACCEPT}
              className="sr-only"
              onChange={(e) => pick(e.target.files)}
            />
          </label>
          {files.length > 0 && (
            <ul className="flex flex-wrap gap-2" aria-label="Arquivos selecionados">
              {files.map((f) => (
                <li
                  key={`${f.name}-${f.size}`}
                  className="flex items-center gap-1.5 rounded-full border bg-muted/40 py-1 pr-1 pl-3 text-sm"
                >
                  <FileText className="size-3.5 text-muted-foreground" aria-hidden="true" />
                  <span className="max-w-56 truncate">{f.name}</span>
                  <Button
                    type="button"
                    variant="ghost"
                    size="icon-sm"
                    className="size-6"
                    aria-label={`Remover ${f.name}`}
                    onClick={() => setFiles((prev) => prev.filter((p) => p !== f))}
                  >
                    <X />
                  </Button>
                </li>
              ))}
            </ul>
          )}
          {error && (
            <p role="alert" className="text-sm text-destructive">
              {error}
            </p>
          )}
        </div>
      </form>
    </Card>
  );
}
