"use client";

import { zodResolver } from "@hookform/resolvers/zod";
import { MailCheck } from "lucide-react";
import Link from "next/link";
import { useRouter } from "next/navigation";
import { useState } from "react";
import { useForm } from "react-hook-form";
import { z } from "zod";
import { FormField } from "@/components/form-field";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { ApiError } from "@/lib/api/client";
import { useAuth } from "@/lib/auth-context";

const schema = z
  .object({
    name: z.string().trim().min(1, "Informe seu nome").max(120),
    email: z.email("Informe um e-mail válido"),
    password: z.string().min(8, "Use pelo menos 8 caracteres").max(72),
    confirm: z.string(),
  })
  .refine((v) => v.password === v.confirm, {
    path: ["confirm"],
    message: "As senhas não conferem",
  });
type FormValues = z.infer<typeof schema>;

export default function RegisterPage() {
  const { register: registerUser } = useAuth();
  const router = useRouter();
  const [formError, setFormError] = useState<string | null>(null);
  const [pending, setPending] = useState(false);
  const {
    register,
    handleSubmit,
    formState: { errors, isSubmitting },
  } = useForm<FormValues>({ resolver: zodResolver(schema) });

  const onSubmit = handleSubmit(async ({ name, email, password }) => {
    setFormError(null);
    try {
      const status = await registerUser({ name, email, password });
      if (status === "APPROVED") router.replace("/accounts");
      else setPending(true);
    } catch (e) {
      setFormError(e instanceof ApiError ? e.message : "Não foi possível criar a conta.");
    }
  });

  if (pending) {
    return (
      <div className="space-y-6 text-center" role="status">
        <MailCheck className="mx-auto size-10 text-primary" aria-hidden="true" />
        <div className="space-y-2">
          <h1 className="text-2xl font-semibold">Cadastro enviado</h1>
          <p className="text-sm text-muted-foreground">
            Um administrador precisa aprovar seu acesso. Você receberá um e-mail assim que ele for
            liberado.
          </p>
        </div>
        <Button asChild variant="outline" className="w-full">
          <Link href="/login">Voltar para o login</Link>
        </Button>
      </div>
    );
  }

  return (
    <div className="space-y-6">
      <div className="space-y-1">
        <h1 className="text-2xl font-semibold">Criar conta</h1>
        <p className="text-sm text-muted-foreground">
          Depois do cadastro, um administrador libera seu acesso.
        </p>
      </div>
      <form onSubmit={onSubmit} className="space-y-4" noValidate>
        <FormField label="Nome" error={errors.name?.message}>
          {(a11y) => <Input autoComplete="name" {...a11y} {...register("name")} />}
        </FormField>
        <FormField label="E-mail" error={errors.email?.message}>
          {(a11y) => <Input type="email" autoComplete="email" {...a11y} {...register("email")} />}
        </FormField>
        <FormField label="Senha" error={errors.password?.message}>
          {(a11y) => (
            <Input
              type="password"
              autoComplete="new-password"
              {...a11y}
              {...register("password")}
            />
          )}
        </FormField>
        <FormField label="Confirmar senha" error={errors.confirm?.message}>
          {(a11y) => (
            <Input type="password" autoComplete="new-password" {...a11y} {...register("confirm")} />
          )}
        </FormField>
        {formError && (
          <p role="alert" className="text-sm text-destructive">
            {formError}
          </p>
        )}
        <Button type="submit" className="w-full" disabled={isSubmitting}>
          {isSubmitting ? "Criando…" : "Criar conta"}
        </Button>
      </form>
      <p className="text-center text-sm text-muted-foreground">
        Já tem conta?{" "}
        <Link href="/login" className="font-medium text-primary hover:underline">
          Entrar
        </Link>
      </p>
    </div>
  );
}
