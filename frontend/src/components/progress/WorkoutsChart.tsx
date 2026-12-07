import { useState } from 'react'
import type { WeekCount } from '../../profile/progress'

// workouts per week as columns, this week on the right. one series so no legend, the title says what it is.
// hovering (or tabbing to) a week shows its count, and there's a hidden table for screen readers

const WIDTH = 800
const HEIGHT = 220
const PAD = { top: 20, right: 8, bottom: 28, left: 28 }
const BAR_MAX = 24 // columns never get thicker than this, the rest of the slot is air
const BAR_COLOR = '#257de0'
const TEXT = '#191919'
const MUTED = '#666666'
const GRID = '#e2e2e2'

// a column with a 4px rounded top and a square bottom on the baseline
function columnPath(x: number, y: number, w: number, base: number): string {
  const r = Math.min(4, base - y, w / 2)
  return `M${x},${base} V${y + r} Q${x},${y} ${x + r},${y} H${x + w - r} Q${x + w},${y} ${x + w},${y + r} V${base} Z`
}

function WorkoutsChart({ weeks }: { weeks: WeekCount[] }) {
  const [hovered, setHovered] = useState<number | null>(null)

  const top = Math.max(3, ...weeks.map((w) => w.workouts)) // at least 0-3 so a quiet week isn't a giant bar
  const ticks = [0, Math.round(top / 2), top].filter((t, i, all) => all.indexOf(t) === i)
  const plotW = WIDTH - PAD.left - PAD.right
  const plotH = HEIGHT - PAD.top - PAD.bottom
  const base = PAD.top + plotH
  const band = plotW / weeks.length
  const barW = Math.min(BAR_MAX, band * 0.6)
  const yFor = (value: number) => base - (value / top) * plotH
  const last = weeks.length - 1

  const tip = hovered === null ? null : weeks[hovered]

  return (
    <div className="progress-chart">
      <svg viewBox={`0 0 ${WIDTH} ${HEIGHT}`} role="img" aria-label="Workouts logged per week, last 8 weeks">
        {ticks.map((tick) => (
          <g key={tick}>
            <line x1={PAD.left} x2={WIDTH - PAD.right} y1={yFor(tick)} y2={yFor(tick)} stroke={tick === 0 ? MUTED : GRID} strokeWidth={1} />
            <text x={PAD.left - 6} y={yFor(tick) + 4} textAnchor="end" fontSize={11} fill={MUTED}>
              {tick}
            </text>
          </g>
        ))}

        {weeks.map((week, i) => {
          const x = PAD.left + band * i + (band - barW) / 2
          const y = yFor(week.workouts)
          const showValue = i === last || i === hovered
          return (
            <g key={week.weekOf}>
              {week.workouts > 0 && (
                <path d={columnPath(x, y, barW, base)} fill={BAR_COLOR} opacity={hovered === null || hovered === i ? 1 : 0.55} />
              )}
              {showValue && (
                <text x={x + barW / 2} y={y - 6} textAnchor="middle" fontSize={12} fill={TEXT}>
                  {week.workouts}
                </text>
              )}
              <text x={x + barW / 2} y={HEIGHT - 8} textAnchor="middle" fontSize={10} fill={i === last ? TEXT : MUTED}>
                {i === last ? 'THIS WK' : week.label}
              </text>
              {/* the whole slot is the hover target, much easier to hit than a thin column */}
              <rect
                x={PAD.left + band * i}
                y={PAD.top}
                width={band}
                height={plotH}
                fill="transparent"
                tabIndex={0}
                aria-label={`Week of ${week.label}: ${week.workouts} workouts`}
                onMouseEnter={() => setHovered(i)}
                onMouseLeave={() => setHovered(null)}
                onFocus={() => setHovered(i)}
                onBlur={() => setHovered(null)}
              />
            </g>
          )
        })}
      </svg>

      {tip && hovered !== null && (
        <div
          className="progress-tooltip"
          style={{ left: `${((PAD.left + band * hovered + band / 2) / WIDTH) * 100}%` }}
          aria-hidden="true"
        >
          <small>WEEK OF {tip.label}</small>
          <strong>
            {tip.workouts} {tip.workouts === 1 ? 'WORKOUT' : 'WORKOUTS'}
          </strong>
        </div>
      )}

      <table className="visually-hidden">
        <caption>Workouts logged per week</caption>
        <thead>
          <tr>
            <th>Week of</th>
            <th>Workouts</th>
          </tr>
        </thead>
        <tbody>
          {weeks.map((week) => (
            <tr key={week.weekOf}>
              <td>{week.label}</td>
              <td>{week.workouts}</td>
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  )
}

export default WorkoutsChart
