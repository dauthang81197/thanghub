import { useRef, useState } from "react";
import { errorMessage } from "../../../shared/api";
import { Button } from "../../../shared/ui";

/** A button that picks one file and sends it, showing how far the upload has gone and any error. */
export function FileUpload({
  label,
  accept,
  problem,
  upload,
  onDone,
}: {
  label: string;
  accept: string;
  /** Why the file cannot be sent, if it cannot. */
  problem: (file: File) => string | undefined;
  upload: (file: File, onProgress: (fraction: number) => void) => Promise<unknown>;
  onDone: () => void;
}) {
  const input = useRef<HTMLInputElement>(null);
  const [progress, setProgress] = useState<number>();
  const [error, setError] = useState<string>();

  async function send(file: File) {
    const wrong = problem(file);
    setError(wrong);
    if (wrong) return;
    setProgress(0);
    try {
      await upload(file, setProgress);
      onDone();
    } catch (e) {
      setError(errorMessage(e, "Không tải lên được, hãy thử lại."));
    } finally {
      setProgress(undefined);
    }
  }

  return (
    <span className="file-upload">
      <input
        ref={input}
        type="file"
        accept={accept}
        hidden
        aria-label={label}
        onChange={(e) => {
          const file = e.target.files?.[0];
          e.target.value = "";
          if (file) void send(file);
        }}
      />
      <Button disabled={progress !== undefined} onClick={() => input.current?.click()}>
        {progress === undefined ? label : `Đang tải ${Math.round(progress * 100)}%`}
      </Button>
      {error && (
        <span className="err" role="alert">
          {error}
        </span>
      )}
    </span>
  );
}
