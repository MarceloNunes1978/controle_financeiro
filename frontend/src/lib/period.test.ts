import { describe, expect, it } from "vitest";
import { parsePeriod, rangeFor } from "./period";
import { parseTransactionParams, toTransactionParams } from "./transaction-filters";
import { suggestPattern } from "./rule-suggestion";

const march15 = new Date(2026, 2, 15);

describe("rangeFor", () => {
  it("mes atual vai do dia 1 ao ultimo dia", () => {
    expect(rangeFor("current", march15)).toMatchObject({ from: "2026-03-01", to: "2026-03-31" });
  });

  it("ultimos N meses incluem o mes atual", () => {
    expect(rangeFor("3m", march15)).toMatchObject({ from: "2026-01-01", to: "2026-03-31" });
    expect(rangeFor("12m", march15)).toMatchObject({ from: "2025-04-01", to: "2026-03-31" });
  });
});

describe("parsePeriod", () => {
  it("usa o periodo personalizado da URL", () => {
    const p = parsePeriod(new URLSearchParams("period=custom&from=2026-01-10&to=2026-02-05"));
    expect(p).toEqual({ preset: "custom", from: "2026-01-10", to: "2026-02-05" });
  });

  it("cai no mes atual com parametros invalidos", () => {
    expect(parsePeriod(new URLSearchParams("period=xyz"), march15).preset).toBe("current");
    expect(parsePeriod(new URLSearchParams("period=custom"), march15).preset).toBe("current");
  });
});

describe("filtros de transacoes na URL", () => {
  it("ida e volta preserva os filtros", () => {
    const params = toTransactionParams({
      search: "uber",
      categoryIds: ["c1"],
      kinds: ["EXPENSE"],
      from: "2026-03-01",
      to: "2026-03-31",
      page: 2,
      sort: "amount,asc",
    });
    expect(parseTransactionParams(params)).toEqual({
      search: "uber",
      categoryIds: ["c1"],
      kinds: ["EXPENSE"],
      from: "2026-03-01",
      to: "2026-03-31",
      page: 2,
      sort: "amount,asc",
    });
  });

  it("omite valores padrao", () => {
    expect(toTransactionParams({ page: 0, sort: "competenceDate,desc" }).toString()).toBe("");
  });
});

describe("suggestPattern", () => {
  it.each([
    ["99APP       *99App", "99APP"],
    ["Smiles Club Smiles01/12", "SMILES CLUB"],
    ["PG *VELOTAX SERVIC05/12", "VELOTAX SERVIC"],
    ["Compra no débito - CACAU SHOW", "CACAU SHOW"],
    ["TERA              05/06", "TERA"],
  ])("%s -> %s", (input, expected) => {
    expect(suggestPattern(input)).toBe(expected);
  });
});
