import { useEffect, useRef, useState, type KeyboardEvent, type PointerEvent } from 'react';
import type { Day, Plan } from './api';
import { clock } from './time';

type Props = { day: Day; load: number[] | null; plan: Plan; playhead: number | null };

const PAD = { top: 30, right: 12, bottom: 28, left: 44 };

const STRIP = { height: 130, top: 34, bottom: 8 };   // the temperature, under the demand

/** Demand through the day: the forecast, the same day with the event, and the limit. Austin days show the temperature below. */
export default function LoadChart({ day, load, plan, playhead }: Props) {
  const box = useRef<HTMLDivElement>(null);
  const [width, setWidth] = useState(900);
  const [hover, setHover] = useState<number | null>(null);   // which 5-minute step the pointer is on

  // Draw at the real width, so text stays the same size on a phone.
  useEffect(() => {
    const watcher = new ResizeObserver(([entry]) => setWidth(entry.contentRect.width));
    watcher.observe(box.current!);
    return () => watcher.disconnect();
  }, []);

  const height = width < 560 ? 300 : 380;
  const { forecast, stepMinutes, limitMw } = day;
  const steps = forecast.length;
  const everything = [...forecast, ...(load ?? []), limitMw];
  const low = Math.floor(Math.min(...everything) / 100) * 100;
  const high = Math.ceil(Math.max(...everything) / 100) * 100;

  const x = (minute: number) => PAD.left + (minute / 1440) * (width - PAD.left - PAD.right);
  const y = (mw: number) => height - PAD.bottom - ((mw - low) / (high - low)) * (height - PAD.top - PAD.bottom);
  const line = (values: number[], scale = y) => values.map((v, i) => `${i ? 'L' : 'M'}${x(i * stepMinutes).toFixed(1)} ${scale(v).toFixed(1)}`).join('');

  // The temperature has its own strip and scale, because degrees and megawatts can't share one.
  const temperatures = day.weather?.temperatures ?? null;
  const fullHeight = height + (temperatures ? STRIP.height : 0);
  const coolest = temperatures ? Math.floor(Math.min(...temperatures) / 10) * 10 : 0;
  const warmest = temperatures ? Math.max(coolest + 10, Math.ceil(Math.max(...temperatures) / 10) * 10) : 0;
  const yTemp = (degrees: number) =>
    fullHeight - STRIP.bottom - ((degrees - coolest) / (warmest - coolest)) * (STRIP.height - STRIP.top - STRIP.bottom);

  const rows = [];
  for (let mw = low; mw <= high; mw += 100) rows.push(mw);
  const hours = width < 560 ? [0, 6, 12, 18, 24] : [0, 3, 6, 9, 12, 15, 18, 21, 24];

  const marked = hover ?? (playhead === null ? null : Math.min(steps - 1, Math.round(playhead / stepMinutes)));
  const markedX = marked === null ? 0 : x(marked * stepMinutes);
  const returnEnd = Math.min(1440, plan.endMinute + plan.returnMinutes);

  function point(event: PointerEvent<SVGSVGElement>) {
    const across = event.clientX - event.currentTarget.getBoundingClientRect().left - PAD.left;
    const step = Math.round((across / (width - PAD.left - PAD.right)) * steps);
    setHover(Math.max(0, Math.min(steps - 1, step)));
  }

  function keys(event: KeyboardEvent) {
    const move = { ArrowLeft: -3, ArrowRight: 3 }[event.key];   // 15 minutes at a time
    if (event.key === 'Escape') setHover(null);
    if (!move) return;
    event.preventDefault();
    setHover(Math.max(0, Math.min(steps - 1, (marked ?? 216) + move)));
  }

  return (
    <figure className="chart">
      <figcaption>
        <b>Total electricity demand at each moment, in megawatts (MW)</b>
        <div className="legend">
          <span><i className="key key--forecast" />Expected without an event</span>
          <span><i className="key key--event" />Expected with this event</span>
          <span><i className="key key--limit" />Most the grid can safely supply, {limitMw} MW</span>
        </div>
      </figcaption>

      <div ref={box} className="chart__box">
        <svg width={width} height={fullHeight} tabIndex={0} role="img" onPointerMove={point} onPointerDown={point}
          onPointerLeave={() => setHover(null)} onBlur={() => setHover(null)} onKeyDown={keys}
          aria-label={`Total electricity demand through the day, in megawatts${temperatures ? ', with the temperature in Austin below' : ''}. Use the left and right arrow keys to read values, or open the table below.`}>
          {plan.groupIds.length > 0 && <>
          <rect className="window" x={x(plan.startMinute)} width={Math.max(0, x(plan.endMinute) - x(plan.startMinute))}
            y={PAD.top} height={height - PAD.top - PAD.bottom} />
          <rect className="window window--return" x={x(plan.endMinute)} width={x(returnEnd) - x(plan.endMinute)}
            y={PAD.top} height={height - PAD.top - PAD.bottom} />
          <text className="tick" x={x((plan.startMinute + plan.endMinute) / 2)} y={PAD.top - 10} textAnchor="middle">Event</text>
          </>}

          {rows.map((mw) => (
            <g key={mw}>
              <line className={mw === low ? 'axis' : 'grid'} x1={PAD.left} x2={width - PAD.right} y1={y(mw)} y2={y(mw)} />
              <text className="tick" x={PAD.left - 8} y={y(mw) + 4} textAnchor="end">{mw}</text>
            </g>
          ))}
          <text className="tick" x={0} y={PAD.top - 10}>MW</text>
          {hours.map((hour) => (
            <text key={hour} className="tick" x={x(hour * 60)} y={height - 8}
              textAnchor={hour === 0 ? 'start' : hour === 24 ? 'end' : 'middle'}>{clock(hour * 60).replace(':00', '')}</text>
          ))}

          <line className="limit" x1={PAD.left} x2={width - PAD.right} y1={y(limitMw)} y2={y(limitMw)} />
          <path className="line line--forecast" d={line(forecast)} />
          {load && <path className="line line--event" d={line(load)} />}

          {temperatures && (
            <g>
              <text className="strip" x={0} y={height + STRIP.top - 16}>Temperature in Austin (°F)</text>
              {[warmest, coolest].map((degrees) => (
                <g key={degrees}>
                  <line className="grid" x1={PAD.left} x2={width - PAD.right} y1={yTemp(degrees)} y2={yTemp(degrees)} />
                  <text className="tick" x={PAD.left - 8} y={yTemp(degrees) + 4} textAnchor="end">{degrees}°</text>
                </g>
              ))}
              <path className="line line--temperature" d={line(temperatures, yTemp)} />
            </g>
          )}

          {marked !== null && (
            <g>
              <line className="crosshair" x1={markedX} x2={markedX} y1={PAD.top} y2={height - PAD.bottom} />
              {temperatures && <>
                <line className="crosshair" x1={markedX} x2={markedX} y1={yTemp(warmest)} y2={yTemp(coolest)} />
                <circle className="dot dot--temperature" cx={markedX} cy={yTemp(temperatures[marked])} r={5} />
              </>}
              <circle className="dot dot--forecast" cx={markedX} cy={y(forecast[marked])} r={5} />
              {load && <circle className="dot dot--event" cx={markedX} cy={y(load[marked])} r={5} />}
            </g>
          )}
        </svg>

        {marked !== null && (
          <div className="tip" style={{
            bottom: fullHeight - height + 44, ...(markedX > width / 2 ? { right: width - markedX + 12 } : { left: markedX + 12 }),
          }}>
            <b>{clock(marked * stepMinutes)}</b>
            <span><i className="key key--forecast" />{forecast[marked].toFixed(0)} MW without an event</span>
            {load && <span><i className="key key--event" />{load[marked].toFixed(0)} MW with this event</span>}
            {temperatures && <span><i className="key key--temperature" />{temperatures[marked].toFixed(0)}°F in Austin</span>}
          </div>
        )}
      </div>

      <details className="table">
        <summary>Show the numbers as a table</summary>
        <div className="table__scroll">
          <table>
            <thead><tr><th>Time</th><th>Without an event (MW)</th><th>With this event (MW)</th>{temperatures && <th>Austin (°F)</th>}</tr></thead>
            <tbody>
              {forecast.map((mw, i) => i % 6 === 0 && (
                <tr key={i}><th>{clock(i * stepMinutes)}</th><td>{mw.toFixed(1)}</td><td>{load ? load[i].toFixed(1) : ''}</td>{temperatures && <td>{temperatures[i].toFixed(0)}</td>}</tr>
              ))}
            </tbody>
          </table>
        </div>
      </details>
    </figure>
  );
}
