"use client";

import { useQuery } from "@tanstack/react-query";
import { Check, ShieldCheck, X } from "lucide-react";
import { useState } from "react";
import { ConfirmDialog } from "@/components/confirm-dialog";
import { DataState, EmptyState } from "@/components/data-state";
import { PageHeader } from "@/components/page-header";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { Card } from "@/components/ui/card";
import { Tabs, TabsList, TabsTrigger } from "@/components/ui/tabs";
import { queryKeys, useApiMutation } from "@/hooks/use-resources";
import { adminUsersApi } from "@/lib/api/resources";
import type { AdminUser, UserStatus } from "@/lib/api/types";
import { useAuth } from "@/lib/auth-context";
import { formatDate } from "@/lib/format";

const TABS: { value: UserStatus; label: string; empty: string }[] = [
  { value: "PENDING", label: "Pendentes", empty: "Nenhum cadastro aguardando aprovação" },
  { value: "APPROVED", label: "Aprovados", empty: "Nenhum usuário aprovado" },
  { value: "REJECTED", label: "Bloqueados", empty: "Nenhum usuário bloqueado" },
];

export default function AdminUsersPage() {
  const { user } = useAuth();
  const [tab, setTab] = useState<UserStatus>("PENDING");
  const isAdmin = user?.role === "ADMIN";
  const users = useQuery({
    queryKey: [...queryKeys.adminUsers, tab],
    queryFn: () => adminUsersApi.list(tab),
    enabled: isAdmin,
  });

  const approve = useApiMutation(adminUsersApi.approve, {
    invalidate: [queryKeys.adminUsers],
    success: (u) => `${u.name} aprovado(a). Enviamos um e-mail avisando.`,
  });
  const reject = useApiMutation(adminUsersApi.reject, {
    invalidate: [queryKeys.adminUsers],
    success: (u) => `Acesso de ${u.name} bloqueado.`,
  });

  if (!isAdmin) {
    return (
      <EmptyState
        title="Acesso restrito"
        description="Somente administradores podem gerenciar usuários."
      />
    );
  }

  const current = TABS.find((t) => t.value === tab)!;

  return (
    <>
      <PageHeader
        title="Usuários"
        description="Novos cadastros só conseguem entrar depois de aprovados aqui."
      />

      <Tabs value={tab} onValueChange={(v) => setTab(v as UserStatus)} className="mb-4">
        <TabsList>
          {TABS.map((t) => (
            <TabsTrigger key={t.value} value={t.value}>
              {t.label}
            </TabsTrigger>
          ))}
        </TabsList>
      </Tabs>

      <DataState
        {...users}
        onRetry={() => void users.refetch()}
        isEmpty={(d) => d.length === 0}
        emptyTitle={current.empty}
      >
        {(list) => (
          <Card className="p-0 sm:p-0">
            <ul className="divide-y">
              {list.map((u) => (
                <UserRow
                  key={u.id}
                  user={u}
                  busy={approve.isPending || reject.isPending}
                  onApprove={() => approve.mutate(u.id)}
                  onReject={() => reject.mutate(u.id)}
                />
              ))}
            </ul>
          </Card>
        )}
      </DataState>
    </>
  );
}

function UserRow({
  user,
  busy,
  onApprove,
  onReject,
}: {
  user: AdminUser;
  busy: boolean;
  onApprove: () => void;
  onReject: () => void;
}) {
  const admin = user.role === "ADMIN";
  return (
    <li className="flex flex-col gap-3 p-4 sm:flex-row sm:items-center">
      <div className="min-w-0 flex-1">
        <p className="flex items-center gap-2 truncate font-medium">
          {user.name}
          {admin && (
            <Badge variant="outline">
              <ShieldCheck /> Admin
            </Badge>
          )}
        </p>
        <p className="truncate text-sm text-muted-foreground">{user.email}</p>
        <p className="text-xs text-muted-foreground">
          Cadastro em {formatDate(user.createdAt)}
          {user.reviewedAt && ` · revisado em ${formatDate(user.reviewedAt)}`}
        </p>
      </div>
      <div className="flex gap-2 self-end sm:self-auto">
        {user.status !== "APPROVED" && (
          <Button size="sm" onClick={onApprove} disabled={busy}>
            <Check /> Aprovar
          </Button>
        )}
        {user.status !== "REJECTED" && !admin && (
          <ConfirmDialog
            title={user.status === "PENDING" ? "Recusar cadastro?" : "Bloquear acesso?"}
            description={`${user.name} não conseguirá entrar e as sessões abertas serão encerradas. Você pode aprovar de novo depois.`}
            confirmLabel={user.status === "PENDING" ? "Recusar" : "Bloquear"}
            onConfirm={onReject}
            trigger={
              <Button size="sm" variant="outline" disabled={busy}>
                <X /> {user.status === "PENDING" ? "Recusar" : "Bloquear"}
              </Button>
            }
          />
        )}
      </div>
    </li>
  );
}
