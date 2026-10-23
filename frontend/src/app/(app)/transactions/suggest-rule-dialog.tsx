"use client";

import { Wand2 } from "lucide-react";
import { useState } from "react";
import { Button } from "@/components/ui/button";
import {
  Dialog,
  DialogContent,
  DialogDescription,
  DialogFooter,
  DialogHeader,
  DialogTitle,
} from "@/components/ui/dialog";
import { Input } from "@/components/ui/input";
import { Label } from "@/components/ui/label";
import { queryKeys, useApiMutation } from "@/hooks/use-resources";
import { rulesApi } from "@/lib/api/resources";
import type { Transaction } from "@/lib/api/types";
import { suggestPattern } from "@/lib/rule-suggestion";

export interface RuleSuggestion {
  transaction: Transaction;
}

/** Apos uma classificacao manual, oferece criar uma regra para as proximas importacoes. */
export function SuggestRuleDialog({
  suggestion,
  onClose,
}: {
  suggestion: RuleSuggestion | null;
  onClose: () => void;
}) {
  return (
    <Dialog open={suggestion !== null} onOpenChange={(open) => !open && onClose()}>
      <DialogContent>
        {suggestion && (
          <SuggestRuleForm
            key={suggestion.transaction.id}
            suggestion={suggestion}
            onClose={onClose}
          />
        )}
      </DialogContent>
    </Dialog>
  );
}

function SuggestRuleForm({
  suggestion,
  onClose,
}: {
  suggestion: RuleSuggestion;
  onClose: () => void;
}) {
  const t = suggestion.transaction;
  const [pattern, setPattern] = useState(() => suggestPattern(t.description));
  const [applyExisting, setApplyExisting] = useState(true);

  const create = useApiMutation(
    async () => {
      const rule = await rulesApi.create({
        pattern,
        matchType: "CONTAINS",
        categoryId: t.category?.id ?? null,
        tagIds: t.tags.map((tag) => tag.id),
      });
      if (applyExisting) {
        return rulesApi.reapply({ onlyUncategorized: true, ruleId: rule.id });
      }
      return null;
    },
    {
      invalidate: [queryKeys.rules, queryKeys.transactions(), queryKeys.dashboard],
      success: (r) => (r ? `Regra criada e aplicada a ${r.updated} transações.` : "Regra criada."),
      onSuccess: onClose,
    },
  );

  return (
    <>
      <DialogHeader>
        <DialogTitle className="flex items-center gap-2">
          <Wand2 className="size-5 text-primary" /> Criar regra automática?
        </DialogTitle>
        <DialogDescription>
          Próximas transações cuja descrição contenha o texto abaixo serão classificadas como{" "}
          <strong className="text-foreground">{t.category?.name}</strong>
          {t.tags.length > 0 && <> com as tags {t.tags.map((x) => `#${x.name}`).join(", ")}</>}.
        </DialogDescription>
      </DialogHeader>
      <div className="grid gap-2">
        <Label htmlFor="rule-pattern">Descrição contém</Label>
        <Input id="rule-pattern" value={pattern} onChange={(e) => setPattern(e.target.value)} />
        <p className="text-xs text-muted-foreground">Original: “{t.description}”</p>
      </div>
      <label className="flex items-center gap-2 text-sm">
        <input
          type="checkbox"
          className="size-4 accent-primary"
          checked={applyExisting}
          onChange={(e) => setApplyExisting(e.target.checked)}
        />
        Aplicar também às transações existentes sem categoria
      </label>
      <DialogFooter>
        <Button variant="outline" onClick={onClose}>
          Agora não
        </Button>
        <Button
          disabled={!pattern.trim() || create.isPending}
          onClick={() => create.mutate(undefined)}
        >
          {create.isPending ? "Criando…" : "Criar regra"}
        </Button>
      </DialogFooter>
    </>
  );
}
