import { NavTabs } from "../../shared/ui";
import type { Section } from "../routing";

type Learning = "books" | "english" | "review" | "flashcards" | "courses";

/** The pages of the Học tập group, side by side; on a phone this is how one reaches the other. */
export function LearningTabs({ section, onNavigate }: { section: Learning; onNavigate: (section: Section) => void }) {
  return (
    <NavTabs
      label="Học tập"
      value={section}
      onChange={onNavigate}
      options={[
        { value: "books", label: "Sách" },
        { value: "english", label: "Học tiếng Anh" },
        { value: "review", label: "Ôn lỗi" },
        { value: "flashcards", label: "Flashcard" },
        { value: "courses", label: "Khóa học" },
      ]}
    />
  );
}
