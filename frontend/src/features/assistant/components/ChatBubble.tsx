import { useState } from "react";
import { Button, ChatIcon } from "../../../shared/ui";
import { ChatPanel, type ChatPanelProps } from "./ChatPanel";
import "../assistant.css";

/** The round button in the corner of every page, and the chat it opens. */
export function ChatBubble(props: Omit<ChatPanelProps, "open" | "onClose">) {
  const [open, setOpen] = useState(false);
  const [used, setUsed] = useState(false); // nothing is loaded for someone who never opens it
  return (
    <>
      {!open && (
        <Button
          variant="secondary"
          autoFocus={used} // closing the chat hands the focus back here
          className="chat-fab"
          aria-label="Mở trợ lý"
          onClick={() => {
            setUsed(true);
            setOpen(true);
          }}
        >
          <ChatIcon />
        </Button>
      )}
      {used && <ChatPanel {...props} open={open} onClose={() => setOpen(false)} />}
    </>
  );
}
