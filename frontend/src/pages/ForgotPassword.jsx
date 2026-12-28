import { useState } from "react";
import { Link } from "react-router-dom";
import api, { errorMessage, unwrap } from "../api/client";

export default function ForgotPassword() {
  const [email, setEmail] = useState("");
  const [code, setCode] = useState("");
  const [newPassword, setNewPassword] = useState("");
  const [step, setStep] = useState("email");
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState("");
  const [message, setMessage] = useState("");

  const handleSendCode = async (event) => {
    event.preventDefault();
    setError("");
    setSubmitting(true);

    try {
      const response = await api.post("/auth/forgot-password", { email: email.trim() });
      unwrap(response);
      setStep("reset");
      setMessage("If this email is registered, a reset code has been sent.");
    } catch (err) {
      setError(errorMessage(err));
    } finally {
      setSubmitting(false);
    }
  };

  const handleReset = async (event) => {
    event.preventDefault();
    setError("");
    setSubmitting(true);

    try {
      const response = await api.post("/auth/reset-password", {
        email: email.trim(),
        code,
        newPassword,
      });
      unwrap(response);
      setStep("done");
    } catch (err) {
      setError(errorMessage(err));
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <main className="flex min-h-screen items-center justify-center bg-sand p-6">
      <section className="w-full max-w-md rounded-2xl border border-line bg-white p-8 shadow-sm">
        <h1 className="m-0 font-display text-3xl font-bold text-ink">
          {step === "done" ? "Password updated" : "Reset your password"}
        </h1>
        <p className="mt-2 text-sm text-muted">
          {step === "email" && "Enter your account email and we’ll send a reset code."}
          {step === "reset" && "Enter the 6-digit code and choose a new password."}
          {step === "done" && "Your password has been changed. You can sign in now."}
        </p>

        {message && step === "reset" && (
          <p role="status" className="mt-5 rounded-lg bg-sand p-3 text-sm text-text">
            {message}
          </p>
        )}

        {error && (
          <div role="alert" className="mt-5 rounded-xl border border-[#F2C7BD] bg-[#FBEDE9] p-4 text-sm text-danger">
            {error}
          </div>
        )}

        {step === "email" && (
          <form className="mt-6 space-y-5" onSubmit={handleSendCode}>
            <label className="block text-sm font-medium text-text" htmlFor="reset-email">
              Email
              <input
                id="reset-email"
                name="email"
                type="email"
                autoComplete="email"
                required
                value={email}
                onChange={(event) => setEmail(event.target.value)}
                className="mt-2 h-12 w-full rounded-[10px] border border-line bg-white px-4 text-sm outline-none focus:border-amber"
              />
            </label>
            <button
              type="submit"
              disabled={submitting}
              className="h-12 w-full cursor-pointer rounded-[10px] bg-ink px-5 font-semibold text-white disabled:cursor-not-allowed disabled:opacity-60"
            >
              {submitting ? "Sending…" : "Send reset code"}
            </button>
          </form>
        )}

        {step === "reset" && (
          <form className="mt-6 space-y-5" onSubmit={handleReset}>
            <label className="block text-sm font-medium text-text" htmlFor="reset-code">
              6-digit code
              <input
                id="reset-code"
                name="code"
                type="text"
                inputMode="numeric"
                autoComplete="one-time-code"
                pattern="[0-9]{6}"
                maxLength={6}
                required
                value={code}
                onChange={(event) => setCode(event.target.value.replace(/\D/g, "").slice(0, 6))}
                className="mt-2 h-12 w-full rounded-[10px] border border-line bg-white px-4 text-center font-mono text-lg tracking-[0.4em] outline-none focus:border-amber"
              />
            </label>
            <label className="block text-sm font-medium text-text" htmlFor="new-password">
              New password
              <input
                id="new-password"
                name="newPassword"
                type="password"
                autoComplete="new-password"
                minLength={8}
                maxLength={64}
                required
                value={newPassword}
                onChange={(event) => setNewPassword(event.target.value)}
                className="mt-2 h-12 w-full rounded-[10px] border border-line bg-white px-4 text-sm outline-none focus:border-amber"
              />
              <span className="mt-1 block text-xs font-normal text-muted">
                Use 8–64 characters, including at least one letter and one number.
              </span>
            </label>
            <button
              type="submit"
              disabled={submitting || code.length !== 6}
              className="h-12 w-full cursor-pointer rounded-[10px] bg-ink px-5 font-semibold text-white disabled:cursor-not-allowed disabled:opacity-60"
            >
              {submitting ? "Updating…" : "Set new password"}
            </button>
          </form>
        )}

        <p className="mt-6 text-center text-sm text-muted">
          <Link className="font-semibold text-ink underline" to="/sign-in">
            Back to sign in
          </Link>
        </p>
      </section>
    </main>
  );
}
