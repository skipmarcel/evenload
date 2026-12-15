import type { Plan } from './api';

/** Minutes after midnight, as a clock time: 1095 is "6:15 pm". */
export function clock(minute: number): string {
  const hour = Math.floor(minute / 60) % 24;
  return `${hour % 12 || 12}:${String(minute % 60).padStart(2, '0')} ${hour < 12 ? 'am' : 'pm'}`;
}

/** "2023-08-17" is "August 17, 2023". */
export function longDate(id: string): string {
  return new Date(`${id}T00:00:00Z`).toLocaleDateString('en-US', { dateStyle: 'long', timeZone: 'UTC' });
}

/** The date in Austin, some days from now, as 2023-08-17. */
export function austinDate(days: number, now = Date.now()): string {
  return new Date(now + days * 86_400_000).toLocaleDateString('en-CA', { timeZone: 'America/Chicago' });
}

export type Phase = 'before' | 'reducing' | 'returning' | 'done';

/** Where the evening has got to, at a given minute. */
export function phaseAt(minute: number, plan: Plan): Phase {
  if (minute < plan.startMinute) return 'before';
  if (minute < plan.endMinute) return 'reducing';
  if (minute < plan.endMinute + plan.returnMinutes) return 'returning';
  return 'done';
}
