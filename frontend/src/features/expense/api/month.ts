export const monthQuery = (month?: string) => (month ? `?month=${encodeURIComponent(month)}` : "");
