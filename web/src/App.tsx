import { useEffect, useState } from 'react';
import { getDay, type Day } from './api';
import Planner from './Planner';
import { savedEvent } from './saved';
import { austinDate } from './time';

const HOTTEST = '2023-08-17';   // Austin's highest temperature from 2021 to 2025
const FIRST = '2021-01-01';

type Choice = 'demo' | 'today' | 'past';
const CHOICES: [Choice, string][] = [['demo', 'Demo day'], ['today', 'Austin today'], ['past', 'Austin on a past day']];

/** Picks the day to plan for and loads it. Planner does the rest. */
export default function App() {
  const [choice, setChoice] = useState<Choice>('demo');
  const [date, setDate] = useState(HOTTEST);
  const [day, setDay] = useState<Day | null>(null);
  const [problem, setProblem] = useState('');
  const asked = choice === 'past' ? date : choice;

  // Every choice loads a day. A newer choice ignores the older answer.
  useEffect(() => {
    let current = true;
    setDay(null);
    setProblem('');
    getDay(asked)
      .then((answer) => { if (current) setDay(answer); })
      .catch((e: Error) => { if (current) setProblem(e.message); });
    return () => { current = false; };
  }, [asked]);

  const weather = day?.weather;

  return (
    <main className="page">
      <header className="top">
        <p className="brand">Evenload</p>
        <p className="note">
          {choice === 'demo'
            ? 'Simulated data for a made-up utility'
            : <>Real Austin weather from <a href="https://open-meteo.com/">Open-Meteo</a>, estimated demand for a made-up utility</>}
        </p>
      </header>

      <div className="days">
        <fieldset className="days__choices">
          <legend className="hidden">Day to plan for</legend>
          {CHOICES.map(([value, name]) => (
            <label key={value}>
              <input type="radio" name="day" checked={choice === value} onChange={() => setChoice(value)} />{name}
            </label>
          ))}
        </fieldset>
        {choice === 'past' && (
          <input type="date" aria-label="Past date" defaultValue={date} min={FIRST} max={austinDate(-7)} required
            onChange={(e) => { if (e.target.validity.valid) setDate(e.target.value); }} />
        )}
        {weather && (
          <p className="note">{weather.live ? 'Forecast high' : 'High'} {weather.highF.toFixed(0)}°F, low {weather.lowF.toFixed(0)}°F</p>
        )}
      </div>

      {day
        ? <Planner key={day.id} day={day} approved={savedEvent(day.id)} />
        : <p className="loading" role="status">{problem || 'Loading the forecast…'}</p>}
    </main>
  );
}
