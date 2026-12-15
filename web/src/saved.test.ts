import { beforeEach, describe, expect, it, vi } from 'vitest';
import type { GridEvent } from './api';
import { forgetEvent, savedEvent, saveEvent } from './saved';

const event = { day: 'demo', plan: { groupIds: ['ac'], startMinute: 990, endMinute: 1185, returnMinutes: 60 } } as GridEvent;

describe('saved events', () => {
  const store = new Map<string, string>();
  beforeEach(() => {
    store.clear();
    vi.stubGlobal('localStorage', {
      getItem: (k: string) => store.get(k) ?? null,
      setItem: (k: string, v: string) => store.set(k, v),
      removeItem: (k: string) => store.delete(k),
    });
  });

  it('belong to their own day', () => {
    saveEvent(event);
    expect(savedEvent('demo')).toEqual(event);
    expect(savedEvent('2023-08-17')).toBeNull();
  });

  it('can be forgotten', () => {
    saveEvent(event);
    forgetEvent('demo');
    expect(savedEvent('demo')).toBeNull();
  });

  it('are ignored when they are damaged, or storage is blocked', () => {
    store.set('evenload:event:demo', '{oops');
    expect(savedEvent('demo')).toBeNull();
    vi.stubGlobal('localStorage', undefined);
    expect(() => saveEvent(event)).not.toThrow();
    expect(savedEvent('demo')).toBeNull();
  });
});
