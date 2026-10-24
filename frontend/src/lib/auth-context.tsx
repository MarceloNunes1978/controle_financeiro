"use client";

import { useQueryClient } from "@tanstack/react-query";
import { useRouter } from "next/navigation";
import { createContext, useCallback, useContext, useEffect, useMemo, useState } from "react";
import { authApi, type LoginInput, type RegisterInput } from "./api/auth";
import { onUnauthorized } from "./api/client";
import type { User, UserStatus } from "./api/types";

type AuthStatus = "loading" | "authenticated" | "unauthenticated";

interface AuthContextValue {
  status: AuthStatus;
  user: User | null;
  login: (input: LoginInput) => Promise<void>;
  /** Devolve a situacao do cadastro; se ja aprovado (admin), tambem entra. */
  register: (input: RegisterInput) => Promise<UserStatus>;
  logout: () => Promise<void>;
}

const AuthContext = createContext<AuthContextValue | null>(null);

export function AuthProvider({ children }: { children: React.ReactNode }) {
  const router = useRouter();
  const queryClient = useQueryClient();
  const [user, setUser] = useState<User | null>(null);
  const [status, setStatus] = useState<AuthStatus>("loading");

  // Restaura a sessao a partir do cookie de refresh ao abrir o app.
  useEffect(() => {
    let active = true;
    authApi
      .refresh()
      .then((u) => {
        if (!active) return;
        setUser(u);
        setStatus("authenticated");
      })
      .catch(() => active && setStatus("unauthenticated"));
    return () => {
      active = false;
    };
  }, []);

  useEffect(() => {
    onUnauthorized(() => {
      setUser(null);
      setStatus("unauthenticated");
      queryClient.clear();
    });
    return () => onUnauthorized(null);
  }, [queryClient]);

  const login = useCallback(async (input: LoginInput) => {
    setUser(await authApi.login(input));
    setStatus("authenticated");
  }, []);

  const register = useCallback(async (input: RegisterInput) => {
    const { status: registration } = await authApi.register(input);
    if (registration === "APPROVED") {
      setUser(await authApi.login({ email: input.email, password: input.password }));
      setStatus("authenticated");
    }
    return registration;
  }, []);

  const logout = useCallback(async () => {
    await authApi.logout().catch(() => undefined);
    queryClient.clear();
    setUser(null);
    setStatus("unauthenticated");
    router.replace("/login");
  }, [queryClient, router]);

  const value = useMemo(
    () => ({ status, user, login, register, logout }),
    [status, user, login, register, logout],
  );

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

export function useAuth(): AuthContextValue {
  const ctx = useContext(AuthContext);
  if (!ctx) throw new Error("useAuth deve ser usado dentro de AuthProvider");
  return ctx;
}
