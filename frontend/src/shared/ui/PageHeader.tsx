import { Button } from "./Button";

/** Page title with the page's main action, which becomes a floating button on phones. */
export function PageHeader({ title, action }: { title: string; action?: { label: string; onClick: () => void } }) {
  return (
    <div className="head">
      <h1>{title}</h1>
      {action && (
        <Button variant="primary" className="add" aria-label={action.label} onClick={action.onClick}>
          <span aria-hidden="true">+</span>
          <span className="add-label">&nbsp;{action.label}</span>
        </Button>
      )}
    </div>
  );
}
