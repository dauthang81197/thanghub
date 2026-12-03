import { type FormEvent, useState } from "react";
import { useSubmit } from "../../../../shared/hooks/useSubmit";
import { Button, Card, TextField } from "../../../../shared/ui";
import { createCategory } from "../../api";

export function CategoryForm({ onCreated }: { onCreated: () => Promise<void> }) {
  const [name, setName] = useState("");
  const form = useSubmit();

  function submit(ev: FormEvent) {
    ev.preventDefault();
    void form.run(async () => {
      await createCategory(name);
      setName("");
      await onCreated();
    });
  }

  return (
    <Card component="form" aria-label="Tạo danh mục" className="category-form" onSubmit={submit}>
      <TextField label="Tên danh mục" value={name} onValueChange={setName} error={form.error ? `Tên danh mục: ${form.error.message}` : undefined} />
      <Button type="submit" variant="primary">
        Tạo danh mục
      </Button>
    </Card>
  );
}
