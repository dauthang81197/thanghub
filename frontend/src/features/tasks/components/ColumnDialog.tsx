import { Button, Dialog } from "../../../shared/ui";
import type { Property } from "../api";
import { VALUE_COLUMNS } from "../labels";
import type { TaskActions } from "../useTasks";
import { ColumnValues } from "./ColumnValues";

const COLUMNS = Object.entries(VALUE_COLUMNS) as [string, Property][];

/** The menu of a column. Without a column yet (the phone's "Cột" button) it first asks which one. */
export function ColumnDialog({
  column,
  fromList,
  onColumn,
  onClose,
  actions,
}: {
  column: Property | null;
  fromList: boolean;
  onColumn: (column: Property | null) => void;
  onClose: () => void;
  actions: TaskActions;
}) {
  const title = COLUMNS.find(([, p]) => p === column)?.[0];
  return (
    // Every control saves by itself; only text typed and not yet sent can be lost.
    <Dialog title={title ? `Cột ${title}` : "Cột"} onClose={onClose} unsaved={(box) => !!box.querySelector("[data-unsent]")}>
      <Body column={column} fromList={fromList} onColumn={onColumn} onClose={onClose} actions={actions} />
    </Dialog>
  );
}

function Body({ column, fromList, onColumn, onClose, actions }: Parameters<typeof ColumnDialog>[0]) {
  return (
    <>
      {column ? (
        <ColumnValues key={column} property={column} actions={actions} />
      ) : (
        <ul className="column-list">
          {COLUMNS.map(([label, property]) => (
            <li key={property}>
              <Button onClick={() => onColumn(property)}>{label}</Button>
            </li>
          ))}
        </ul>
      )}
      <div className="foot">
        {column && fromList && (
          <Button variant="ghost" onClick={() => onColumn(null)}>
            Cột khác
          </Button>
        )}
        <Button onClick={onClose}>Đóng</Button>
      </div>
    </>
  );
}
