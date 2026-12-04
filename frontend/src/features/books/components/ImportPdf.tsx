import { useState } from "react";
import { errorMessage } from "../../../shared/api";
import { FormError } from "../../../shared/ui";
import { importPdf, pdfProblem } from "../api";
import { PdfButton } from "./PdfButton";

export function ImportPdf({ onImported }: { onImported: () => Promise<void> }) {
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string>();

  async function send(file: File) {
    const problem = pdfProblem(file);
    setError(problem);
    if (problem) return;
    setBusy(true);
    try {
      await importPdf(file);
      await onImported();
    } catch (e) {
      setError(errorMessage(e));
    } finally {
      setBusy(false);
    }
  }

  return (
    <div className="book-import">
      <PdfButton label="Import PDF" busy={busy} onFile={(file) => void send(file)} />
      <FormError message={error} />
    </div>
  );
}
