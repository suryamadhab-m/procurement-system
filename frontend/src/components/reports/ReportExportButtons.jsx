import { useState } from "react";
import { Download } from "lucide-react";
import api, { errorMessage } from "../../api/client";
import Button from "../ui/Button";
import { useToast } from "../ui/toastContext";

export default function ReportExportButtons({ type, params = {}, disabled = false }) {
  const toast = useToast();
  const [busyFormat, setBusyFormat] = useState("");

  const download = async (format) => {
    setBusyFormat(format);
    try {
      const response = await api.get(`/reports/${type}/export`, {
        params: { ...params, format },
        responseType: "blob",
      });
      const objectUrl = window.URL.createObjectURL(response.data);
      const anchor = document.createElement("a");
      const filename = response.headers["content-disposition"]?.match(/filename="?([^";]+)"?/i)?.[1];
      anchor.href = objectUrl;
      anchor.download = filename || `procurement-${type}.${format}`;
      document.body.appendChild(anchor);
      anchor.click();
      anchor.remove();
      window.setTimeout(() => window.URL.revokeObjectURL(objectUrl), 0);
      toast(`${format.toUpperCase()} report downloaded`, "success");
    } catch (err) {
      let message = errorMessage(err);
      if (err.response?.data instanceof Blob) {
        const text = await err.response.data.text();
        if (text) {
          try {
            const payload = JSON.parse(text);
            if (typeof payload.message === "string") message = payload.message;
          } catch {
            message = errorMessage(err);
          }
        }
      }
      toast(message, "error");
    } finally {
      setBusyFormat("");
    }
  };

  return (
    <div className="flex flex-wrap gap-2" aria-label="Download report">
      {["pdf", "xlsx"].map((format) => (
        <Button
          key={format}
          variant="secondary"
          icon={Download}
          loading={busyFormat === format}
          disabled={disabled || busyFormat !== ""}
          onClick={() => download(format)}
        >
          {format === "pdf" ? "PDF" : "Excel"}
        </Button>
      ))}
    </div>
  );
}
