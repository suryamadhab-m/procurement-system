import api, { unwrap } from "./client";

/**
 * List requisitions visible to the current user.
 * @param {number} userId - Current user ID (from X-User-Id header)
 * @param {string} [status] - Optional status filter
 * @returns {Promise<Array>} Array of requisition objects
 */
export async function listRequisitions(userId, status) {
  const params = new URLSearchParams();
  if (status) params.set("status", status);
  const res = await api.get(`/requisitions?${params.toString()}`, {
    headers: { "X-User-Id": userId },
  });
  return unwrap(res);
}

/**
 * Create a new draft requisition.
 * @param {number} userId - Current user ID
 * @param {Object} data - Requisition payload
 * @returns {Promise<Object>} Created requisition
 */
export async function createRequisition(userId, data) {
  const res = await api.post("/requisitions", data, {
    headers: { "X-User-Id": userId },
  });
  return unwrap(res);
}

/**
 * Get a single requisition by ID.
 * @param {number} userId - Current user ID
 * @param {number} id - Requisition ID
 * @returns {Promise<Object>} Requisition details
 */
export async function getRequisition(userId, id) {
  const res = await api.get(`/requisitions/${id}`, {
    headers: { "X-User-Id": userId },
  });
  return unwrap(res);
}

/**
 * Update a draft or returned requisition.
 * @param {number} userId - Current user ID
 * @param {number} id - Requisition ID
 * @param {Object} data - Updated requisition payload
 * @returns {Promise<Object>} Updated requisition
 */
export async function updateRequisition(userId, id, data) {
  const res = await api.put(`/requisitions/${id}`, data, {
    headers: { "X-User-Id": userId },
  });
  return unwrap(res);
}

/**
 * Submit a draft/returned requisition for approval.
 * @param {number} userId - Current user ID
 * @param {number} id - Requisition ID
 * @returns {Promise<Object>} Submitted requisition
 */
export async function submitRequisition(userId, id) {
  const res = await api.post(`/requisitions/${id}/submit`, null, {
    headers: { "X-User-Id": userId },
  });
  return unwrap(res);
}

/**
 * Cancel an eligible requisition.
 * @param {number} userId - Current user ID
 * @param {number} id - Requisition ID
 * @returns {Promise<Object>} Cancelled requisition
 */
export async function cancelRequisition(userId, id) {
  const res = await api.post(`/requisitions/${id}/cancel`, null, {
    headers: { "X-User-Id": userId },
  });
  return unwrap(res);
}