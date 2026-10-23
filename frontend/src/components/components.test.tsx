import { act, render, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { beforeEach, describe, expect, it } from "vitest";
import type { BudgetProgress } from "@/lib/api/types";
import { usePrivacy } from "@/lib/privacy-context";
import { BankBadge } from "./bank-badge";
import { BudgetBar, BudgetProgressItem, statusFor } from "./budget-progress";
import { DataState } from "./data-state";
import { MoneyValue } from "./money-value";
import { ApiError } from "@/lib/api/client";

function PrivacyToggle() {
  const { hidden, toggle } = usePrivacy();
  return <button onClick={toggle}>{hidden ? "mostrar" : "ocultar"}</button>;
}

beforeEach(() => {
  window.localStorage.clear();
});

describe("MoneyValue", () => {
  it("colore positivos de verde e negativos de vermelho, com sinal", () => {
    const { rerender } = render(<MoneyValue value="7000" signed />);
    const positive = screen.getByText(/7\.000,00/);
    expect(positive).toHaveClass("text-positive");
    expect(positive.textContent).toMatch(/^\+R\$/);

    rerender(<MoneyValue value="-14.97" signed />);
    expect(screen.getByText(/14,97/)).toHaveClass("text-negative");
  });

  it("oculta o valor quando o modo privacidade esta ligado", async () => {
    render(
      <>
        <PrivacyToggle />
        <MoneyValue value="1234.56" />
      </>,
    );
    expect(screen.getByText(/1\.234,56/)).toBeInTheDocument();

    await userEvent.click(screen.getByRole("button", { name: "ocultar" }));

    expect(screen.queryByText(/1\.234,56/)).not.toBeInTheDocument();
    expect(screen.getByLabelText("Valor oculto")).toBeInTheDocument();

    // volta ao normal para nao vazar estado entre testes
    await act(async () => {
      await userEvent.click(screen.getByRole("button", { name: "mostrar" }));
    });
  });
});

describe("BudgetBar", () => {
  it.each([
    [10, "OK", "bg-positive"],
    [69.9, "OK", "bg-positive"],
    [70, "WARNING", "bg-warning"],
    [99, "WARNING", "bg-warning"],
    [100, "EXCEEDED", "bg-negative"],
    [140, "EXCEEDED", "bg-negative"],
  ])("%s%% -> %s", (percent, status, className) => {
    expect(statusFor(percent)).toBe(status);
    const { container } = render(<BudgetBar percent={percent} label="Teste" />);
    const fill = container.querySelector("[data-status]");
    expect(fill).toHaveAttribute("data-status", status);
    expect(fill).toHaveClass(className);
  });

  it("expoe progresso acessivel e limita a barra a 100%", () => {
    render(<BudgetBar percent={140} label="Alimentação" />);
    const bar = screen.getByRole("progressbar", { name: "Alimentação" });
    expect(bar).toHaveAttribute("aria-valuenow", "100");
    expect(bar.getAttribute("aria-valuetext")).toMatch(/excedido/);
  });

  it("mostra quanto excedeu", () => {
    const budget: BudgetProgress = {
      id: "b1",
      categoryId: "c1",
      name: "Lazer",
      color: "#9B5DE5",
      icon: "party-popper",
      amount: "200.00",
      spent: "250.00",
      remaining: "-50.00",
      percent: "125.0",
      status: "EXCEEDED",
      active: true,
    };
    render(<BudgetProgressItem budget={budget} />);
    expect(screen.getByText(/Excedido em/)).toBeInTheDocument();
    expect(screen.getByText("125%")).toHaveClass("text-negative");
  });
});

describe("BankBadge", () => {
  it("usa iniciais genericas, sem marca", () => {
    render(<BankBadge bank="NUBANK" />);
    expect(screen.getByLabelText("Nubank")).toHaveTextContent("NU");
  });
});

describe("DataState", () => {
  const child = (d: string[]) => <p>{d.join(",")}</p>;

  it("mostra carregamento, erro, vazio e conteudo", () => {
    const { rerender } = render(
      <DataState isLoading error={null} data={undefined}>
        {child}
      </DataState>,
    );
    expect(screen.getByRole("status")).toBeInTheDocument();

    rerender(
      <DataState
        isLoading={false}
        error={new ApiError(500, { detail: "Falhou feio" })}
        data={undefined}
      >
        {child}
      </DataState>,
    );
    expect(screen.getByRole("alert")).toHaveTextContent("Falhou feio");

    rerender(
      <DataState
        isLoading={false}
        error={null}
        data={[]}
        isEmpty={(d) => d.length === 0}
        emptyTitle="Vazio"
      >
        {child}
      </DataState>,
    );
    expect(screen.getByText("Vazio")).toBeInTheDocument();

    rerender(
      <DataState isLoading={false} error={null} data={["a", "b"]}>
        {child}
      </DataState>,
    );
    expect(screen.getByText("a,b")).toBeInTheDocument();
  });
});
