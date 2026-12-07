import { useEffect, useRef, useState } from "react";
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
  async function show() {
    if (!(await reveal())) return;
    setUsed(true);
    setOpen(true);
  }
  // A question put by the page opens the chat once, behind the same code as the button.
  const asked = useRef(props.ask?.id);
  useEffect(() => {
    if (!props.ask || props.ask.id === asked.current) return;
    asked.current = props.ask.id;
    void show();
  }, [props.ask]);
  return (
    <>
      {!shown && (
        <Button
          variant="secondary"
          autoFocus={used} // closing the chat hands the focus back here
          className="chat-fab"
          aria-label="Mở trợ lý"
          onClick={() => void show()}
        >
          <ChatIcon />
        </Button>
      )}
      {used && <ChatPanel {...props} open={shown} onClose={() => setOpen(false)} />}
    </>
  );
}
