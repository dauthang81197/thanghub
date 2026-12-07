/** Whether this browser can read text aloud. */
export const canSpeak = () =>
  typeof window !== "undefined" && "speechSynthesis" in window && !!window.speechSynthesis && typeof SpeechSynthesisUtterance !== "undefined";

/** Reads a word aloud with the browser's English voice; nothing is sent anywhere. */
export function speak(word: string) {
  if (!canSpeak()) return;
  const synth = window.speechSynthesis;
  synth.cancel();
  const utterance = new SpeechSynthesisUtterance(word);
  utterance.lang = "en-US";
  utterance.rate = 0.9;
  synth.speak(utterance);
}
