import { render, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { describe, expect, it, vi } from "vitest";
import type { Account } from "@/lib/api/types";
import { UploadCard } from "./upload-card";

const base: Omit<Account, "id" | "type" | "nickname"> = {
  bank: "ITAU",
  branch: null,
  accountNumber: null,
  cardLastDigits: null,
  closingDay: null,
  dueDay: null,
  active: true,
  parentAccountId: null,
};
const accounts: Account[] = [
  { ...base, id: "cc", type: "CHECKING", nickname: "Itaú CC" },
  {
    ...base,
    id: "card",
    type: "CREDIT_CARD",
    nickname: "Itaú Personnalité",
    cardLastDigits: "1234",
    closingDay: 10,
    dueDay: 17,
    parentAccountId: "cc",
  },
];

const csv = (name: string) => new File(["data,lançamento,valor"], name, { type: "text/csv" });

describe("UploadCard", () => {
  it("pré-seleciona o cartão e envia vários arquivos de uma vez", async () => {
    const onUpload = vi.fn();
    render(
      <UploadCard
        accounts={accounts}
        initialAccountId="card"
        pending={false}
        onUpload={onUpload}
      />,
    );

    expect(screen.getByLabelText("Conta ou cartão")).toHaveValue("card");
    expect(screen.getByText("Importar faturas do cartão")).toBeInTheDocument();

    const input = screen.getByLabelText(/Arraste os arquivos/);
    await userEvent.upload(input, [csv("fatura-20250617.csv"), csv("fatura-20250717.csv")]);

    // com vários arquivos o vencimento manual some: cada arquivo informa o seu
    expect(screen.queryByLabelText(/Vencimento da fatura/)).not.toBeInTheDocument();
    await userEvent.click(screen.getByRole("button", { name: /Pré-visualizar 2 arquivos/ }));

    expect(onUpload).toHaveBeenCalledWith({
      accountId: "card",
      files: [expect.any(File), expect.any(File)],
      invoiceDueDate: undefined,
    });
    expect(onUpload.mock.calls[0]?.[0].files.map((f: File) => f.name)).toEqual([
      "fatura-20250617.csv",
      "fatura-20250717.csv",
    ]);
  });

  it("rejeita formatos não suportados e permite remover arquivos", async () => {
    render(<UploadCard accounts={accounts} pending={false} onUpload={vi.fn()} />);
    const input = screen.getByLabelText(/Arraste os arquivos/);
    await userEvent.upload(input, [csv("ok.csv"), new File(["x"], "fatura.pdf")], {
      applyAccept: false,
    });

    expect(screen.getByRole("alert")).toHaveTextContent("fatura.pdf: formato não suportado");
    expect(screen.getByText("ok.csv")).toBeInTheDocument();

    await userEvent.click(screen.getByRole("button", { name: "Remover ok.csv" }));
    expect(screen.queryByText("ok.csv")).not.toBeInTheDocument();
  });
});
