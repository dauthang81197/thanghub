import type { ComponentType } from "react";
import { AccountIcon, BookIcon, CourseAdminIcon, CourseIcon, CalendarIcon, DocumentIcon, FlashcardIcon, LearningIcon, ReviewIcon, TasksIcon, TranslateIcon, WalletIcon } from "../shared/ui/icons";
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
const calendar = item("Lịch", "calendar", CalendarIcon);
const tasks = item("Task", "tasks", TasksIcon);

/** Desktop sidebar. */
export const SIDEBAR_ITEMS: NavItem[] = [
  item("Chi tiêu", "overview", WalletIcon, "#chi-tieu", { covers: ["overview", "plan", "categories"], showsAlerts: true }),
  tasks,
  documentation,
  books,
  english,
  review,
  flashcards,
  courses,
  calendar,
  courseAdmin,
];

/** Phone bottom bar. */
export const TABBAR_ITEMS: NavItem[] = [
  item("Chi tiêu", "overview", WalletIcon, "#chi-tieu", { covers: ["overview", "plan", "categories"], showsAlerts: true }),
  tasks,
  item(LEARNING, "books", LearningIcon, undefined, { covers: ["books", "english", "review", "flashcards", "courses"] }),
  calendar,
  item("Tài khoản", "account", AccountIcon, "#tai-khoan"),
];
