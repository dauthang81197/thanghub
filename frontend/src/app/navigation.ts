import { PATHS, type Section } from "./routing";

export type NavItem = {
  label: string;
  section: Section;
  href: string;
  /** Sections for which this item is the current one. */
  covers: Section[];
  showsAlerts?: boolean;
  /** Items of one group sit under its name in the sidebar. */
  group?: string;
};

const item = (label: string, section: Section, href = PATHS[section]!, extra: Partial<NavItem> = {}): NavItem => ({
  label,
  section,
  href,
  covers: [section],
  ...extra,
});

const documentation = item("Tài liệu", "documentation");
const LEARNING = "Học tập";
const books = item("Sách", "books", undefined, { group: LEARNING });
const english = item("Học tiếng Anh", "english", undefined, { group: LEARNING });
const flashcards = item("Flashcard", "flashcards", undefined, { group: LEARNING });
const calendar = item("Lịch", "calendar");
const tasks = item("Task", "tasks");

/** Desktop sidebar. */
export const SIDEBAR_ITEMS: NavItem[] = [
  item("Chi tiêu", "overview", "#chi-tieu", { covers: ["overview", "report", "plan", "categories", "goals"], showsAlerts: true }),
  tasks,
  documentation,
  books,
  english,
  flashcards,
  calendar,
];

/** Phone bottom bar: categories and goals are tabs inside "Chi tiêu". */
export const TABBAR_ITEMS: NavItem[] = [
  item("Chi tiêu", "overview", "#chi-tieu", { covers: ["overview", "report", "plan", "categories", "goals"], showsAlerts: true }),
  tasks,
  item(LEARNING, "books", undefined, { covers: ["books", "english", "flashcards"] }),
  calendar,
  item("Tài khoản", "account", "#tai-khoan"),
];
