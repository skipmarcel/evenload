import { useEffect, useState } from 'react';
import { approvePlan, previewPlan, type Day, type GridEvent, type Outcome, type Plan } from './api';
import LoadChart from './LoadChart';
import { forgetEvent, saveEvent } from './saved';
import { clock, longDate, phaseAt, type Phase } from './time';

const PHASES: Record<Phase, string> = {
  before: 'Waiting for the event to start',
  reducing: 'Devices are turned down',
  returning: 'Devices are coming back in groups',
  done: 'Everything is back on',
};

const NO_EVENT: Plan = { groupIds: [], startMinute: 1020, endMinute: 1200, returnMinutes: 0 };
const times = Array.from({ length: 97 }, (_, i) => i * 15);   // the whole day, every 15 minutes

type Props = { day: Day; approved: GridEvent | null };

/** One day: its forecast, the plan for it, and what the plan would do. */
export default function Planner({ day, approved }: Props) {
  const [plan, setPlan] = useState<Plan>(approved?.plan ?? day.recommended ?? NO_EVENT);
  const [outcome, setOutcome] = useState<Outcome | null>(null);
  const [checking, setChecking] = useState(true);   // the plan has changed and the server hasn't answered yet
  const [event, setEvent] = useState<GridEvent | null>(approved);
  const [problem, setProblem] = useState('');
  const [busy, setBusy] = useState(false);
  const [playhead, setPlayhead] = useState<number | null>(null);
  const [playing, setPlaying] = useState(false);

  const idle = plan.groupIds.length === 0;   // nothing is turned down, so there's nothing to preview
  const playFrom = Math.max(0, Math.min(15 * 60, plan.startMinute - 60));

  // Every change to the plan asks the server what would happen. A newer change cancels the older question.
  useEffect(() => {
    if (idle) { setOutcome(null); setChecking(false); setProblem(''); return; }
    const asking = new AbortController();
    const wait = setTimeout(() => {
      previewPlan(day.id, plan, asking.signal)
        .then((result) => { setOutcome(result); setChecking(false); setProblem(''); })
        .catch((e: Error) => { if (!asking.signal.aborted) { setOutcome(null); setChecking(false); setProblem(e.message); } });
    }, 80);
    return () => { clearTimeout(wait); asking.abort(); };
  }, [day.id, plan, idle]);

  // Playing the evening: five simulated minutes for every tick.
  useEffect(() => {
    if (!playing) return;
    const timer = setInterval(() => setPlayhead((now) => Math.min(1435, (now ?? playFrom) + 5)), 70);
    return () => clearInterval(timer);
  }, [playing, playFrom]);
  useEffect(() => { if (playhead === 1435) setPlaying(false); }, [playhead]);

  const peak = Math.max(...day.forecast);
  const peakMinute = day.forecast.indexOf(peak) * day.stepMinutes;
  const over = peak - day.limitMw;
  const past = day.weather !== null && !day.weather.live;
  const when = past ? `on ${longDate(day.id)}` : 'today';
  const peaks = `${past ? 'It would have peaked' : 'It peaks'} at ${peak.toFixed(0)} MW around ${clock(peakMinute)}`;
  const headline = over > 0
    ? `Demand ${past ? 'would have passed' : 'will pass'} the limit ${when}. ${peaks}, ${over.toFixed(0)} MW too high.`
    : `Demand ${past ? 'would have stayed' : 'stays'} under the limit ${when}. ${peaks}.`;
  const change = (part: Partial<Plan>) => { setChecking(true); setPlan({ ...plan, ...part }); };
  const waiting = idle ? '–' : '…';
  const rebounds = outcome !== null && !outcome.underLimit && outcome.peakAfterMinute >= plan.endMinute;

  async function approve() {
    setBusy(true);
    try {
      const approval = await approvePlan(day.id, plan);
      saveEvent(approval);
      setEvent(approval);
      setProblem('');
    }
    catch (e) { setProblem((e as Error).message); }
    setBusy(false);
  }

  function planAgain() {
    forgetEvent(day.id);
    setEvent(null);
    setPlaying(false);
    setPlayhead(null);
    setProblem('');
  }

  function play() {
    if (playhead === null || playhead === 1435) setPlayhead(playFrom);
    setPlaying(!playing);
  }

  return (
    <>
      <h1>{headline}</h1>
      <p className="define">
        An <b>event</b> is a few hours when the utility turns some devices down to keep demand under the limit, then lets them come back on.
      </p>

      <LoadChart day={day} load={outcome?.load ?? null} plan={plan} playhead={playhead} />

      <div className="columns">
        <fieldset className="plan" disabled={event !== null || busy}>
          <legend>The event</legend>
          {day.recommended && (
            <p className="hint">
              Evenload suggests a plan. Change anything and the chart updates.{' '}
              <button type="button" className="link" onClick={() => change(day.recommended!)}>Use the suggested plan</button>
            </p>
          )}

          <h2>Turn down</h2>
          <div className="groups">
            {day.groups.map((group) => (
              <label key={group.id} className="group">
                <input type="checkbox" checked={plan.groupIds.includes(group.id)}
                  onChange={(e) => change({
                    groupIds: e.target.checked ? [...plan.groupIds, group.id] : plan.groupIds.filter((id) => id !== group.id),
                  })} />
                <span>{group.name}<small>{group.devices.toLocaleString('en-US')} devices, {Math.round(group.responding * 100)}% expected to take part</small></span>
                <b>{group.reductionMw.toFixed(0)} MW</b>
              </label>
            ))}
          </div>

          <h2>When</h2>
          <div className="when">
            <label>From
              <select value={plan.startMinute} onChange={(e) => change({ startMinute: Number(e.target.value) })}>
                {times.filter((t) => t < plan.endMinute).map((t) => <option key={t} value={t}>{clock(t)}</option>)}
              </select>
            </label>
            <label>Until
              <select value={plan.endMinute} onChange={(e) => change({ endMinute: Number(e.target.value) })}>
                {times.filter((t) => t > plan.startMinute).map((t) => <option key={t} value={t}>{clock(t)}</option>)}
              </select>
            </label>
          </div>

          <h2><label htmlFor="return">Bring devices back</label></h2>
          <input id="return" type="range" min={0} max={180} step={15} value={plan.returnMinutes}
            aria-valuetext={plan.returnMinutes ? `over ${plan.returnMinutes} minutes` : 'all at once'}
            onChange={(e) => change({ returnMinutes: Number(e.target.value) })} />
          <p className="hint">
            {plan.returnMinutes ? `In groups, over ${plan.returnMinutes} minutes` : 'All at once'}
          </p>
        </fieldset>

        <section className="result" aria-label="Result">
          <div aria-live="polite">
            {idle && (over > 0
              ? <p className="hint">Choose at least one group of devices to turn down.</p>
              : (
                <>
                  <p className="verdict verdict--good"><span aria-hidden="true">✓</span>No event needed</p>
                  <p className="hint">You can still choose devices to see what an event would do.</p>
                </>
              ))}
            {outcome && (
              <p className={`verdict ${outcome.underLimit ? 'verdict--good' : 'verdict--bad'}`}>
                <span aria-hidden="true">{outcome.underLimit ? '✓' : '!'}</span>
                {outcome.underLimit ? 'Stays under the limit' : 'Goes over the limit'}
              </p>
            )}
            {rebounds && (
              <p className="hint">The new peak comes after the event, when devices switch back on and catch up. Bring them back more slowly.</p>
            )}
          </div>
          <dl>
            <div><dt>Peak without the event</dt><dd>{peak.toFixed(0)} MW</dd></div>
            <div><dt>Peak with the event</dt><dd>{outcome ? `${outcome.peakAfterMw.toFixed(0)} MW` : waiting}<small>{outcome && `at ${clock(outcome.peakAfterMinute)}`}</small></dd></div>
            <div><dt>Highest after devices return</dt><dd>{outcome ? `${outcome.reboundPeakMw.toFixed(0)} MW` : waiting}</dd></div>
          </dl>

          {problem && <p className="problem" role="alert">{problem}</p>}

          {event ? (
            <>
              <p className="approved"><b>Approved.</b> Devices turn down at {clock(event.plan.startMinute)}.</p>
              {playhead !== null && (
                <p className="now"><b>{clock(playhead)}</b> {PHASES[phaseAt(playhead, event.plan)]}</p>
              )}
              <div className="buttons">
                <button type="button" className="primary" onClick={play}>{playing ? 'Pause' : 'Play the evening'}</button>
                <button type="button" onClick={planAgain} disabled={busy}>Cancel and plan again</button>
              </div>
            </>
          ) : (
            <button type="button" className="primary" onClick={approve} disabled={busy || checking || !outcome?.underLimit}>Approve this event</button>
          )}
        </section>
      </div>
    </>
  );
}
