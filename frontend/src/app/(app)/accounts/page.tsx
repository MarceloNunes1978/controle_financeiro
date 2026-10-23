"use client";

import {
  CreditCard,
  FileUp,
  Landmark,
  MoreVertical,
  Pencil,
  Plus,
  Power,
  Trash2,
} from "lucide-react";
import Link from "next/link";
import { useState } from "react";
import { BankBadge } from "@/components/bank-badge";
import { ConfirmDialog } from "@/components/confirm-dialog";
import { DataState } from "@/components/data-state";
import { PageHeader } from "@/components/page-header";
import { Badge } from "@/components/ui/badge";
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
  DropdownMenu,
  DropdownMenuContent,
  DropdownMenuItem,
  DropdownMenuTrigger,
} from "@/components/ui/dropdown-menu";
import { queryKeys, useAccounts, useApiMutation } from "@/hooks/use-resources";
import { accountsApi } from "@/lib/api/resources";
import { ACCOUNT_TYPE_LABEL, type Account, type AccountInput } from "@/lib/api/types";
import { cn } from "@/lib/utils";
import { AccountForm } from "./account-form";

type Editing = { kind: "bank" | "card"; account?: Account; parentId?: string };

function accountDetails(a: Account): string {
  if (a.type === "CREDIT_CARD") {
    const parts = [a.cardLastDigits ? `final ${a.cardLastDigits}` : null];
    if (a.closingDay && a.dueDay) parts.push(`fecha dia ${a.closingDay}, vence dia ${a.dueDay}`);
    return parts.filter(Boolean).join(" · ");
  }
  return [a.branch ? `ag. ${a.branch}` : null, a.accountNumber ? `cc ${a.accountNumber}` : null]
    .filter(Boolean)
    .join(" · ");
}

function AccountActions({
  account,
  onEdit,
  onToggle,
  onAddCard,
  onRemove,
}: {
  account: Account;
  onEdit: () => void;
  onToggle: () => void;
  onAddCard?: () => void;
  onRemove: () => void;
}) {
  const [confirming, setConfirming] = useState(false);
  const isCard = account.type === "CREDIT_CARD";
  return (
    <>
      <DropdownMenu>
        <DropdownMenuTrigger asChild>
          <Button variant="ghost" size="icon-sm" aria-label={`Ações de ${account.nickname}`}>
            <MoreVertical />
          </Button>
        </DropdownMenuTrigger>
        <DropdownMenuContent align="end">
          <DropdownMenuItem onSelect={onEdit}>
            <Pencil /> Editar
          </DropdownMenuItem>
          {onAddCard && (
            <DropdownMenuItem onSelect={onAddCard}>
              <CreditCard /> Adicionar cartão
            </DropdownMenuItem>
          )}
          <DropdownMenuItem onSelect={onToggle}>
            <Power /> {account.active ? "Desativar" : "Reativar"}
          </DropdownMenuItem>
          <DropdownMenuItem onSelect={() => setConfirming(true)}>
            <Trash2 /> Excluir
          </DropdownMenuItem>
        </DropdownMenuContent>
      </DropdownMenu>
      <ConfirmDialog
        open={confirming}
        onOpenChange={setConfirming}
        title={isCard ? "Excluir cartão?" : "Excluir conta?"}
        description={
          isCard
            ? `“${account.nickname}” será excluído. Cartões com transações não podem ser excluídos; desative-os.`
            : `“${account.nickname}” será excluída. Contas com cartões vinculados ou com transações não podem ser excluídas.`
        }
        confirmLabel="Excluir"
        onConfirm={onRemove}
      />
    </>
  );
}

function CardRow({
  card,
  actions,
}: {
  card: Account;
  actions: (a: Account, extra?: { onAddCard?: () => void }) => React.ReactNode;
}) {
  return (
    <li
      className={cn(
        "flex flex-wrap items-center gap-3 rounded-xl border bg-muted/30 p-3",
        !card.active && "opacity-60",
      )}
    >
      <CreditCard className="size-5 shrink-0 text-primary" aria-hidden="true" />
      <div className="min-w-0 flex-1">
        <p className="truncate font-medium">{card.nickname}</p>
        <p className="truncate text-xs text-muted-foreground">{accountDetails(card) || "—"}</p>
      </div>
      {!card.active && <Badge variant="muted">Inativo</Badge>}
      {card.active && (
        <Button asChild variant="outline" size="sm">
          <Link href={`/import?accountId=${card.id}`}>
            <FileUp /> Importar faturas
          </Link>
        </Button>
      )}
      {actions(card)}
    </li>
  );
}

