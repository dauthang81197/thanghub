import { Button, Dialog } from "../../../shared/ui";
import { allColumns } from "../labels";
import type { TaskActions } from "../useTasks";
import { ColumnList } from "./ColumnList";
import { ColumnMenu } from "./ColumnMenu";

type Props = {
  /** The key of the column whose menu is open; null for the list of every column. */
  column: string | null;
  fromList: boolean;
  onColumn: (column: string | null) => void;
  onClose: () => void;
  actions: TaskActions;
};

/** The menu of a column, or, from the "Cột" button, the list of all of them. */
export function ColumnDialog(props: Props) {
  const name = allColumns(props.actions.columns, props.actions.linked).find((c) => c.key === props.column)?.name;
  return (
    // Every control saves by itself; only text typed and not yet sent can be lost.
    <Dialog title={name ? `Cột ${name}` : "Cột"} onClose={props.onClose} unsaved={(box) => !!box.querySelector("[data-unsent]")}>
      <Body {...props} />
    </Dialog>
  );
}

function Body({ column, fromList, onColumn, onClose, actions }: Props) {
  const info = allColumns(actions.columns, actions.linked).find((c) => c.key === column);
  const back = () => (fromList ? onColumn(null) : onClose());
  return (
    <>
      {column === null ? (
        <ColumnList actions={actions} onColumn={onColumn} />
      ) : info ? (
        <ColumnMenu key={info.key} column={info} actions={actions} onDeleted={back} />
      ) : (
        <p role="alert" className="err">
          Cột này không còn nữa.
        </p>
      )}
      <div className="foot">
        {column !== null && fromList && (
          <Button variant="ghost" onClick={() => onColumn(null)}>
            Cột khác
          </Button>
        )}
        <Button onClick={onClose}>Đóng</Button>
      </div>
    </>
  );
}
