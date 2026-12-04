import type { Picture } from "../../api";

const MAX_SIDE = 1568;

/** The size to draw a picture at so its long side fits {@link MAX_SIDE}; small pictures keep their size. */
export function fitWithin(width: number, height: number, max = MAX_SIDE) {
  const scale = Math.min(1, max / Math.max(width, height));
  return { width: Math.round(width * scale), height: Math.round(height * scale) };
}

/** A phone photo as a small upright JPEG: quicker to send, cheaper to read, lighter in the backup. */
export async function resizeImage(file: Blob): Promise<Picture> {
  const bitmap = await createImageBitmap(file, { imageOrientation: "from-image" });
  const size = fitWithin(bitmap.width, bitmap.height);
  const canvas = document.createElement("canvas");
  canvas.width = size.width;
  canvas.height = size.height;
  const draw = canvas.getContext("2d");
  if (!draw) throw new Error("no canvas");
  draw.fillStyle = "white"; // JPEG has no transparency
  draw.fillRect(0, 0, size.width, size.height);
  draw.drawImage(bitmap, 0, 0, size.width, size.height);
  bitmap.close();
  const [head, data] = canvas.toDataURL("image/jpeg", 0.85).split(",");
  if (!head.includes("image/jpeg") || !data) throw new Error("cannot encode");
  return { type: "image/jpeg", data };
}
