import { useEffect, useState } from "react";
import { usePrivacy } from "../../../shared/privacy";
import { Button, ChatIcon } from "../../../shared/ui";
import { ChatPanel, type ChatPanelProps } from "./ChatPanel";
import "../assistant.css";

/** The round button in the corner of every page, and the chat it opens. The chat may name the salary, so it asks for the code. */
export function ChatBubble(props: Omit<ChatPanelProps, "open" | "onClose">) {
  const [open, setOpen] = useState(false);
  const [used, setUsed] = useState(false); // nothing is loaded for someone who never opens it
  const { covered, reveal } = usePrivacy();
  useEffect(() => {
    if (covered) setOpen(false);
  }, [covered]);
  const shown = open && !covered;
  return (
    <>
      {!shown && (
        <Button
          variant="secondary"
          autoFocus={used} // closing the chat hands the focus back here
          className="chat-fab"
          aria-label="Mở trợ lý"
          onClick={async () => {
            if (!(await reveal())) return;
            setUsed(true);
            setOpen(true);
          }}
        >
          <ChatIcon />
        </Button>
      )}
      {used && <ChatPanel {...props} open={shown} onClose={() => setOpen(false)} />}
    </>
  );
}
