import axios from "axios";

// One axios instance for the whole app. Pages never call axios directly.
const api = axios.create({ baseURL: "http://localhost:8080/api" });

// Send the chosen demo user's id on every request (stands in for login until JWT in Milestone 4).
api.interceptors.request.use((config) => {
  const userId = localStorage.getItem("userId");
  if (userId) config.headers["X-User-Id"] = userId;
  return config;
});

// Our backend wraps errors as { success: false, message: "..." }. Use this in every catch block.
export const errorMessage = (err) =>
  err.response?.data?.message ?? "Something went wrong. Is the backend running?";

// Our backend wraps data as { success, message, data }. This returns just the data part.
export const unwrap = (res) => res.data.data;

export default api;