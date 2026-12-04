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
const tasks = item("Task", "tasks");

/** Desktop sidebar. */
export const SIDEBAR_ITEMS: NavItem[] = [
  item("Chi tiêu", "overview", "#chi-tieu", { covers: ["overview", "report", "plan", "categories", "goals"], showsAlerts: true }),
  tasks,
  documentation,
  books,
  calendar,
];

/** Phone bottom bar: categories and goals are tabs inside "Chi tiêu". */
export const TABBAR_ITEMS: NavItem[] = [
  item("Chi tiêu", "overview", "#chi-tieu", { covers: ["overview", "report", "plan", "categories", "goals"], showsAlerts: true }),
  tasks,
  books,
  calendar,
  item("Tài khoản", "account", "#tai-khoan"),
];
