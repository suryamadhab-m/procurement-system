import { useCallback, useEffect, useRef, useState } from "react";
import { MessageSquareText, Send } from "lucide-react";
import api, { errorMessage, unwrap } from "../../api/client";
import { formatDateTime } from "../../lib/format";
import { useToast } from "../ui/toastContext";

const REFRESH_MS = 15000;

// Chat on a purchase order between the procurement team and the supplier.
// GET /api/po-messages/{poId} (also marks the other side's messages read), POST to send.
// Refreshes every 15 s while the tab is visible. Enter sends, Shift+Enter makes a new line.
export default function PoChat({ poId, otherSide = "supplier", readOnly = false }) {
  const toast = useToast();
  const [messages, setMessages] = useState([]);
  const [loading, setLoading] = useState(true);
  const [text, setText] = useState("");
  const [sending, setSending] = useState(false);
  const listRef = useRef(null);

  const load = useCallback(async () => {
    try {
      setMessages(unwrap(await api.get(`/po-messages/${poId}`)) ?? []);
    } catch {
      // keep what is on screen; the next refresh tries again
    } finally {
      setLoading(false);
    }
  }, [poId]);

  useEffect(() => {
    const first = setTimeout(load, 0);
    const timer = setInterval(() => {
      if (!document.hidden) load();
    }, REFRESH_MS);
    return () => {
      clearTimeout(first);
      clearInterval(timer);
    };
  }, [load]);

  // Keep the newest message in view
  useEffect(() => {
    const list = listRef.current;
    if (list) list.scrollTop = list.scrollHeight;
  }, [messages.length]);

  const send = async (event) => {
    event?.preventDefault();
    const body = text.trim();
    if (!body || sending) return;
    setSending(true);
    try {
      const saved = unwrap(await api.post(`/po-messages/${poId}`, { body }));
      setMessages((previous) => [...previous, saved]);
      setText("");
    } catch (err) {
      toast(errorMessage(err), "error");
    } finally {
      setSending(false);
    }
  };

  return (
    <section className="rounded-2xl border border-line bg-white p-5">
      <div className="flex items-center gap-2">
        <MessageSquareText size={18} className="text-ink" aria-hidden="true" />
        <h2 className="m-0 text-lg font-bold text-ink">Chat with {otherSide}</h2>
      </div>
      <p className="mt-1 text-sm text-muted">
        Questions about this order — delivery dates, quantities, packing. Both sides get a notification.
      </p>

      <div
        ref={listRef}
        className="mt-4 max-h-80 min-h-32 space-y-3 overflow-y-auto rounded-xl bg-sand/40 p-3"
        aria-live="polite"
      >
        {loading ? (
          <div className="space-y-2" role="status" aria-label="Loading messages">
            <div className="shimmer h-10 w-2/3 rounded-xl" />
            <div className="shimmer ml-auto h-10 w-1/2 rounded-xl" />
          </div>
        ) : messages.length === 0 ? (
          <p className="py-6 text-center text-sm text-muted">No messages yet. Start the conversation.</p>
        ) : (
          messages.map((message) => (
            <div key={message.id} className={`flex ${message.mine ? "justify-end" : "justify-start"}`}>
              <div
                className={`max-w-[80%] rounded-2xl px-4 py-2 text-sm ${
                  message.mine ? "rounded-br-sm bg-ink text-white" : "rounded-bl-sm border border-line bg-white text-ink"
                }`}
              >
                {!message.mine && (
                  <p className="mb-0.5 text-xs font-semibold text-amber-dark">
                    {message.senderName}
                    {message.fromSupplier ? " · Supplier" : " · Procurement"}
                  </p>
                )}
                <p className="m-0 whitespace-pre-wrap break-words">{message.body}</p>
                <p className={`mt-1 text-[11px] ${message.mine ? "text-white/70" : "text-muted"}`}>
                  {formatDateTime(message.createdAt)}
                  {message.mine && (message.seen ? " · Seen" : " · Sent")}
                </p>
              </div>
            </div>
          ))
        )}
      </div>

      {!readOnly && (
        <form onSubmit={send} className="mt-3 flex items-end gap-2">
          <label htmlFor={`chat-${poId}`} className="sr-only">Message</label>
          <textarea
            id={`chat-${poId}`}
            rows={2}
            maxLength={1000}
            value={text}
            onChange={(event) => setText(event.target.value)}
            onKeyDown={(event) => {
              if (event.key === "Enter" && !event.shiftKey) {
                event.preventDefault();
                send();
              }
            }}
            placeholder="Type a message… (Enter to send)"
            className="min-h-11 flex-1 resize-none rounded-xl border border-line px-3 py-2 text-sm outline-none focus:border-amber"
          />
          <button
            type="submit"
            disabled={sending || !text.trim()}
            className="flex h-11 cursor-pointer items-center gap-1.5 rounded-xl bg-ink px-4 text-sm font-semibold text-white disabled:opacity-50"
          >
            <Send size={15} aria-hidden="true" /> Send
          </button>
        </form>
      )}
    </section>
  );
}
