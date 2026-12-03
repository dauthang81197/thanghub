const vnd = new Intl.NumberFormat("vi-VN", { maximumFractionDigits: 2 });

/** Under a money field: the typed digits with thousands separators. Silent for anything else. */
export default function AmountPreview({ value }: { value: string }) {
  const text = value.trim();
  if (!/^\d+(\.\d{1,2})?$/.test(text) || Number(text) < 1000) return null;
  return <p className="hint money">= {vnd.format(Number(text))} ₫</p>;
}
