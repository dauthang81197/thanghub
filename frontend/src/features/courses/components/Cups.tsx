import { TrophyIcon } from "../../../shared/ui/icons";

export const MAX_CUPS = 3;

/** Three trophies, the earned ones solid; the number is always written too. */
export function Cups({ count }: { count: number }) {
  return (
    <span className="cups" role="img" aria-label={`${count}/${MAX_CUPS} cúp`}>
      {Array.from({ length: MAX_CUPS }, (_, i) => (
        <TrophyIcon key={i} fontSize="inherit" className={i < count ? "cup is-won" : "cup"} />
      ))}
    </span>
  );
}

/** "x/y bài" with a thin bar; nothing when the course has no exercise to finish. */
export function CourseProgress({ done, graded }: { done: number; graded: number }) {
  if (graded === 0) return null;
  return (
    <span className="course-progress">
      <span className="muted">
        {done}/{graded} bài
      </span>
      <span className="course-progress-bar" aria-hidden="true">
        <span style={{ width: `${Math.round((done / graded) * 100)}%` }} />
      </span>
    </span>
  );
}
