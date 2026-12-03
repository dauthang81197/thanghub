import type { Repeat } from "./api";

export const LEADS: { value: string; label: string }[] = [
  { value: "0", label: "Đúng giờ" },
  { value: "10", label: "Trước 10 phút" },
  { value: "30", label: "Trước 30 phút" },
  { value: "60", label: "Trước 1 giờ" },
  { value: "1440", label: "Trước 1 ngày" },
];

export const REPEATS: { value: Repeat; label: string }[] = [
  { value: "none", label: "Không lặp" },
  { value: "daily", label: "Hằng ngày" },
  { value: "weekly", label: "Hằng tuần" },
  { value: "monthly", label: "Hằng tháng" },
];

export const repeatLabel = (repeat: Repeat) => REPEATS.find((r) => r.value === repeat)?.label ?? repeat;
export const leadLabel = (lead: number) => LEADS.find((l) => l.value === String(lead))?.label ?? `Trước ${lead} phút`;

export const todayInVietnam = () => new Intl.DateTimeFormat("en-CA", { timeZone: "Asia/Ho_Chi_Minh" }).format(new Date());

/** "2026-12-10" → "Thứ Năm, 10/12/2026"; the date is already local, so no zone shifting. */
export const dayLabel = (date: string) =>
  new Intl.DateTimeFormat("vi-VN", { weekday: "long", day: "2-digit", month: "2-digit", year: "numeric", timeZone: "UTC" }).format(
    new Date(`${date}T00:00:00Z`),
  );
