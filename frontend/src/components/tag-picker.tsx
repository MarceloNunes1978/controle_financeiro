"use client";

import { ChevronDown } from "lucide-react";
import { useId } from "react";
import { Button } from "@/components/ui/button";
import { Checkbox } from "@/components/ui/checkbox";
import { Popover, PopoverContent, PopoverTrigger } from "@/components/ui/popover";
import type { Tag } from "@/lib/api/types";
import { cn } from "@/lib/utils";

/** Selecao multipla de tags em popover com checkboxes (acessivel por teclado). */
export function TagPicker({
  tags,
  value,
  onChange,
  placeholder = "Nenhuma tag",
  className,
  id,
}: {
  tags: Tag[];
  value: string[];
  onChange: (value: string[]) => void;
  placeholder?: string;
  className?: string;
  id?: string;
}) {
  const baseId = useId();
  const selected = tags.filter((t) => value.includes(t.id));
  const toggle = (tagId: string) =>
    onChange(value.includes(tagId) ? value.filter((v) => v !== tagId) : [...value, tagId]);

  return (
    <Popover>
      <PopoverTrigger asChild>
        <Button
          id={id}
          type="button"
          variant="outline"
          className={cn("w-full justify-between font-normal", className)}
        >
          <span className={cn("truncate", !selected.length && "text-muted-foreground")}>
            {selected.length ? selected.map((t) => `#${t.name}`).join(", ") : placeholder}
          </span>
          <ChevronDown className="text-muted-foreground" />
        </Button>
      </PopoverTrigger>
      <PopoverContent>
        {tags.length === 0 ? (
          <p className="text-sm text-muted-foreground">
            Nenhuma tag cadastrada. Crie em Categorias & Tags.
          </p>
        ) : (
          <ul className="max-h-64 space-y-1 overflow-y-auto">
            {tags.map((t) => {
              const checkboxId = `${baseId}-${t.id}`;
              return (
                <li
                  key={t.id}
                  className="flex items-center gap-2 rounded-lg px-2 py-1.5 hover:bg-muted"
                >
                  <Checkbox
                    id={checkboxId}
                    checked={value.includes(t.id)}
                    onCheckedChange={() => toggle(t.id)}
                  />
                  <label htmlFor={checkboxId} className="flex flex-1 items-center gap-2 text-sm">
                    <span
                      className="size-2 rounded-full"
                      style={{ backgroundColor: t.color }}
                      aria-hidden="true"
                    />
                    #{t.name}
                  </label>
                </li>
              );
            })}
          </ul>
        )}
      </PopoverContent>
    </Popover>
  );
}
