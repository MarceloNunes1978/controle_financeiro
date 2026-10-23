/**
 * Sugere um padrao de regra a partir da descricao de uma transacao, removendo ruidos comuns de
 * extratos: parcelas ("03/10"), datas, numeros longos, prefixos de adquirentes ("PG *", "MP*").
 */
export function suggestPattern(description: string): string {
  let s = description.toUpperCase();
  s = s.replace(/\d{1,2}\/\d{1,2}(\/\d{2,4})?/g, " "); // parcelas e datas, ate coladas ("SERVIC05/12")
  s = s.replace(/\b(PG|MP|MEP|EBN|PAG|PAY|EC|IFD|DL|HTM|ZIG)\s*\*\s*/g, " "); // adquirentes
  s = s.replace(
    /^(COMPRA NO DÉBITO|COMPRA NO DEBITO|PIX TRANSF|TRANSFERÊNCIA ENVIADA PELO PIX|TRANSFERENCIA ENVIADA PELO PIX)\s*-?\s*/,
    "",
  );
  s = s.replace(/\*/g, " ");
  s = s.replace(/\b\d{3,}\b/g, " "); // codigos numericos
  s = s.replace(/[^\p{L}\d\s&.-]/gu, " ");
  // sem palavras repetidas ("99APP *99App" -> "99APP")
  const words = [...new Set(s.split(/\s+/).filter((w) => w.length > 1))];
  return words.slice(0, 3).join(" ").trim();
}
