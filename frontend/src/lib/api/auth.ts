import { api, setAccessToken } from "./client";
import type { AuthResponse, RegisterResult, User } from "./types";

export interface LoginInput {
  email: string;
  password: string;
}

export interface RegisterInput extends LoginInput {
  name: string;
}

async function authenticate(path: string, body: unknown): Promise<User> {
  const res = await api<AuthResponse>(path, { method: "POST", body, skipAuthRefresh: true });
  setAccessToken(res.accessToken);
  return res.user;
}

export const authApi = {
  login: (input: LoginInput) => authenticate("/auth/login", input),
  /** Nao autentica: o cadastro pode ficar aguardando aprovacao de um administrador. */
  register: (input: RegisterInput) =>
    api<RegisterResult>("/auth/register", { method: "POST", body: input, skipAuthRefresh: true }),
  refresh: async (): Promise<User> => {
    const res = await api<AuthResponse>("/auth/refresh", {
      method: "POST",
      skipAuthRefresh: true,
    });
    setAccessToken(res.accessToken);
    return res.user;
  },
  logout: async () => {
    try {
      await api<void>("/auth/logout", { method: "POST", skipAuthRefresh: true });
    } finally {
      setAccessToken(null);
    }
  },
};
