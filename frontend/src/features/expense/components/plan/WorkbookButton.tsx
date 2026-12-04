import { useRef, useState } from "react";
import { errorMessage } from "../../../../shared/api";
import { Button, FormError } from "../../../../shared/ui";
import { type PlanFound, readPlanWorkbook, workbookProblem } from "../../api";

/** Choose a workbook and hand over the assumptions found in it. */
export function WorkbookButton({ onFound }: { onFound: (found: PlanFound) => void }) {
  const input = useRef<HTMLInputElement>(null);
  const [reading, setReading] = useState(false);
  const [error, setError] = useState<string>();

  async function read(file: File) {
    const problem = workbookProblem(file);
    setError(problem);
    if (problem) return;
    setReading(true);
    try {
      onFound(await readPlanWorkbook(file));
    } catch (e) {
      setError(errorMessage(e));
    } finally {
      setReading(false);
    }
  }

  return (
    <div className="plan-read">
      <Button disabled={reading} onClick={() => input.current?.click()}>
        {reading ? "Đang đọc file…" : "Điền từ Excel"}
      </Button>
      <input
        ref={input}
        type="file"
        accept=".xlsx"
        hidden
        data-testid="file kế hoạch"
        onChange={(ev) => {
          const file = ev.target.files?.[0];
          ev.target.value = "";
          if (file) void read(file);
        }}
      />
      <FormError message={error} />
    </div>
  );
}
