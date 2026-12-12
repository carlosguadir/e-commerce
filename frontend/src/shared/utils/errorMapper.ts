import type { ProblemDetail } from '../api/types';

function isRecord(value: unknown): value is Record<string, unknown> {
  return typeof value === 'object' && value !== null;
}

export function getProblemDetail(error: unknown): ProblemDetail | null {
  if (!isRecord(error)) {
    return null;
  }
  const data = error.data;
  if (!isRecord(data)) {
    return null;
  }
  if (typeof data.status !== 'number' || typeof data.title !== 'string') {
    return null;
  }
  return data as unknown as ProblemDetail;
}

export function errorMessage(error: unknown, fallback = 'Something went wrong'): string {
  const problem = getProblemDetail(error);
  return problem?.detail ?? problem?.title ?? fallback;
}

export function errorReference(error: unknown): string | null {
  return getProblemDetail(error)?.correlationId ?? null;
}
