// App logo: an amber tile with a parcel and a tick (an order that is approved and delivered).
// The same drawing is the browser tab icon (public/favicon.svg).
export default function Logo({ size = 36, className = "" }) {
  return (
    <svg
      xmlns="http://www.w3.org/2000/svg"
      viewBox="0 0 40 40"
      width={size}
      height={size}
      role="img"
      aria-label="Enterprise Procurement System logo"
      className={`shrink-0 ${className}`}
    >
      <rect width="40" height="40" rx="10" fill="#E9A23B" />
      <path d="M20 7.5 L31.5 13.5 L20 19.5 L8.5 13.5 Z" fill="#FFF6E6" stroke="#0F1A2B" strokeWidth="1.6" strokeLinejoin="round" />
      <path d="M8.5 13.5 L20 19.5 L20 32.5 L8.5 26.5 Z" fill="#0F1A2B" stroke="#0F1A2B" strokeWidth="1.6" strokeLinejoin="round" />
      <path d="M20 19.5 L31.5 13.5 L31.5 26.5 L20 32.5 Z" fill="#1C2A40" stroke="#0F1A2B" strokeWidth="1.6" strokeLinejoin="round" />
      <path d="M14.2 10.5 L25.8 16.5" stroke="#0F1A2B" strokeWidth="1.4" strokeLinecap="round" opacity="0.35" />
      <path d="M22.8 24.2 L25.2 26.4 L29 20.6" fill="none" stroke="#E9A23B" strokeWidth="2.2" strokeLinecap="round" strokeLinejoin="round" />
    </svg>
  );
}
