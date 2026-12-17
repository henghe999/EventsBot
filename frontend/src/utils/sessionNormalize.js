/**
 * Normalizes backend quiz_session rows that may arrive in snake_case (from SQL maps)
 * or camelCase (from DTOs) into one predictable shape.
 */
export function normalizeSession(raw) {
  if (!raw) {
    return null
  }
  return {
    id: raw.id ?? raw.sessionId ?? raw.session_id,
    status: raw.status || '',
    totalItems: Number(raw.totalItems ?? raw.total_items ?? 20),
    answeredItems: Number(raw.answeredItems ?? raw.answered_items ?? 0),
    rawTotalScore: raw.rawTotalScore ?? raw.raw_total_score ?? null,
    internalScore: raw.internalScore ?? raw.internal_score ?? null,
    ratingBefore: raw.ratingBefore ?? raw.rating_before ?? null,
    ratingAfter: raw.ratingAfter ?? raw.rating_after ?? null,
    ratingDelta: raw.ratingDelta ?? raw.rating_delta ?? null,
    startedAt: raw.startedAt ?? raw.started_at ?? null,
    finishedAt: raw.finishedAt ?? raw.finished_at ?? null,
    finishType: raw.finishType ?? raw.finish_type ?? null,
  }
}

export function normalizeSessionList(list) {
  return (list || []).map(normalizeSession).filter(Boolean)
}
