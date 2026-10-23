import { cn } from "@/lib/utils";

const BANKS: Record<string, { initials: string; label: string; className: string }> = {
  NUBANK: { initials: "NU", label: "Nubank", className: "bg-chart-5/15 text-chart-5" },
  ITAU: { initials: "IT", label: "Itaú", className: "bg-chart-6/15 text-chart-6" },
};

/** Badge generico com as iniciais do banco (sem logos ou cores de marca). */
export function BankBadge({ bank, className }: { bank: string; className?: string }) {
  const info = BANKS[bank] ?? { initials: bank.slice(0, 2), label: bank, className: "bg-muted" };
  return (
    <span
      className={cn(
        "inline-flex size-9 shrink-0 items-center justify-center rounded-xl text-xs font-bold tracking-wide",
        info.className,
        className,
      )}
      title={info.label}
      aria-label={info.label}
    >
      {info.initials}
    </span>
  );
}
