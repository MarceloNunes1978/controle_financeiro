"use client";

import { useQuery } from "@tanstack/react-query";
import { Mail, Monitor, Moon, Send, Sun, X } from "lucide-react";
import { useTheme } from "next-themes";
import { useState } from "react";
import { DataState } from "@/components/data-state";
import { PageHeader } from "@/components/page-header";
import { Button } from "@/components/ui/button";
import { Card, CardDescription, CardHeader, CardTitle } from "@/components/ui/card";
import { Input } from "@/components/ui/input";
import { Label } from "@/components/ui/label";
import { Switch } from "@/components/ui/switch";
import { useApiMutation } from "@/hooks/use-resources";
import { settingsApi } from "@/lib/api/resources";
import type { Settings } from "@/lib/api/types";
import { usePrivacy } from "@/lib/privacy-context";
import { cn } from "@/lib/utils";

const SETTINGS_KEY = ["settings"] as const;

function AlertsForm({ initial }: { initial: Settings }) {
  const [enabled, setEnabled] = useState(initial.alertsEnabled);
  const [email, setEmail] = useState(initial.alertEmail ?? "");
  const [thresholds, setThresholds] = useState<number[]>(initial.alertThresholds);
  const [newThreshold, setNewThreshold] = useState("");
  const [error, setError] = useState<string | null>(null);

  const save = useApiMutation(settingsApi.update, {
    invalidate: [SETTINGS_KEY],
    success: "Configurações salvas.",
  });
  const test = useApiMutation(settingsApi.testEmail, {
    invalidate: [],
    success: "E-mail de teste enviado. Confira sua caixa de entrada (ou o Mailpit).",
  });

  const addThreshold = () => {
    const n = Number(newThreshold);
    if (!Number.isInteger(n) || n < 1 || n > 500) {
      setError("Use um número inteiro entre 1 e 500.");
      return;
    }
    setError(null);
    setThresholds((prev) => [...new Set([...prev, n])].sort((a, b) => a - b));
    setNewThreshold("");
  };

  return (
    <form
      className="grid gap-5"
      onSubmit={(e) => {
        e.preventDefault();
        if (enabled && !email.trim()) return setError("Informe o e-mail para os alertas.");
        if (thresholds.length === 0) return setError("Mantenha ao menos um limiar.");
        setError(null);
        save.mutate({
          alertsEnabled: enabled,
          alertEmail: email.trim() || null,
          alertThresholds: thresholds,
        });
      }}
    >
      <div className="flex items-center justify-between gap-4">
        <div>
          <Label htmlFor="alerts-enabled">Alertas por e-mail</Label>
          <p className="text-sm text-muted-foreground">
            Avisamos quando um orçamento atingir os limiares abaixo (após cada importação e
            diariamente).
          </p>
        </div>
        <Switch id="alerts-enabled" checked={enabled} onCheckedChange={setEnabled} />
      </div>

      <div className="grid gap-1.5">
        <Label htmlFor="alert-email">E-mail de destino</Label>
        <Input
          id="alert-email"
          type="email"
          autoComplete="email"
          value={email}
          onChange={(e) => setEmail(e.target.value)}
          disabled={!enabled}
        />
      </div>

      <fieldset className="grid gap-2" disabled={!enabled}>
        <legend className="mb-1 text-sm font-medium">Limiares (% do limite)</legend>
        <ul className="flex flex-wrap gap-2">
          {thresholds.map((t) => (
            <li
              key={t}
              className="inline-flex items-center gap-1 rounded-full border bg-secondary py-1 pr-1 pl-3 text-sm font-medium"
            >
              {t}%
              <Button
                type="button"
                variant="ghost"
                size="icon-sm"
                className="size-6 rounded-full"
                aria-label={`Remover limiar ${t}%`}
                onClick={() => setThresholds((prev) => prev.filter((x) => x !== t))}
              >
                <X className="size-3" />
              </Button>
            </li>
          ))}
        </ul>
        <div className="flex gap-2">
          <Input
            aria-label="Novo limiar"
            inputMode="numeric"
            placeholder="ex.: 50"
            className="w-32"
            value={newThreshold}
            onChange={(e) => setNewThreshold(e.target.value)}
            onKeyDown={(e) => {
              if (e.key === "Enter") {
                e.preventDefault();
                addThreshold();
              }
            }}
          />
          <Button type="button" variant="outline" onClick={addThreshold}>
            Adicionar
          </Button>
        </div>
      </fieldset>

      {error && (
        <p role="alert" className="text-sm text-destructive">
          {error}
        </p>
      )}

      <div className="flex flex-col gap-2 sm:flex-row sm:justify-between">
        <Button
          type="button"
          variant="outline"
          disabled={!initial.alertEmail || test.isPending}
          onClick={() => test.mutate(undefined)}
        >
          <Send /> Enviar e-mail de teste
        </Button>
        <Button type="submit" disabled={save.isPending}>
          {save.isPending ? "Salvando…" : "Salvar"}
        </Button>
      </div>
    </form>
  );
}

function AppearanceCard() {
  const { theme, setTheme } = useTheme();
  const { hidden, toggle } = usePrivacy();
  const options = [
    { value: "light", label: "Claro", icon: Sun },
    { value: "dark", label: "Escuro", icon: Moon },
    { value: "system", label: "Sistema", icon: Monitor },
  ];
  return (
    <Card>
      <CardHeader>
        <div>
          <CardTitle>Aparência e privacidade</CardTitle>
          <CardDescription>Preferências salvas neste navegador.</CardDescription>
        </div>
      </CardHeader>
      <div role="radiogroup" aria-label="Tema" className="grid grid-cols-3 gap-2">
        {options.map(({ value, label, icon: Icon }) => (
          <button
            key={value}
            type="button"
            role="radio"
            aria-checked={theme === value}
            onClick={() => setTheme(value)}
            className={cn(
              "flex flex-col items-center gap-2 rounded-xl border p-3 text-sm transition-colors outline-none focus-visible:ring-2 focus-visible:ring-ring",
              theme === value ? "border-primary bg-primary/5 font-medium" : "hover:bg-muted",
            )}
          >
            <Icon className="size-5" aria-hidden="true" />
            {label}
          </button>
        ))}
      </div>
      <div className="flex items-center justify-between gap-4">
        <div>
          <Label htmlFor="hide-values">Ocultar valores</Label>
          <p className="text-sm text-muted-foreground">
            Esconde saldos e valores na tela (também pelo ícone de olho no topo).
          </p>
        </div>
        <Switch id="hide-values" checked={hidden} onCheckedChange={toggle} />
      </div>
    </Card>
  );
}

export default function SettingsPage() {
  const settings = useQuery({ queryKey: SETTINGS_KEY, queryFn: settingsApi.get });
  return (
    <>
      <PageHeader title="Configurações" description="Alertas, aparência e privacidade." />
      <div className="grid gap-4 lg:grid-cols-2">
        <Card>
          <CardHeader>
            <div>
              <CardTitle className="flex items-center gap-2">
                <Mail className="size-4" /> Alertas de orçamento
              </CardTitle>
              <CardDescription>
                Cada alerta é enviado uma única vez por mês e limiar.
              </CardDescription>
            </div>
          </CardHeader>
          <DataState {...settings} onRetry={() => void settings.refetch()}>
            {(data) => <AlertsForm initial={data} />}
          </DataState>
        </Card>
        <AppearanceCard />
      </div>
    </>
  );
}
