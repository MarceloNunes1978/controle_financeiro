import { describe, expect, it } from "vitest";
import { formatCurrency, formatDate, formatMonth, parseMoneyInput, toNumber } from "./format";

// Intl usa espaco nao separavel entre "R$" e o numero.
const nbsp = (s: string) => s.replace(/ /g, " ");

describe("formatCurrency", () => {
  it("formata em reais com separadores pt-BR", () => {
    expect(nbsp(formatCurrency("1234.5"))).toBe("R$ 1.234,50");
    expect(nbsp(formatCurrency("-21"))).toBe("-R$ 21,00");
  });

  it("mostra sinal explicito quando signed", () => {
    expect(nbsp(formatCurrency("7000", { signed: true }))).toBe("+R$ 7.000,00");
    expect(nbsp(formatCurrency("-14.97", { signed: true }))).toBe("-R$ 14,97");
    expect(nbsp(formatCurrency(0, { signed: true }))).toBe("R$ 0,00");
  });

  it("trata nulos como zero", () => {
    expect(toNumber(null)).toBe(0);
    expect(nbsp(formatCurrency(undefined))).toBe("R$ 0,00");
  });
});

describe("datas", () => {
  it("converte ISO para dd/MM/yyyy sem efeito de fuso", () => {
    expect(formatDate("2026-03-01")).toBe("01/03/2026");
    expect(formatDate(null)).toBe("");
  });

  it("formata mes abreviado", () => {
    expect(formatMonth("2026-03")).toMatch(/mar/);
  });
});

describe("parseMoneyInput", () => {
  it.each([
    ["1.234,56", "1234.56"],
    ["R$ 10,5", "10.50"],
    ["99.9", "99.90"],
    ["", null],
    ["abc", null],
  ])("%s -> %s", (input, expected) => {
    expect(parseMoneyInput(input)).toBe(expected);
  });
});
