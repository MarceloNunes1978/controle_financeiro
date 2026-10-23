/**
 * Cliente HTTP tipado. O access token fica apenas em memoria; o refresh token e um cookie
 * httpOnly enviado automaticamente para /api/auth/* (mesma origem, via rewrite do Next).
 */

export interface ProblemDetail {
  type?: string;
  title?: string;
  status?: number;
  detail?: string;
  errors?: Record<string, string>;
}

export class ApiError extends Error {
  constructor(
    readonly status: number,
    readonly problem: ProblemDetail,
  ) {
    super(problem.detail ?? problem.title ?? `Erro ${status}`);
    this.name = "ApiError";
  }
}

type QueryValue = string | number | boolean | null | undefined | readonly (string | number)[];

export interface RequestOptions {
  method?: "GET" | "POST" | "PUT" | "PATCH" | "DELETE";
  body?: unknown;
  query?: Record<string, QueryValue>;
  signal?: AbortSignal;
  /** Nao tenta renovar o token em caso de 401 (usado pelos endpoints de auth). */
  skipAuthRefresh?: boolean;
  /** Tipos aceitos na resposta; padrao JSON. Downloads precisam do tipo do arquivo. */
  accept?: string;
}

let accessToken: string | null = null;
let refreshInFlight: Promise<boolean> | null = null;
let unauthorizedHandler: (() => void) | null = null;

export function setAccessToken(token: string | null) {
  accessToken = token;
}

export function onUnauthorized(handler: (() => void) | null) {
  unauthorizedHandler = handler;
}

export function buildQuery(query?: Record<string, QueryValue>): string {
  if (!query) return "";
  const params = new URLSearchParams();
  for (const [key, value] of Object.entries(query)) {
    if (value === undefined || value === null || value === "") continue;
    if (Array.isArray(value)) {
      value.forEach((v) => params.append(key, String(v)));
    } else {
      params.append(key, String(value));
    }
  }
  const qs = params.toString();
  return qs ? `?${qs}` : "";
}

async function rawRequest(path: string, options: RequestOptions): Promise<Response> {
  const headers: Record<string, string> = {
    Accept: options.accept ?? "application/json, application/problem+json",
  };
  let body: BodyInit | undefined;
  if (options.body instanceof FormData) {
    body = options.body;
  } else if (options.body !== undefined) {
    headers["Content-Type"] = "application/json";
    body = JSON.stringify(options.body);
  }
  if (accessToken) headers.Authorization = `Bearer ${accessToken}`;

  return fetch(`/api${path}${buildQuery(options.query)}`, {
    method: options.method ?? "GET",
    headers,
    body,
    signal: options.signal,
    credentials: "same-origin",
  });
}

/** Renova o access token uma unica vez mesmo com varias requisicoes concorrentes. */
export function refreshAccessToken(): Promise<boolean> {
  refreshInFlight ??= (async () => {
    try {
      const res = await fetch("/api/auth/refresh", { method: "POST", credentials: "same-origin" });
      if (!res.ok) return false;
      const data = (await res.json()) as { accessToken: string };
      setAccessToken(data.accessToken);
      return true;
    } catch {
      return false;
    } finally {
      setTimeout(() => (refreshInFlight = null), 0);
    }
  })();
  return refreshInFlight;
}

async function toApiError(res: Response): Promise<ApiError> {
  let problem: ProblemDetail = { status: res.status };
  try {
    problem = { ...problem, ...((await res.json()) as ProblemDetail) };
  } catch {
    problem.detail = res.status >= 500 ? "Serviço indisponível. Tente novamente." : undefined;
  }
  return new ApiError(res.status, problem);
}

async function send(path: string, options: RequestOptions): Promise<Response> {
  let res = await rawRequest(path, options);
  if (res.status === 401 && !options.skipAuthRefresh) {
    const refreshed = await refreshAccessToken();
    if (refreshed) {
      res = await rawRequest(path, options);
    }
    if (res.status === 401) {
      setAccessToken(null);
      unauthorizedHandler?.();
    }
  }
  if (!res.ok) throw await toApiError(res);
  return res;
}

export async function api<T>(path: string, options: RequestOptions = {}): Promise<T> {
  const res = await send(path, options);
  if (res.status === 204) return undefined as T;
  const text = await res.text();
  return (text ? JSON.parse(text) : undefined) as T;
}

/** Baixa um arquivo (ex.: exportacao CSV) respeitando a autenticacao. */
export async function download(
  path: string,
  query?: RequestOptions["query"],
  accept = "text/csv, application/problem+json",
): Promise<void> {
  const res = await send(path, { query, accept });
  const blob = await res.blob();
  const disposition = res.headers.get("Content-Disposition") ?? "";
  const match = /filename="?([^";]+)"?/.exec(disposition);
  const url = URL.createObjectURL(blob);
  const a = document.createElement("a");
  a.href = url;
  a.download = match?.[1] ?? "export.csv";
  document.body.appendChild(a);
  a.click();
  a.remove();
  // revogar no mesmo tick pode cancelar o download (Firefox/Safari)
  setTimeout(() => URL.revokeObjectURL(url), 1000);
}
