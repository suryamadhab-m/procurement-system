import axios from "axios";

// One axios instance for the whole app. Pages never call axios directly.
const api = axios.create({ baseURL: "http://localhost:8080/api" });
const TOKEN_KEY = "authToken";

// The sign-in token is kept per browser tab (sessionStorage), so every tab has its own session:
// sign in as Rahul in one tab, Anita in another and Apex (supplier) in a third, and each keeps working
// on its own. Signing out, or a session ending, affects only that tab. A new tab starts at the sign-in page.
const tabStore = {
  get(key) {
    try {
      return sessionStorage.getItem(key);
    } catch {
      return null;
    }
  },
  set(key, value) {
    try {
      sessionStorage.setItem(key, value);
    } catch {
      // storage blocked: the user simply signs in again after a reload
    }
  },
  remove(key) {
    try {
      sessionStorage.removeItem(key);
    } catch {
      // nothing to remove
    }
  },
};

// Older versions kept one shared token for all tabs in localStorage; remove it so tabs cannot share it.
try {
  localStorage.removeItem(TOKEN_KEY);
  localStorage.removeItem("userId");
} catch {
  // storage blocked
}

export const getAuthToken = () => tabStore.get(TOKEN_KEY);

export const setAuthToken = (token) => tabStore.set(TOKEN_KEY, token);

export const clearAuthToken = () => tabStore.remove(TOKEN_KEY);

// Send the authenticated user's token with every API request.
api.interceptors.request.use((config) => {
  const token = getAuthToken();
  if (token && !config.url?.endsWith("/auth/login")) {
    config.headers.Authorization = `Bearer ${token}`;
  }
  return config;
});

api.interceptors.response.use(
  (response) => response,
  (error) => {
    const isLoginRequest = error.config?.url?.endsWith("/auth/login");
    if (error.response?.status === 401 && !isLoginRequest && getAuthToken()) {
      clearAuthToken();
      if (window.location.pathname !== "/sign-in") {
        window.location.assign("/sign-in");
      }
    }
    return Promise.reject(error);
  }
);

// "items[0].estimatedPrice" -> "Estimated price"
const fieldLabel = (field) => {
  const last = String(field).split(".").pop().replace(/\[\d+\]/g, "");
  const words = last.replace(/([a-z0-9])([A-Z])/g, "$1 $2").toLowerCase();
  return words.charAt(0).toUpperCase() + words.slice(1);
};

// Our backend wraps errors as { success: false, message: "...", details?: { field: "what is wrong" } }.
// Use this in every catch block. When a form fails the server's checks, the message names the field
// ("Phone must be exactly 10 digits") instead of only "Validation failed".
export const errorMessage = (err) => {
  const data = err.response?.data;
  const details = data?.details;
  if (details && typeof details === "object" && !Array.isArray(details)) {
    const reasons = Object.entries(details)
      .filter(([, reason]) => typeof reason === "string" && reason)
      // A default check message ("must not be blank") gets its field name in front: "Estimated price must not be blank".
      .map(([field, reason]) => (/^[a-z]/.test(reason) ? `${fieldLabel(field)} ${reason}` : reason));
    if (reasons.length > 0) {
      return reasons.join(" · ");
    }
  }
  return data?.message ?? "Something went wrong. Is the backend running?";
};

// Our backend wraps data as { success, message, data }. This returns just the data part.
export const unwrap = (res) => res.data.data;

export default api;