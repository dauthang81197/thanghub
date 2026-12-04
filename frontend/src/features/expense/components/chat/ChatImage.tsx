import { useEffect, useState } from "react";
import { messageImage } from "../../api";

export function ChatImage({ id }: { id: string }) {
  const [src, setSrc] = useState<string>();
  const [failed, setFailed] = useState(false);

  useEffect(() => {
    let url: string | undefined;
    let gone = false;
    messageImage(id).then(
      (blob) => {
        if (gone) return;
        url = URL.createObjectURL(blob);
        setSrc(url);
      },
      () => !gone && setFailed(true),
    );
    return () => {
      gone = true;
      if (url) URL.revokeObjectURL(url);
    };
  }, [id]);

  if (failed) return <span className="chat-bubble mine">Không tải được ảnh</span>;
  return src ? <img className="chat-photo" src={src} alt="Ảnh đã gửi" /> : <span className="chat-bubble mine">Đang tải ảnh…</span>;
}
