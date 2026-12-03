import { PATHS, type Section } from "./routing";

export type NavItem = {
  label: string;
  section: Section;
  href: string;
  /** Sections for which this item is the current one. */
  covers: Section[];
  showsAlerts?: boolean;
};

const item = (label: string, section: Section, href = PATHS[section]!, extra: Partial<NavItem> = {}): NavItem => ({
  label,
  section,
  href,
  covers: [section],
  ...extra,
});

const documentation = item("Tài liệu", "documentation");
const books = item("Sách", "books");
const calendar = item("Lịch", "calendar");

/** Desktop sidebar. */
export const SIDEBAR_ITEMS: NavItem[] = [
  item("Chi tiêu", "overview", "#chi-tieu", { covers: ["overview", "categories", "goals"], showsAlerts: true }),
  documentation,
  books,
  calendar,
];

/** Planned sections, shown but not usable yet. */
export const COMING_SOON = ["Task"];

/** Phone bottom bar: the expense tabs are promoted to top level. */
export const TABBAR_ITEMS: NavItem[] = [
  item("Chi tiêu", "overview", "#chi-tieu", { showsAlerts: true }),
  item("Danh mục", "categories", "#danh-muc"),
  item("Mục tiêu", "goals", "#muc-tieu"),
  books,
  calendar,
  item("Tài khoản", "account", "#tai-khoan"),
];
