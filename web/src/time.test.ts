import { describe, expect, it } from 'vitest';
import { austinDate, clock, longDate, phaseAt } from './time';

describe('clock', () => {
  it.each([[0, '12:00 am'], [545, '9:05 am'], [720, '12:00 pm'], [1095, '6:15 pm'], [1440, '12:00 am']])(
    'shows minute %i as %s', (minute, text) => expect(clock(minute)).toBe(text));
});

describe('dates', () => {
  it('writes a date out in full', () => expect(longDate('2023-08-17')).toBe('August 17, 2023'));
  it("uses Austin's date, not UTC's", () => {
    const eveningInAustin = Date.parse('2026-12-16T03:00:00Z');
    expect(austinDate(0, eveningInAustin)).toBe('2026-12-15');
    expect(austinDate(-7, eveningInAustin)).toBe('2026-12-08');
  });
});

describe('phaseAt', () => {
  const plan = { groupIds: ['ac'], startMinute: 990, endMinute: 1185, returnMinutes: 60 };

  it.each([[985, 'before'], [990, 'reducing'], [1180, 'reducing'], [1185, 'returning'], [1240, 'returning'], [1245, 'done']])(
    'minute %i is %s', (minute, phase) => expect(phaseAt(minute, plan)).toBe(phase));

  it('skips returning when everything comes back at once', () => {
    expect(phaseAt(1185, { ...plan, returnMinutes: 0 })).toBe('done');
  });
});
