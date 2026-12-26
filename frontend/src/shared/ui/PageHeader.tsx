import { Button } from "./Button";

/** Page title with the page's main action, which becomes a floating button on phones. */
export function PageHeader({
  title,
  action,
  sub,
}: {
  title: string;
  action?: { label: string; onClick: () => void };
  /** A section inside a page that already has its title. */
  sub?: boolean;
}) {
  const Heading = sub ? "h2" : "h1";
  return (
    <div className="head">
      <Heading>{title}</Heading>
      {action && (
        <Button variant="primary" className="add" aria-label={action.label} onClick={action.onClick}>
          <span aria-hidden="true">+</span>
          <span className="add-label">&nbsp;{action.label}</span>
        </Button>
      )}
    </div>
  );
}
