import { StrictMode } from "react";
import { createRoot } from "react-dom/client";
import { BrowserRouter } from "react-router-dom";
import { ToastProvider } from "./components/ui/Toast";
import App from "./App.jsx";
import LiveBackground from "./components/ui/LiveBackground";
import "./index.css";

createRoot(document.getElementById("root")).render(
  <StrictMode>
    <BrowserRouter>
      <ToastProvider>
        <LiveBackground />
        <App />
      </ToastProvider>
    </BrowserRouter>
  </StrictMode>
);