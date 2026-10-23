"use client";

import { useCallback, useSyncExternalStore } from "react";

const STORAGE_KEY = "fc.hideValues";

// Fallback em memoria quando o localStorage esta indisponivel (modo privado, bloqueado).
let memoryValue = false;
const listeners = new Set<() => void>();

function read(): boolean {
  try {
    const stored = window.localStorage.getItem(STORAGE_KEY);
    return stored === null ? memoryValue : stored === "1";
  } catch {
    return memoryValue;
  }
}

function write(value: boolean) {
  memoryValue = value;
  try {
    window.localStorage.setItem(STORAGE_KEY, value ? "1" : "0");
  } catch {
    // ignora: o valor em memoria ja foi atualizado
  }
  listeners.forEach((l) => l());
}

function subscribe(listener: () => void) {
  listeners.add(listener);
  window.addEventListener("storage", listener);
  return () => {
    listeners.delete(listener);
    window.removeEventListener("storage", listener);
  };
}

/** Mantido por compatibilidade com a arvore de providers; o estado vive no store acima. */
export function PrivacyProvider({ children }: { children: React.ReactNode }) {
  return <>{children}</>;
}

/** Estado do botao "ocultar valores", lembrado por navegador e sincronizado entre abas. */
export function usePrivacy(): { hidden: boolean; toggle: () => void } {
  const hidden = useSyncExternalStore(subscribe, read, () => false);
  const toggle = useCallback(() => write(!read()), []);
  return { hidden, toggle };
}
