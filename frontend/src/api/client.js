import axios from "axios";

// One axios instance for the whole app. Pages never call axios directly.
const api = axios.create({ baseURL: "http://localhost:8080/api" });
const TOKEN_KEY = "authToken";

export const getAuthToken = () => localStorage.getItem(TOKEN_KEY);

export const setAuthToken = (token) => {
  localStorage.setItem(TOKEN_KEY, token);
  localStorage.removeItem("userId");
};

export const clearAuthToken = () => localStorage.removeItem(TOKEN_KEY);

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

// Our backend wraps errors as { success: false, message: "..." }. Use this in every catch block.
export const errorMessage = (err) =>
  err.response?.data?.message ?? "Something went wrong. Is the backend running?";

// Our backend wraps data as { success, message, data }. This returns just the data part.
export const unwrap = (res) => res.data.data;

export default api;