import { useEffect, useState } from "react";
import { Link, Navigate, useNavigate } from "react-router-dom";
import api, {
  errorMessage,
  getAuthToken,
  setAuthToken,
  unwrap,
} from "../api/client";

const DEMO_PASSWORD = "Demo@123";
const DEMO_ACCOUNTS = [
  { name: "Rahul Sharma", email: "rahul.sharma@demo.local", role: "Employee" },
  { name: "Anita Rao", email: "anita.rao@demo.local", role: "Manager" },
  { name: "Vikram Das", email: "vikram.das@demo.local", role: "Procurement Officer" },
  { name: "Neha Gupta", email: "neha.gupta@demo.local", role: "Finance" },
  { name: "System Admin", email: "admin@demo.local", role: "Admin" },
  { name: "Apex IT Solutions", email: "sales@apexit.demo.local", role: "Supplier" },
  { name: "Kalinga Office Mart", email: "orders@kalingaoffice.demo.local", role: "Supplier" },
  { name: "Zenith Electronics", email: "sales@zenith.demo.local", role: "Supplier" },
];

export default function SignIn() {
  const [email, setEmail] = useState("");
  const [password, setPassword] = useState("");
  const [otpCode, setOtpCode] = useState("");
  const [challengeId, setChallengeId] = useState("");
  const [step, setStep] = useState("password");
  const [maskedEmail, setMaskedEmail] = useState("");
  const [otpExpiresAt, setOtpExpiresAt] = useState(0);
  const [resendAvailableAt, setResendAvailableAt] = useState(0);
  const [otpTimeLeft, setOtpTimeLeft] = useState(0);
  const [resendTimeLeft, setResendTimeLeft] = useState(0);
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState("");
  const navigate = useNavigate();
  const signedIn = Boolean(getAuthToken());

  useEffect(() => {
    if (step !== "otp") return undefined;

    const updateTimers = () => {
      const now = Date.now();
      setOtpTimeLeft(Math.max(0, Math.ceil((otpExpiresAt - now) / 1000)));
      setResendTimeLeft(Math.max(0, Math.ceil((resendAvailableAt - now) / 1000)));
    };

    updateTimers();
    const timer = window.setInterval(updateTimers, 1000);
    return () => window.clearInterval(timer);
  }, [step, otpExpiresAt, resendAvailableAt]);

  const completeSignIn = (session) => {
    if (!session?.token) {
      setError("The server did not return an authentication token.");
      return;
    }

    setAuthToken(session.token);
    const destination = session.user?.roles?.includes("SUPPLIER")
      ? "/supplier/orders"
      : "/dashboard";
    navigate(destination, { replace: true });
  };

  const handleSubmit = async (event) => {
    event.preventDefault();
    setError("");
    setSubmitting(true);

    try {
      const response = await api.post("/auth/login", {
        email: email.trim(),
        password,
      });
      const session = unwrap(response);
      if (session?.otpRequired) {
        if (!session.challengeId) {
          setError("The server did not return an OTP challenge.");
          return;
        }
        setChallengeId(session.challengeId);
        setMaskedEmail(session.maskedEmail || email.trim());
        const now = Date.now();
        setOtpExpiresAt(now + (session.expiresInSeconds || 300) * 1000);
        setResendAvailableAt(now + 30_000);
        setOtpCode("");
        setPassword("");
        setStep("otp");
        return;
      }
      completeSignIn(session);
    } catch (err) {
      setError(errorMessage(err));
    } finally {
      setSubmitting(false);
    }
  };

  const handleResendOtp = async () => {
    setError("");
    setSubmitting(true);

    try {
      const response = await api.post("/auth/resend-otp", { challengeId });
      const session = unwrap(response);
      const now = Date.now();
      setMaskedEmail(session.maskedEmail || maskedEmail);
      setOtpExpiresAt(now + (session.expiresInSeconds || 300) * 1000);
      setResendAvailableAt(now + 30_000);
      setOtpCode("");
    } catch (err) {
      setError(errorMessage(err));
    } finally {
      setSubmitting(false);
    }
  };

  const handleVerifyOtp = async (event) => {
    event.preventDefault();
    setError("");
    setSubmitting(true);

    try {
      const response = await api.post("/auth/verify-otp", {
        challengeId,
        code: otpCode,
      });
      completeSignIn(unwrap(response));
    } catch (err) {
      setError(errorMessage(err));
    } finally {
      setSubmitting(false);
    }
  };

  const selectDemoAccount = (accountEmail) => {
    setEmail(accountEmail);
    setPassword(DEMO_PASSWORD);
    setError("");
  };

  const restartSignIn = () => {
    setStep("password");
    setChallengeId("");
    setOtpCode("");
    setOtpExpiresAt(0);
    setResendAvailableAt(0);
    setError("");
  };

  if (signedIn) return <Navigate to="/dashboard" replace />;

  const formatCountdown = (seconds) =>
    `${Math.floor(seconds / 60)}:${String(seconds % 60).padStart(2, "0")}`;

  return (
    <div className="flex min-h-screen">
      {/* Left: navy brand panel (hidden on small screens) */}
      <aside className="hidden w-[44%] flex-col justify-between bg-ink p-12 text-white lg:flex">
        <div className="flex items-center gap-2.5">
          <div className="flex h-10 w-10 items-center justify-center rounded-[10px] bg-amber font-display font-bold text-ink">
            EP
          </div>
          <div>
            <div className="font-display text-lg font-semibold">Enterprise</div>
            <div className="text-xs text-[#9AA6B8]">Procurement System</div>
          </div>
        </div>

        <div className="fade-up">
          <p className="m-0 text-xs uppercase tracking-[0.08em] text-amber">Vidzai Digital</p>
          <h1 className="mt-3 font-display text-4xl font-bold leading-tight">
            From requisition to delivery, in one place.
          </h1>
          <p className="mt-4 max-w-md text-[15px] leading-relaxed text-[#C9D2E0]">
            Raise requests, route approvals, issue purchase orders and track every rupee against the budget.
          </p>
          <svg width="320" height="200" viewBox="0 0 320 200" aria-hidden="true" className="mt-10">
            <ellipse cx="160" cy="188" rx="130" ry="8" fill="#1C2A40" />
            {/* requisition sheet */}
            <rect x="40" y="30" width="110" height="140" rx="10" fill="#F5F2EC" />
            <rect x="56" y="50" width="60" height="8" rx="4" fill="#0F1A2B" />
            <rect x="56" y="70" width="78" height="6" rx="3" fill="#E2DACB" />
            <rect x="56" y="84" width="70" height="6" rx="3" fill="#E2DACB" />
            <rect x="56" y="98" width="78" height="6" rx="3" fill="#E2DACB" />
            <circle cx="122" cy="142" r="16" fill="#2F7D4F" />
            <path d="M114 142 l6 6 l11 -12" stroke="#FFFFFF" strokeWidth="3" fill="none" strokeLinecap="round" strokeLinejoin="round" />
            {/* arrow */}
            <path d="M160 100 H196" stroke="#E9A23B" strokeWidth="3" strokeDasharray="6 6" strokeLinecap="round" />
            <path d="M192 92 l8 8 l-8 8" stroke="#E9A23B" strokeWidth="3" fill="none" strokeLinecap="round" strokeLinejoin="round" />
            {/* delivered box */}
            <path d="M212 80 L252 64 L292 80 L252 96 Z" fill="#F5D9A8" />
            <path d="M212 80 V140 L252 156 V96 Z" fill="#E9A23B" />
            <path d="M292 80 V140 L252 156 V96 Z" fill="#C98A2E" />
          </svg>
        </div>

        <p className="m-0 text-xs text-[#9AA6B8]">Demo data only · Milestone 4</p>
      </aside>

      {/* Right: email and password form */}
      <main className="flex flex-1 items-center justify-center p-6 sm:p-12">
        <div className="w-full max-w-md">
          <h2 className="m-0 font-display text-3xl font-bold text-ink">
            {step === "otp" ? "Check your email" : "Sign in"}
          </h2>
          <p className="mt-2 text-sm text-muted">
            {step === "otp"
              ? `Enter the 6-digit sign-in code sent to ${maskedEmail}.`
              : "Sign in with your procurement account."}
          </p>

          {step === "otp" ? (
            <form className="mt-8 space-y-5" onSubmit={handleVerifyOtp}>
              <p className="text-sm text-muted">
                Code expires in <strong className="text-text">{formatCountdown(otpTimeLeft)}</strong>
              </p>
              <div>
                <label htmlFor="otp-code" className="mb-2 block text-sm font-medium text-text">
                  6-digit code
                </label>
                <input
                  id="otp-code"
                  name="otpCode"
                  type="text"
                  inputMode="numeric"
                  autoComplete="one-time-code"
                  pattern="[0-9]{6}"
                  maxLength={6}
                  required
                  value={otpCode}
                  onChange={(event) => setOtpCode(event.target.value.replace(/\D/g, "").slice(0, 6))}
                  className="h-12 w-full rounded-[10px] border border-line bg-white px-4 text-center font-mono text-lg tracking-[0.4em] text-text outline-none focus:border-amber"
                />
              </div>

              {error && (
                <div role="alert" className="rounded-xl border border-[#F2C7BD] bg-[#FBEDE9] p-4 text-sm text-danger">
                  {error}
                </div>
              )}

              <button
                type="submit"
                disabled={submitting || otpCode.length !== 6 || otpTimeLeft === 0}
                className="h-12 w-full cursor-pointer rounded-[10px] bg-ink px-5 font-semibold text-white transition-colors hover:bg-[#1C2A40] disabled:cursor-not-allowed disabled:opacity-60"
              >
                {submitting ? "Verifying…" : "Verify code"}
              </button>
              <button
                type="button"
                onClick={handleResendOtp}
                disabled={submitting || resendTimeLeft > 0}
                className="w-full cursor-pointer text-sm font-semibold text-ink hover:underline disabled:cursor-not-allowed disabled:text-muted disabled:no-underline"
              >
                {resendTimeLeft > 0
                  ? `Resend code in ${formatCountdown(resendTimeLeft)}`
                  : "Resend code"}
              </button>
              <button
                type="button"
                onClick={restartSignIn}
                className="w-full cursor-pointer text-sm font-semibold text-muted hover:text-ink"
              >
                Use a different account
              </button>
            </form>
          ) : (
            <>
              <form className="mt-8 space-y-5" onSubmit={handleSubmit}>
                <div>
                  <label htmlFor="email" className="mb-2 block text-sm font-medium text-text">
                    Email
                  </label>
                  <input
                    id="email"
                    name="email"
                    type="email"
                    autoComplete="username"
                    required
                    value={email}
                    onChange={(event) => setEmail(event.target.value)}
                    className="h-12 w-full rounded-[10px] border border-line bg-white px-4 text-sm text-text outline-none focus:border-amber"
                  />
                </div>

                <div>
                  <label htmlFor="password" className="mb-2 block text-sm font-medium text-text">
                    Password
                  </label>
                  <input
                    id="password"
                    name="password"
                    type="password"
                    autoComplete="current-password"
                    required
                    value={password}
                    onChange={(event) => setPassword(event.target.value)}
                    className="h-12 w-full rounded-[10px] border border-line bg-white px-4 text-sm text-text outline-none focus:border-amber"
                  />
                </div>

                {error && (
                  <div role="alert" className="rounded-xl border border-[#F2C7BD] bg-[#FBEDE9] p-4 text-sm text-danger">
                    {error}
                  </div>
                )}

                <button
                  type="submit"
                  disabled={submitting}
                  className="h-12 w-full cursor-pointer rounded-[10px] bg-ink px-5 font-semibold text-white transition-colors hover:bg-[#1C2A40] disabled:cursor-not-allowed disabled:opacity-60"
                >
                  {submitting ? "Signing in…" : "Sign in"}
                </button>
              </form>

              <p className="mt-4 text-right text-sm">
                <Link className="font-semibold text-ink underline" to="/forgot-password">
                  Forgot password?
                </Link>
              </p>

              <details className="mt-6 rounded-xl border border-line bg-white p-4">
                <summary className="cursor-pointer text-sm font-semibold text-ink">
                  Demo accounts
                </summary>
                <p className="mb-3 mt-2 text-xs text-muted">
                  Select an account to fill its email. All use {DEMO_PASSWORD}.
                </p>
                <ul className="m-0 grid list-none gap-2 p-0 sm:grid-cols-2">
                  {DEMO_ACCOUNTS.map((account) => (
                    <li key={account.email}>
                      <button
                        type="button"
                        onClick={() => selectDemoAccount(account.email)}
                        className="w-full cursor-pointer rounded-lg border border-line-soft px-3 py-2 text-left hover:border-amber"
                      >
                        <span className="block text-xs font-semibold text-text">
                          {account.name} · {account.role}
                        </span>
                        <span className="mt-1 block break-all text-[11px] text-muted">
                          {account.email}
                        </span>
                      </button>
                    </li>
                  ))}
                </ul>
              </details>

              <p className="mt-4 text-xs text-muted">
                Demo accounts use the password <span className="font-semibold">{DEMO_PASSWORD}</span>.
              </p>
            </>
          )}
        </div>
      </main>
    </div>
  );
}