import api, { unwrap } from "./client";

/**
 * List requisitions visible to the current user.
 * @param {string} [status] - Optional status filter
 * @returns {Promise<Array>} Array of requisition objects
 */
export async function listRequisitions(status) {
  const params = new URLSearchParams();
  if (status) params.set("status", status);
  const res = await api.get(`/requisitions?${params.toString()}`);
  return unwrap(res);
}

/**
 * Create a new draft requisition.
 * @param {Object} data - Requisition payload
 * @returns {Promise<Object>} Created requisition
 */
export async function createRequisition(data) {
  const res = await api.post("/requisitions", data);
  return unwrap(res);
}

/**
 * Get a single requisition by ID.
 * @param {number} id - Requisition ID
 * @returns {Promise<Object>} Requisition details
 */
export async function getRequisition(id) {
  const res = await api.get(`/requisitions/${id}`);
  return unwrap(res);
}

/**
 * Update a draft or returned requisition.
 * @param {number} id - Requisition ID
 * @param {Object} data - Updated requisition payload
 * @returns {Promise<Object>} Updated requisition
 */
export async function updateRequisition(id, data) {
  const res = await api.put(`/requisitions/${id}`, data);
  return unwrap(res);
}

/**
 * Submit a draft/returned requisition for approval.
 * @param {number} id - Requisition ID
 * @returns {Promise<Object>} Submitted requisition
 */
export async function submitRequisition(id) {
  const res = await api.post(`/requisitions/${id}/submit`);
  return unwrap(res);
}

/**
 * Cancel an eligible requisition.
 * @param {number} id - Requisition ID
 * @returns {Promise<Object>} Cancelled requisition
 */
export async function cancelRequisition(id) {
  const res = await api.post(`/requisitions/${id}/cancel`);
  return unwrap(res);
}