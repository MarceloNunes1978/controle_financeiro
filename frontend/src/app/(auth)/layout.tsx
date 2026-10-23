"use client";

import { Wallet } from "lucide-react";
import { useRouter } from "next/navigation";
import { useEffect } from "react";
import { useAuth } from "@/lib/auth-context";

export default function AuthLayout({ children }: { children: React.ReactNode }) {
  const { status } = useAuth();
  const router = useRouter();

  useEffect(() => {
    if (status === "authenticated") router.replace("/dashboard");
  }, [status, router]);

  return (
    <div className="grid min-h-dvh lg:grid-cols-2">
      <div className="hidden flex-col justify-between bg-sidebar p-10 text-sidebar-foreground lg:flex">
        <div className="flex items-center gap-2.5">
          <span className="flex size-10 items-center justify-center rounded-xl bg-sidebar-foreground/15">
            <Wallet className="size-5" aria-hidden="true" />
          </span>
          <span className="text-lg font-semibold">Finanças</span>
        </div>
        <div className="max-w-md space-y-4">
          <h2 className="text-3xl leading-tight font-semibold">
            Todas as suas contas e cartões em um só lugar.
          </h2>
          <p className="text-sidebar-muted">
            Importe extratos, classifique gastos automaticamente, acompanhe orçamentos e receba
            alertas antes de estourar o limite.
          </p>
        </div>
        <p className="text-sm text-sidebar-muted">Seus dados ficam apenas no seu servidor.</p>
      </div>
      <div className="flex items-center justify-center px-4 py-10 sm:px-8">
        <div className="w-full max-w-sm">{children}</div>
      </div>
    </div>
  );
}