export default function AccountsPage() {
  const accounts = useAccounts();
  const [editing, setEditing] = useState<Editing | null>(null);

  const invalidate = [queryKeys.accounts, queryKeys.transactions(), queryKeys.dashboard];
  const save = useApiMutation(
    ({ id, input }: { id?: string; input: AccountInput }) =>
      id ? accountsApi.update(id, input) : accountsApi.create(input),
    {
      invalidate,
      success: (a) => (a.type === "CREDIT_CARD" ? "Cartão salvo." : "Conta salva."),
      onSuccess: () => setEditing(null),
    },
  );
  const toggle = useApiMutation(
    (a: Account) => accountsApi.update(a.id, { ...a, active: !a.active }),
    { invalidate, success: (a) => (a.active ? "Reativado." : "Desativado.") },
  );
  const remove = useApiMutation(accountsApi.remove, { invalidate, success: "Excluído." });

  const actions = (a: Account, extra?: { onAddCard?: () => void }) => (
    <AccountActions
      account={a}
      onEdit={() => setEditing({ kind: a.type === "CREDIT_CARD" ? "card" : "bank", account: a })}
      onToggle={() => toggle.mutate(a)}
      onAddCard={extra?.onAddCard}
      onRemove={() => remove.mutate(a.id)}
    />
  );

  const bankAccounts = (accounts.data ?? []).filter((a) => a.type === "CHECKING");
  const editingAccount = editing?.account;

  return (
    <>
      <PageHeader
        title="Contas e cartões"
        description="Cadastre a conta do banco e, nela, os cartões de crédito. Pelo cartão você importa as faturas."
        actions={
          <Button onClick={() => setEditing({ kind: "bank" })}>
            <Plus /> Nova conta
          </Button>
        }
      />

      <DataState
        {...accounts}
        isEmpty={(d) => d.length === 0}
        onRetry={() => void accounts.refetch()}
        emptyTitle="Nenhuma conta cadastrada"
        emptyDescription="Comece cadastrando a conta do banco. Depois adicione os cartões de crédito dela."
        emptyAction={
          <Button onClick={() => setEditing({ kind: "bank" })}>
            <Plus /> Cadastrar conta
          </Button>
        }
      >
        {(list) => {
          const banks = list.filter((a) => a.type === "CHECKING");
          const cardsOf = (id: string) =>
            list.filter((a) => a.type === "CREDIT_CARD" && a.parentAccountId === id);
          const orphanCards = list.filter(
            (a) =>
              a.type === "CREDIT_CARD" &&
              (!a.parentAccountId || !banks.some((b) => b.id === a.parentAccountId)),
          );
          return (
            <div className="space-y-6">
              <div className="grid gap-4 lg:grid-cols-2">
                {banks.map((bank) => {
                  const cards = cardsOf(bank.id);
                  const addCard = () => setEditing({ kind: "card", parentId: bank.id });
                  return (
                    <Card key={bank.id} className={bank.active ? undefined : "opacity-60"}>
                      <div className="flex items-start gap-3">
                        <BankBadge bank={bank.bank} />
                        <div className="min-w-0 flex-1">
                          <p className="truncate font-semibold">{bank.nickname}</p>
                          <p className="flex items-center gap-1.5 text-sm text-muted-foreground">
                            <Landmark className="size-3.5" />
                            {ACCOUNT_TYPE_LABEL[bank.type]}
                            {accountDetails(bank) && ` · ${accountDetails(bank)}`}
                          </p>
                        </div>
                        {!bank.active && <Badge variant="muted">Inativa</Badge>}
                        {actions(bank, { onAddCard: addCard })}
                      </div>

                      <section aria-label={`Cartões de ${bank.nickname}`} className="space-y-2">
                        <h3 className="text-sm font-medium text-muted-foreground">
                          Cartões de crédito
                        </h3>
                        {cards.length > 0 ? (
                          <ul className="space-y-2">
                            {cards.map((c) => (
                              <CardRow key={c.id} card={c} actions={actions} />
                            ))}
                          </ul>
                        ) : (
                          <p className="text-sm text-muted-foreground">
                            Nenhum cartão cadastrado nesta conta.
                          </p>
                        )}
                        <Button variant="outline" size="sm" onClick={addCard}>
                          <Plus /> Adicionar cartão
                        </Button>
                      </section>
                    </Card>
                  );
                })}
              </div>

              {orphanCards.length > 0 && (
                <Card>
                  <div>
                    <h2 className="font-semibold">Cartões sem conta vinculada</h2>
                    <p className="text-sm text-muted-foreground">
                      Edite o cartão para vinculá-lo à conta do banco que o emitiu.
                    </p>
                  </div>
                  <ul className="space-y-2">
                    {orphanCards.map((c) => (
                      <CardRow key={c.id} card={c} actions={actions} />
                    ))}
                  </ul>
                </Card>
              )}
            </div>
          );
        }}
      </DataState>

      <Dialog open={editing !== null} onOpenChange={(open) => !open && setEditing(null)}>
        <DialogContent>
          <DialogHeader>
            <DialogTitle>
              {editing?.kind === "card"
                ? editingAccount
                  ? "Editar cartão"
                  : "Novo cartão de crédito"
                : editingAccount
                  ? "Editar conta"
                  : "Nova conta"}
            </DialogTitle>
            <DialogDescription>
              {editing?.kind === "card"
                ? "Os dias de fechamento e vencimento definem o mês de cada fatura."
                : "A conta corrente do banco. Os cartões de crédito são cadastrados dentro dela."}
            </DialogDescription>
          </DialogHeader>
          {editing !== null && (
            <AccountForm
              kind={editing.kind}
              account={editingAccount}
              bankAccounts={bankAccounts}
              defaultParentId={editing.parentId}
              submitting={save.isPending}
              onCancel={() => setEditing(null)}
              onSubmit={(input) => save.mutate({ id: editingAccount?.id, input })}
            />
          )}
        </DialogContent>
      </Dialog>
    </>
  );
}
