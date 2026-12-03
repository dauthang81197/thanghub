import { useEffect, useState } from "react";

const QUERY = "(max-width: 719px)";
const matches = () => typeof window.matchMedia === "function" && window.matchMedia(QUERY).matches;

/** Whether the screen is phone-narrow, for views that are a different structure there, not just a different style. */
export function useIsPhone() {
  const [phone, setPhone] = useState(matches);
  useEffect(() => {
    if (typeof window.matchMedia !== "function") return;
    const list = window.matchMedia(QUERY);
    const update = () => setPhone(list.matches);
    list.addEventListener("change", update);
    return () => list.removeEventListener("change", update);
  }, []);
  return phone;
}
