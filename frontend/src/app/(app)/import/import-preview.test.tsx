import { render, screen, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { describe, expect, it, vi } from "vitest";
import type { Category, ImportPreview as Preview } from "@/lib/api/types";
import { ImportPreview } from "./import-preview";

const categories: Category[] = [
  {
    id: "food",
    name: "Alimentação",
    type: "EXPENSE",
    parentId: null,
    color: "#E76F51",
    icon: "utensils",
  },
  {
    id: "rest",
    name: "Restaurantes",
    type: "EXPENSE",
    parentId: "food",
    color: "#E76F51",
    icon: "utensils",
  },
];

const preview: Preview = {
  id: "batch-1",
  accountId: "acc-1",
  accountNickname: "Itaú 3345",
  fileName: "fatura-20250611.csv",
  format: "CSV",
  status: "PREVIEW",
  invoiceDueDate: "2025-06-11",
  summary: { total: 4, toImport: 2, duplicates: 1, errors: 1 },
  items: [
    item({ id: "i1", description: "DMARIA RESTAURANTE", amount: "-20.90" }),
    item({
      id: "i2",
      description: "224 - BF BOULEVARD",
      amount: "-328.98",
      installmentNumber: 9,
      installmentTotal: 10,
    }),
    item({ id: "i3", description: "UBER TRIP", amount: "-7.24", duplicate: true }),
    item({ id: "i4", description: null, amount: null, errorMessage: "valor inválido: abc" }),
  ],
};

function item(overrides: Partial<Preview["items"][number]>): Preview["items"][number] {
  return {
    id: "x",
    lineNumber: 1,
    transactionDate: "2025-06-01",
    competenceDate: "2025-06-11",
    description: "x",
    originalDescription: overrides.description ?? "linha com erro",
    amount: "-1.00",
    kind: "EXPENSE",
    categoryId: null,
    tagIds: [],
    installmentNumber: null,
    installmentTotal: null,
    duplicate: false,
    errorMessage: null,
    ...overrides,
  };
}

function setup() {
  const onConfirm = vi.fn();
  render(
    <ImportPreview
      preview={preview}
      isCreditCard
      categories={categories}
      tags={[]}
      pending={false}
      onConfirm={onConfirm}
      onCancel={vi.fn()}
    />,
  );
  return { onConfirm, user: userEvent.setup() };
}

describe("ImportPreview", () => {
  it("mostra resumo, parcelas e vencimento detectado", () => {
    setup();
    expect(screen.getByText("2 novas")).toBeInTheDocument();
    expect(screen.getByText("1 já importadas")).toBeInTheDocument();
    expect(screen.getByText("1 com erro")).toBeInTheDocument();
    expect(screen.getByText("Parcela 9/10")).toBeInTheDocument();
    expect(screen.getByLabelText(/Vencimento da fatura/)).toHaveValue("2025-06-11");
    expect(screen.getByRole("button", { name: "Importar 2 transações" })).toBeEnabled();
  });

  it("envia categoria ajustada e linhas puladas ao confirmar", async () => {
    const { onConfirm, user } = setup();
    const row = screen.getByText("DMARIA RESTAURANTE").closest("tr")!;
    await user.selectOptions(within(row).getByLabelText("Categoria"), "rest");
    await user.click(screen.getByRole("checkbox", { name: "Importar 224 - BF BOULEVARD" }));

    await user.click(screen.getByRole("button", { name: "Importar 1 transações" }));

    expect(onConfirm).toHaveBeenCalledWith(
      [
        { id: "i1", categoryId: "rest", kind: "EXPENSE", tagIds: [], skip: false },
        { id: "i2", categoryId: null, kind: "EXPENSE", tagIds: [], skip: true },
      ],
      "2025-06-11",
    );
  });

  it("transferencia interna nao leva categoria", async () => {
    const { onConfirm, user } = setup();
    const row = screen.getByText("DMARIA RESTAURANTE").closest("tr")!;
    await user.selectOptions(within(row).getByLabelText("Categoria"), "rest");
    await user.selectOptions(within(row).getByLabelText("Tipo"), "INTERNAL_TRANSFER");
    expect(within(row).getByText("Fora dos relatórios")).toBeInTheDocument();

    await user.click(screen.getByRole("button", { name: /Importar 2/ }));
    expect(onConfirm.mock.calls[0]![0][0]).toMatchObject({
      kind: "INTERNAL_TRANSFER",
      categoryId: null,
    });
  });

  it("exibe duplicadas e erros nas abas", async () => {
    const { user } = setup();
    await user.click(screen.getByRole("tab", { name: /Duplicadas/ }));
    expect(screen.getByText("UBER TRIP")).toBeInTheDocument();
    expect(screen.getByText(/já existe nesta conta/)).toBeInTheDocument();

    await user.click(screen.getByRole("tab", { name: /Erros/ }));
    expect(screen.getByText(/valor inválido: abc/)).toBeInTheDocument();
  });
});
