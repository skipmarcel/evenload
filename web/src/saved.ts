import type { GridEvent } from './api';

// Approved events are kept in this browser, so each visitor has their own. If storage is blocked, they last until the page closes.

const key = (day: string) => `evenload:event:${day}`;

export function savedEvent(day: string): GridEvent | null {
  try {
    const event = JSON.parse(localStorage.getItem(key(day)) ?? 'null');
    return event?.day === day && Array.isArray(event.plan?.groupIds) ? event : null;
  } catch {
    return null;
  }
}

export function saveEvent(event: GridEvent): void {
  try { localStorage.setItem(key(event.day), JSON.stringify(event)); } catch { /* storage is blocked or full */ }
}

export function forgetEvent(day: string): void {
  try { localStorage.removeItem(key(day)); } catch { /* storage is blocked */ }
}
