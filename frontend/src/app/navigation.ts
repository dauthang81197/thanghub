import type { ComponentType } from "react";
import { AccountIcon, BookIcon, CourseAdminIcon, CourseIcon, CalendarIcon, ProjectAdminIcon, ProjectIcon, DocumentIcon, FlashcardIcon, FbPageIcon, TodayIcon, LearningIcon, ReviewIcon, TasksIcon, TranslateIcon, WalletIcon } from "../shared/ui/icons";
import { PATHS, type Section } from "./routing";

export type NavItem = {
  label: string;
  section: Section;
  icon: ComponentType;
  href: string;
  /** Sections for which this item is the current one. */
  covers: Section[];
  showsAlerts?: boolean;
  /** Items of one group sit under its name in the sidebar. */
  group?: string;
  /** For items that share a section and differ by what follows the path. */
  query?: string;
};

const item = (label: string, section: Section, icon: ComponentType, href = PATHS[section]!, extra: Partial<NavItem> = {}): NavItem => ({
  label,
  section,
  icon,
  href,
  covers: [section],
  ...extra,
});

const documentation = item("Tài liệu", "documentation", DocumentIcon);
const LEARNING = "Học tập";
const books = item("Sách", "books", BookIcon, undefined, { group: LEARNING });
const english = item("Học tiếng Anh", "english", TranslateIcon, undefined, { group: LEARNING });
const review = item("Ôn lỗi", "review", ReviewIcon, undefined, { group: LEARNING });
const flashcards = item("Flashcard", "flashcards", FlashcardIcon, undefined, { group: LEARNING });
const courses = item("Khóa học", "courses", CourseIcon, undefined, { group: LEARNING });
const CONFIG = "Cấu hình";
/** Where the owner makes what the learning pages show; more modules to set up go in the same group. */
const courseAdmin = item("Tạo khóa học", "courseAdmin", CourseAdminIcon, undefined, { group: CONFIG });
const projectAdmin = item("Dự án", "projectAdmin", ProjectAdminIcon, undefined, { group: CONFIG });
const PROJECTS = "Dự án";
const calendar = item("Lịch", "calendar", CalendarIcon);
const fbPages = item("Page Facebook", "fbPages", FbPageIcon);
const today = item("Hôm nay", "today", TodayIcon);
const tasks = item("Task", "tasks", TasksIcon);

/** Desktop sidebar: one item for each project, above the settings. */
export const sidebarItems = (projects: { id: string; name: string }[]): NavItem[] => [
  item("Chi tiêu", "overview", WalletIcon, "#chi-tieu", { covers: ["overview", "plan", "categories"], showsAlerts: true }),
  today,
  tasks,
  documentation,
  books,
  english,
  review,
  flashcards,
  courses,
  calendar,
  fbPages,
  ...projects.map((p) =>
    item(p.name, "projects", ProjectIcon, `${PATHS.projects}?project=${p.id}`, { group: PROJECTS, query: `?project=${p.id}` }),
  ),
  courseAdmin,
  projectAdmin,
];

/** Phone bottom bar. */
export const TABBAR_ITEMS: NavItem[] = [
  item("Chi tiêu", "overview", WalletIcon, "#chi-tieu", { covers: ["overview", "plan", "categories"], showsAlerts: true }),
  item("Task", "tasks", TasksIcon, undefined, { covers: ["tasks", "today"] }),
  item(LEARNING, "books", LearningIcon, undefined, { covers: ["books", "english", "review", "flashcards", "courses"] }),
  calendar,
  item("Tài khoản", "account", AccountIcon, "#tai-khoan"),
];
