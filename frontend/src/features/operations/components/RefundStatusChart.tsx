import {
  PieChart,
  Pie,
  Cell,
  Tooltip,
  ResponsiveContainer,
  Legend,
} from 'recharts'
import { Card, CardHeader } from '../../../components/ui/Card'
import { REFUND_STATUS_COLORS } from './chartTheme'
import type { RefundStatusSlice } from '../types/operations'

interface RefundStatusChartProps {
  data: RefundStatusSlice[]
}

/**
 * Refund-status breakdown (Pending / Approved / Paid / Failed) as a
 * donut chart, colored from the shared status palette.
 */
export function RefundStatusChart({ data }: RefundStatusChartProps) {
  const total = data.reduce((sum, slice) => sum + slice.count, 0)

  return (
    <Card className="p-5">
      <CardHeader
        title="Refund status breakdown"
        description="Distribution of refunds by payment status."
      />
      <div className="mt-2 h-64 w-full">
        <ResponsiveContainer width="100%" height="100%">
          <PieChart>
            <Pie
              data={data}
              dataKey="count"
              nameKey="status"
              cx="50%"
              cy="50%"
              innerRadius={54}
              outerRadius={84}
              paddingAngle={2}
              stroke="none"
            >
              {data.map((slice) => (
                <Cell
                  key={slice.status}
                  fill={REFUND_STATUS_COLORS[slice.status]}
                />
              ))}
            </Pie>
            <Tooltip
              contentStyle={{
                borderRadius: 8,
                border: '1px solid #e2e8f0',
                fontSize: 12,
              }}
              formatter={(value, name) => {
                const count = Number(value)
                const pct = total ? Math.round((count / total) * 100) : 0
                return [`${count} (${pct}%)`, String(name)]
              }}
            />
            <Legend
              iconType="circle"
              wrapperStyle={{ fontSize: 12, paddingTop: 8 }}
            />
          </PieChart>
        </ResponsiveContainer>
      </div>
    </Card>
  )
}
