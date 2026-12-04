const vnd = new Intl.NumberFormat("vi-VN", { maximumFractionDigits: 2 });

export const money = (amount: string | number) => `${vnd.format(Number(amount))} ₫`;
/** "16.2" -> "16,2%". */
export const percent = (value: string | number) => `${vnd.format(Number(value))}%`;
export const signedMoney = (amount: string) => (Number(amount) > 0 ? `+${money(amount)}` : money(amount));
/** An amount from the server as the person would type it. */
export const plainAmount = (amount: string) => amount.replace(/\.00$/, "");
/** "2026-12-02" -> "02/12/2026" for display only. */
export const showDate = (iso: string) => iso.split("-").reverse().join("/");
