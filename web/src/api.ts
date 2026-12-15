// The shapes the Java API sends and receives, and one function per address.

export type Plan = { groupIds: string[]; startMinute: number; endMinute: number; returnMinutes: number };

export type Group = { id: string; name: string; devices: number; responding: number; reductionMw: number };

/** Austin's weather, on days that have it. live means it's today's forecast. */
export type Weather = { highF: number; lowF: number; live: boolean };

/** id is "demo" or a date such as 2023-08-17. */
export type Day = {
  id: string; weather: Weather | null; stepMinutes: number; limitMw: number; forecast: number[]; groups: Group[]; recommended: Plan | null;
};

export type Outcome = {
  load: number[];
  peakBeforeMw: number;
  peakAfterMw: number;
  peakAfterMinute: number;
  reboundPeakMw: number;
  underLimit: boolean;
};

export type GridEvent = { id: number; day: string; plan: Plan; outcome: Outcome; status: 'APPROVED'; approvedAt: string };

async function request<T>(path: string, options?: RequestInit): Promise<T> {
  const response = await fetch(`/api${path}`, { ...options, headers: { 'Content-Type': 'application/json' } });
  if (!response.ok) {
    // The API explains a refusal in "detail". If it can't be reached at all, there's no JSON to read.
    const problem = await response.json().catch(() => null);
    throw new Error(problem?.detail ?? "Evenload's server isn't answering. Check that it's running, then try again.");
  }
  return response.status === 204 ? (undefined as T) : response.json();
}

export const getDay = (day: string) => request<Day>(`/day?day=${day}`);
export const getEvents = (day: string) => request<GridEvent[]>(`/events?day=${day}`);
export const previewPlan = (day: string, plan: Plan, signal: AbortSignal) =>
  request<Outcome>(`/plans/preview?day=${day}`, { method: 'POST', body: JSON.stringify(plan), signal });
export const approvePlan = (day: string, plan: Plan) =>
  request<GridEvent>(`/events?day=${day}`, { method: 'POST', body: JSON.stringify(plan) });
export const resetEvents = (day: string) => request<void>(`/events?day=${day}`, { method: 'DELETE' });
