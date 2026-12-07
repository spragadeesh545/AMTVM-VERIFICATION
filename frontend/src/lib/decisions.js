/** Shared wording for the four AMTVM decisions. */
export const DECISION_LABELS = {
  VERIFIED: "VERIFIED",
  SUSPICIOUS: "SUSPICIOUS",
  INCONCLUSIVE: "INCONCLUSIVE",
  REQUIRES_MANUAL_REVIEW: "REQUIRES MANUAL REVIEW",
};

export function decisionLabel(decision) {
  return DECISION_LABELS[decision] ?? decision ?? "PENDING";
}

export function decisionClass(decision) {
  return `decision-${String(decision ?? "pending").toLowerCase()}`;
}
