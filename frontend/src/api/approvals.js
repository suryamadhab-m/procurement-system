import api, { unwrap } from "./client";

/**
 * Get pending approvals for the current user (approver queue).
 * @returns {Promise<Array>} Array of pending approval objects
 */
export async function listPendingApprovals() {
  const res = await api.get("/approvals/pending");
  return unwrap(res);
}

/**
 * Approve a pending approval step.
 * @param {number} stepId - Approval step ID
 * @param {string} [comments] - Optional approval comments
 * @returns {Promise<Object>} Updated approval step
 */
export async function approveStep(stepId, comments) {
  const res = await api.post(`/approvals/${stepId}/approve`, { comments });
  return unwrap(res);
}

/**
 * Reject a pending approval step (comments required).
 * @param {number} stepId - Approval step ID
 * @param {string} comments - Rejection reason (required)
 * @returns {Promise<Object>} Updated approval step
 */
export async function rejectStep(stepId, comments) {
  const res = await api.post(`/approvals/${stepId}/reject`, { comments });
  return unwrap(res);
}

/**
 * Return a pending approval step to requester for changes (comments required).
 * @param {number} stepId - Approval step ID
 * @param {string} comments - Return reason (required)
 * @returns {Promise<Object>} Updated approval step
 */
export async function returnStep(stepId, comments) {
  const res = await api.post(`/approvals/${stepId}/return`, { comments });
  return unwrap(res);
}

/**
 * Get approval history for a requisition.
 * @param {number} requisitionId - Requisition ID
 * @returns {Promise<Array>} Array of approval step objects (L1, L2, L3)
 */
export async function getApprovalHistory(requisitionId) {
  const res = await api.get(`/requisitions/${requisitionId}/approval-history`);
  return unwrap(res);
}