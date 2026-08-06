import {
  BarChart,
  Bar,
  XAxis,
  YAxis,
  CartesianGrid,
  Tooltip,
  ResponsiveContainer,
  Cell,
} from 'recharts'
import { Card, CardHeader } from '../../../components/ui/Card'
import { CHART_COLORS } from './chartTheme'
import type { AgeingBucket } from '../types/operations'

interface AgeingChartProps {
  data: AgeingBucket[]
}

/**
 * Return-ageing distribution across 0–2 / 3–5 / 6+ day buckets. Older
 * buckets are tinted with warmer/danger tones to draw attention to
 * slow-moving returns.
 */
export function AgeingChart({ data }: AgeingChartProps) {
  const barColor = (index: number) => {
    if (index === 0) return CHART_COLORS.accent
    if (index === 1) return CHART_COLORS.pending
    return CHART_COLORS.danger
  }

  return (
    <Card className="p-5">
      <CardHeader
        title="Return ageing"
        description="How long returns are taking to process."
      />
      <div className="mt-2 h-64 w-full">
        <ResponsiveContainer width="100%" height="100%">
          <BarChart
            data={data}
            margin={{ top: 8, right: 8, bottom: 0, left: -16 }}
          >
            <CartesianGrid
              strokeDasharray="3 3"
              stroke={CHART_COLORS.grid}
              vertical={false}
            />
            <XAxis
              dataKey="bucket"
              tick={{ fontSize: 12, fill: CHART_COLORS.axis }}
              tickLine={false}
              axisLine={{ stroke: CHART_COLORS.grid }}
            />
            <YAxis
              allowDecimals={false}
              tick={{ fontSize: 12, fill: CHART_COLORS.axis }}
              tickLine={false}
              axisLine={false}
            />
            <Tooltip
              cursor={{ fill: CHART_COLORS.grid, opacity: 0.4 }}
              contentStyle={{
                borderRadius: 8,
                border: `1px solid ${CHART_COLORS.grid}`,
                fontSize: 12,
              }}
              formatter={(value) => [`${Number(value)} returns`, 'Count']}
            />
            <Bar dataKey="count" radius={[4, 4, 0, 0]} maxBarSize={64}>
              {data.map((entry, index) => (
                <Cell key={entry.bucket} fill={barColor(index)} />
              ))}
            </Bar>
          </BarChart>
        </ResponsiveContainer>
      </div>
    </Card>
  )
}
