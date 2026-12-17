export interface DashboardPeriodInfo {
  fromDate: string
  toDate: string
  days: number
  timezone: string
  allBranches: boolean
  branchId: string | null
  branchName: string
}

export interface DashboardKpiMetrics {
  totalRevenue: number
  netSales: number
  totalHpp: number
  grossProfit: number
  grossMarginPercent: number
  totalTransactions: number
  averageOrderValue: number
  totalServiceCharge: number
  totalTaxAmount: number
}

export interface DailyProfitPoint {
  date: string
  revenue: number
  hpp: number
  grossProfit: number
  transactions: number
}

export interface BranchBreakdown {
  branchId: string
  branchCode: string
  branchName: string
  revenue: number
  hpp: number
  grossProfit: number
  grossMarginPercent: number
  transactions: number
}

export interface MenuPerformance {
  productId: string
  sku: string
  productName: string
  qtySold: number
  revenue: number
  hpp: number
  grossProfit: number
  marginPercent: number
}

export interface AnomalySignal {
  hasAnomaly: boolean
  severity: string
  voidAnomalyDetected: boolean
  nightShiftVoidCount: number
  totalVoidCount7d: number
  voidedAmount7d: number
  topVoidBranchId: string | null
  topVoidBranchName: string | null
  lowStockCount: number
  outOfStockCount: number
  suggestedAiPrompt: string | null
}

export interface DashboardSummary {
  period: DashboardPeriodInfo
  kpis: DashboardKpiMetrics
  dailyTrend: DailyProfitPoint[]
  branchBreakdown: BranchBreakdown[]
  topItems: MenuPerformance[]
  slowItems: MenuPerformance[]
  anomalySignal: AnomalySignal
}

export interface DashboardFilters {
  days?: number
  fromDate?: string
  toDate?: string
}
