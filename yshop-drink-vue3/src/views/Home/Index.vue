<template>
  <main class="overview">
    <header class="overview-header">
      <div class="overview-intro">
        <p v-if="todayLabel" class="overview-date">Hôm nay · {{ todayLabel }}</p>
        <h1 v-if="!dashboard">Tổng quan quán</h1>
        <h1 v-else-if="noSalesToday">Quán chưa có đơn nào hôm nay</h1>
        <h1 v-else>
          Hôm nay quán thu <span>{{ formatVnd(todayRevenue?.net ?? 0) }}</span
          >{{ headlineComparison }}
        </h1>
      </div>

      <div v-if="shops.length" class="branch-filter">
        <span id="dashboard-branch-label">Chi nhánh</span>
        <el-select
          v-model="shopId"
          aria-labelledby="dashboard-branch-label"
          placeholder="Chọn chi nhánh"
          size="large"
        >
          <el-option v-for="shop in shops" :key="shop.id" :label="shop.name" :value="shop.id" />
        </el-select>
      </div>
    </header>

    <div v-if="!canViewDashboard" class="surface status-panel">
      <p>Tài khoản của bạn chưa có quyền xem doanh thu.</p>
      <el-button v-if="hasPrepRoute" @click="openPrepQueue">Mở quầy pha chế</el-button>
    </div>
    <div v-else-if="errorMessage && !dashboard" class="surface status-panel" role="alert">
      <p>{{ errorMessage }}</p>
      <el-button @click="retry">Thử lại</el-button>
    </div>
    <div
      v-else-if="loadingShops || (!dashboard && shopId !== undefined)"
      class="surface status-panel"
    >
      <p role="status">Đang tải số liệu của quán…</p>
      <el-skeleton :rows="3" animated />
    </div>
    <div v-else-if="!dashboard" class="surface status-panel">
      <p>Chưa có chi nhánh để hiển thị.</p>
    </div>

    <template v-else>
      <p v-if="errorMessage" class="refresh-error" role="status">{{ errorMessage }}</p>
      <section class="metrics" aria-label="Kết quả kinh doanh hôm nay">
        <article
          v-for="(metric, index) in metrics"
          :key="metric.label"
          class="surface metric"
          :class="{ 'metric-primary': index === 0 }"
        >
          <h2>{{ metric.label }}</h2>
          <strong>{{ metric.display }}</strong>
          <p class="metric-trend" :class="metric.trend">
            <svg v-if="metric.trend" viewBox="0 0 12 12" width="12" height="12" aria-hidden="true">
              <path d="m6 2 5 7H1Z" fill="currentColor" />
            </svg>
            {{ metric.comparison }}
          </p>
        </article>
      </section>

      <section class="surface prep" aria-labelledby="prep-title">
        <div class="prep-intro">
          <div class="prep-icon" aria-hidden="true">
            <svg
              viewBox="0 0 24 24"
              width="24"
              height="24"
              fill="none"
              stroke="currentColor"
              stroke-width="1.7"
              stroke-linecap="round"
              stroke-linejoin="round"
            >
              <path
                d="M4 9h13v4a6.5 6.5 0 0 1-13 0ZM17 10h2a2 2 0 0 1 0 4h-2M3 21h17M8 6V3m5 3V3"
              />
            </svg>
          </div>
          <div>
            <h2 id="prep-title">Quầy pha chế</h2>
            <p>Tự cập nhật mỗi 30 giây</p>
          </div>
        </div>
        <dl>
          <div class="queue-status pending">
            <dt>Chờ pha</dt>
            <dd>{{ formatCount(dashboard.queue.pending) }}</dd>
          </div>
          <div class="queue-status preparing">
            <dt>Đang pha</dt>
            <dd>{{ formatCount(dashboard.queue.preparing) }}</dd>
          </div>
        </dl>
        <el-button v-if="hasPrepRoute" type="primary" @click="openPrepQueue">
          Mở quầy pha chế
          <svg
            viewBox="0 0 20 20"
            width="18"
            height="18"
            fill="none"
            stroke="currentColor"
            stroke-width="1.7"
            stroke-linecap="round"
            stroke-linejoin="round"
            aria-hidden="true"
          >
            <path d="M4 10h12m-5-5 5 5-5 5" />
          </svg>
        </el-button>
      </section>

      <div class="details">
        <section class="surface chart-panel">
          <div class="panel-heading">
            <div>
              <h2>Doanh thu 7 ngày</h2>
              <p>{{ revenueSources }}, sau khi trừ tiền hoàn.</p>
            </div>
            <span v-if="!emptyRevenue" class="chart-key"><span></span>Hôm nay</span>
          </div>
          <div class="chart-body">
            <Echart
              :options="chartOptions"
              width="100%"
              height="244px"
              role="img"
              :aria-label="chartDescription"
            />
            <p v-if="emptyRevenue" class="chart-empty"
              >Chưa phát sinh doanh thu trong 7 ngày qua.</p
            >
          </div>
        </section>
        <section class="surface ranking">
          <div class="panel-heading">
            <h2>Món bán chạy</h2>
            <el-radio-group v-model="period" aria-label="Khoảng thời gian của món bán chạy">
              <el-radio-button label="today">Hôm nay</el-radio-button>
              <el-radio-button label="week">7 ngày</el-radio-button>
            </el-radio-group>
          </div>
          <ol v-if="topDrinks.length">
            <li v-for="(drink, index) in topDrinks" :key="index">
              <DrinkCup :name="drink.title || ''" :size="40" />
              <div class="ranking-drink">
                <div class="ranking-label">
                  <span>{{ drink.title || 'Món chưa có tên' }}</span>
                  <strong>{{ formatCount(drink.cups) }} ly</strong>
                </div>
                <div class="ranking-track" aria-hidden="true">
                  <span :style="{ width: (drink.cups / topCups) * 100 + '%' }"></span>
                </div>
              </div>
            </li>
          </ol>
          <div v-else class="ranking-empty">
            <DrinkCup name="Trà sữa" :size="80" />
            <p>Chưa có món nào được bán trong khoảng này.</p>
            <el-button v-if="hasPrepRoute" @click="openPrepQueue">Xem quầy pha chế</el-button>
          </div>
        </section>
      </div>
    </template>
  </main>
</template>

<script setup lang="ts">
import { computed, onActivated, onDeactivated, onMounted, onUnmounted, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import type { EChartsOption } from 'echarts'
import { getOwnerDashboard, type OwnerDashboard } from '@/api/mall/order/dashboard'
import { getGuestOrderShops, type GuestOrderShop } from '@/api/mall/order/storeOrder/guest'
import DrinkCup from '@/components/DrinkCup/index.vue'
import { Echart } from '@/components/Echart'
import { useUserStore } from '@/store/modules/user'
import { formatMoney } from '@/utils/formatMoney'

const DEMO_SHOP_ID = 91001
const PREP_ROUTE = 'StoreOrderWork'
const REFRESH_MS = 30_000
// VietQR mô phỏng chỉ có ở bản demo.
const revenueSources =
  import.meta.env.VITE_GUEST_VIETQR_ENABLED === 'true'
    ? 'Tiền mặt, chuyển khoản và VietQR mô phỏng'
    : 'Tiền mặt và chuyển khoản'

const router = useRouter()
const userStore = useUserStore()
const canViewDashboard = computed(() => {
  const permissions = userStore.getPermissions
  return (
    userStore.getRoles.includes('super_admin') ||
    permissions.includes('*:*:*') ||
    (permissions.includes('order:store-order:query') &&
      permissions.includes('order:store-order:guest-cash'))
  )
})
const hasPrepRoute = router.hasRoute(PREP_ROUTE)
const openPrepQueue = () =>
  router.push({
    name: PREP_ROUTE,
    query: shopId.value === undefined ? {} : { shopId: String(shopId.value) }
  })

const shops = ref<GuestOrderShop[]>([])
const shopId = ref<number>()
const dashboard = ref<OwnerDashboard>()
const period = ref<'today' | 'week'>('today')
const loadingShops = ref(false)
const errorMessage = ref('')
let timer: number | undefined
let requestId = 0
let loadingDashboard = false
let active = false

const formatCount = new Intl.NumberFormat('vi-VN').format
const formatVnd = (value: string | number) => formatMoney(value, 'VND')
const shortDate = (day: string) => {
  const [, month, date] = day.split('-')
  return `${date}/${month}`
}
const todayRevenue = computed(() => dashboard.value?.revenue.at(-1))
const yesterdayRevenue = computed(() => {
  const candidate = dashboard.value?.revenue.at(-2)
  const current = todayRevenue.value
  if (!candidate || !current) return undefined
  const elapsed = Date.parse(current.date) - Date.parse(candidate.date)
  return elapsed === 86_400_000 ? candidate : undefined
})
const hasYesterdaySales = computed(
  () =>
    !!yesterdayRevenue.value &&
    ((dashboard.value?.yesterday?.orders ?? 0) > 0 || Number(yesterdayRevenue.value.net) !== 0)
)
const formatPercent = new Intl.NumberFormat('vi-VN', { maximumFractionDigits: 1 }).format
const headlineComparison = computed(() => {
  const previous = Number(yesterdayRevenue.value?.net ?? 0)
  const current = Number(todayRevenue.value?.net ?? 0)
  if (!hasYesterdaySales.value || previous <= 0) return ''
  const change = ((current - previous) / previous) * 100
  const percent = formatPercent(Math.abs(change))
  if (percent === '0') return ', bằng hôm qua'
  return ', ' + (change > 0 ? 'tăng ' : 'giảm ') + percent + '% so với hôm qua'
})
const noSalesToday = computed(
  () => dashboard.value?.today.orders === 0 && Number(todayRevenue.value?.net ?? 0) === 0
)
const todayLabel = computed(() => {
  const date = todayRevenue.value?.date
  return date ? shortDate(date) + '/' + date.slice(0, 4) : ''
})
const topDrinks = computed(
  () => (period.value === 'today' ? dashboard.value?.topToday : dashboard.value?.topWeek) ?? []
)

const topCups = computed(() => Math.max(1, ...topDrinks.value.map(({ cups }) => cups)))

const metrics = computed(() => {
  const data = dashboard.value
  if (!data) return []
  const makeMetric = (
    label: string,
    today: string | number,
    yesterday: string | number,
    format: (value: number) => string
  ) => {
    const change = Number(today) - Number(yesterday)
    return {
      label,
      display: format(Number(today)),
      trend: !hasYesterdaySales.value || change === 0 ? '' : change > 0 ? 'up' : 'down',
      comparison: !hasYesterdaySales.value
        ? 'Hôm qua chưa có số liệu bán'
        : change === 0
          ? 'Bằng hôm qua'
          : (change > 0 ? 'Tăng ' : 'Giảm ') + format(Math.abs(change)) + ' so với hôm qua'
    }
  }
  return [
    makeMetric(
      'Doanh thu',
      todayRevenue.value?.net ?? '0',
      yesterdayRevenue.value?.net ?? '0',
      formatVnd
    ),
    makeMetric('Đơn đã bán', data.today.orders, data.yesterday?.orders ?? 0, formatCount),
    makeMetric('Ly đã bán', data.today.cups, data.yesterday?.cups ?? 0, formatCount),
    makeMetric(
      'Trung bình mỗi đơn',
      data.today.averageValue,
      data.yesterday?.averageValue ?? 0,
      formatVnd
    )
  ]
})

const chartDescription = computed(() =>
  dashboard.value?.revenue
    .map(({ date, net }) => `${shortDate(date)}: ${formatVnd(net)}`)
    .join(', ')
)
const axisNumber = new Intl.NumberFormat('vi-VN', { notation: 'compact', maximumFractionDigits: 1 })
const emptyRevenue = computed(() =>
  (dashboard.value?.revenue ?? []).every(({ net }) => Number(net) === 0)
)
const chartOptions = computed<EChartsOption>(() => {
  const points = dashboard.value?.revenue ?? []
  const styles = getComputedStyle(document.documentElement)
  const token = (name: string) => styles.getPropertyValue(name).trim()
  const brand = token('--sd-brand')
  const accent = token('--sd-accent')
  const ink = token('--sd-shell-secondary')
  const line = token('--sd-shell-line')
  const empty = emptyRevenue.value
  return {
    animation: false,
    textStyle: { fontFamily: token('--sd-font') },
    grid: { top: 16, right: 8, bottom: 10, left: 4, containLabel: true },
    tooltip: {
      trigger: 'axis',
      valueFormatter: (value) => formatVnd(String(value)),
      backgroundColor: token('--sd-shell-surface'),
      borderColor: line,
      textStyle: { color: ink }
    },
    xAxis: {
      type: 'category',
      data: points.map(({ date }) => shortDate(date)),
      axisTick: { show: false },
      axisLine: { lineStyle: { color: line } },
      axisLabel: {
        interval: 0,
        fontSize: 13,
        color: ink,
        formatter: (label, index) =>
          index === points.length - 1 ? '{today|' + label + '}' : label,
        rich: { today: { color: token('--sd-shell-active-ink'), fontWeight: 700, fontSize: 13 } }
      }
    },
    yAxis: {
      type: 'value',
      minInterval: 1,
      max: empty ? 1 : undefined,
      splitNumber: empty ? 1 : 4,
      splitLine: { show: !empty, lineStyle: { color: line, type: 'dashed' } },
      axisLabel: {
        color: ink,
        fontSize: 13,
        formatter: (value: number) => (!empty || value === 0 ? axisNumber.format(value) : '')
      }
    },
    series: [
      {
        name: 'Thực thu',
        type: 'bar',
        barMaxWidth: 48,
        data: points.map(({ date, net }) => ({
          value: Number(net),
          itemStyle: {
            color: date === todayRevenue.value?.date ? accent : brand,
            borderRadius: Number(net) < 0 ? [0, 0, 6, 6] : [6, 6, 0, 0]
          }
        }))
      }
    ]
  }
})

const loadDashboard = async (quiet = false) => {
  if (!active || shopId.value === undefined || loadingDashboard) return
  const currentRequest = ++requestId
  loadingDashboard = true
  try {
    const data = await getOwnerDashboard(shopId.value, quiet)
    if (currentRequest === requestId) {
      dashboard.value = data
      errorMessage.value = ''
    }
  } catch {
    if (currentRequest === requestId) {
      errorMessage.value = dashboard.value
        ? 'Chưa cập nhật được số liệu. Đang hiển thị lần tải gần nhất.'
        : 'Không tải được số liệu của chi nhánh.'
    }
  } finally {
    if (currentRequest === requestId) loadingDashboard = false
  }
}

const loadShops = async () => {
  loadingShops.value = true
  errorMessage.value = ''
  try {
    shops.value = await getGuestOrderShops()
    shopId.value = (shops.value.find(({ id }) => id === DEMO_SHOP_ID) ?? shops.value[0])?.id
  } catch {
    errorMessage.value = 'Không tải được danh sách chi nhánh.'
  } finally {
    loadingShops.value = false
  }
}

const retry = () => (shopId.value === undefined ? loadShops() : loadDashboard())
watch(
  shopId,
  () => {
    requestId++
    loadingDashboard = false
    dashboard.value = undefined
    errorMessage.value = ''
    void loadDashboard()
  },
  { flush: 'sync' }
)

const startRefresh = () => {
  if (active || !canViewDashboard.value) return
  active = true
  if (!shops.value.length && !loadingShops.value) void loadShops()
  else void loadDashboard()
  timer = window.setInterval(() => {
    if (!document.hidden) void loadDashboard(true)
  }, REFRESH_MS)
}

const stopRefresh = () => {
  active = false
  requestId++
  loadingDashboard = false
  window.clearInterval(timer)
}

onMounted(startRefresh)
onActivated(startRefresh)
onDeactivated(stopRefresh)
onUnmounted(stopRefresh)
</script>

<style scoped>
.overview {
  max-width: 1440px;
  margin: 0 auto;
  display: grid;
  gap: var(--sd-s5);
  color: var(--sd-shell-ink);
  font-variant-numeric: tabular-nums;
}

.overview :where(h1, h2, p) {
  margin: 0;
}

.overview p {
  color: var(--el-text-color-secondary);
  font-size: var(--sd-fs-small);
  line-height: 1.45;
}

.overview-header {
  display: flex;
  align-items: flex-end;
  justify-content: space-between;
  gap: var(--sd-s5);
  padding: var(--sd-s2) 0 var(--sd-s1);
}

.overview-intro {
  max-width: 790px;
}

.overview .overview-date {
  margin-bottom: var(--sd-s2);
  color: var(--sd-shell-active-ink);
  font-weight: var(--sd-fw-semi);
}

.overview h1 {
  font-size: clamp(28px, 2.8vw, var(--sd-fs-display));
  font-weight: var(--sd-fw-bold);
  letter-spacing: -0.035em;
  line-height: 1.16;
  text-wrap: balance;
}

.overview h1 span {
  color: var(--sd-shell-active-ink);
  white-space: nowrap;
}

.overview h2 {
  font-size: var(--sd-fs-h2);
  font-weight: var(--sd-fw-bold);
  line-height: 1.2;
}

.branch-filter {
  display: grid;
  flex: 0 1 224px;
  gap: var(--sd-s2);
  min-width: min(100%, 200px);
  color: var(--sd-shell-secondary);
  font-size: var(--sd-fs-small);
  font-weight: var(--sd-fw-semi);
}

.branch-filter :deep(.el-select) {
  width: 100%;
}

.branch-filter :deep(.el-select__wrapper) {
  --el-border-color: color-mix(in srgb, var(--sd-muted) 85%, var(--sd-shell-line));
}

.surface {
  min-width: 0;
  padding: var(--sd-s6);
  border-radius: var(--sd-r-md);
  background: var(--sd-shell-surface);
  box-shadow: var(--sd-shadow-1);
}

.status-panel {
  display: grid;
  min-height: 130px;
  align-content: center;
  justify-items: start;
  gap: var(--sd-s3);
}

.metrics {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: var(--sd-s4);
}

.metric h2 {
  color: var(--el-text-color-secondary);
  font-size: var(--sd-fs-small);
  font-weight: var(--sd-fw-semi);
}

.metric strong {
  display: block;
  margin: var(--sd-s2) 0;
  font-size: clamp(24px, 2.55vw, 34px);
  font-weight: var(--sd-fw-bold);
  letter-spacing: -0.04em;
  line-height: 1.1;
  overflow-wrap: anywhere;
}

.metric-primary {
  background: var(--sd-shell-active);
}

.metric-primary strong {
  color: var(--sd-shell-active-ink);
}

.overview .metric-trend {
  display: flex;
  align-items: baseline;
  gap: var(--sd-s1);
  font-size: var(--sd-fs-caption);
}

.metric-trend svg {
  flex: none;
}

.overview .metric-trend.up {
  color: color-mix(in srgb, var(--sd-done) 55%, var(--sd-shell-ink));
}

.overview .metric-trend.down {
  color: color-mix(in srgb, var(--sd-danger) 62%, var(--sd-shell-ink));
}

.metric-trend.down svg {
  transform: rotate(180deg);
}

.prep,
.prep-intro {
  display: flex;
  align-items: center;
  gap: var(--sd-s4);
}

.prep {
  flex-wrap: wrap;
  justify-content: space-between;
  padding-block: var(--sd-s4);
}

.prep-icon {
  display: grid;
  width: 48px;
  height: 48px;
  flex: none;
  place-items: center;
  border-radius: var(--sd-r-md);
  background: var(--sd-shell-active);
  color: var(--sd-shell-active-ink);
}

.prep p,
.chart-panel p {
  margin-top: var(--sd-s1);
}

.prep dl {
  display: flex;
  flex-wrap: wrap;
  gap: var(--sd-s2);
  margin: 0;
}

.queue-status {
  display: flex;
  align-items: center;
  gap: var(--sd-s2);
  padding: var(--sd-s2) var(--sd-s3);
  border-radius: var(--sd-r-pill);
  font-size: var(--sd-fs-caption);
  font-weight: var(--sd-fw-semi);
  color: var(--sd-ink);
}

.queue-status.pending {
  background: var(--sd-pending-soft);
}

.queue-status.preparing {
  background: var(--sd-preparing-soft);
}

.queue-status dt {
  display: flex;
  align-items: center;
  gap: var(--sd-s2);
}

.queue-status dt::before,
.chart-key span {
  width: 8px;
  height: 8px;
  flex: none;
  border-radius: var(--sd-r-pill);
  content: '';
}

.pending dt::before {
  background: var(--sd-pending);
}

.preparing dt::before {
  background: var(--sd-preparing);
}

.queue-status dd {
  margin: 0;
  font-size: var(--sd-fs-h2);
  font-weight: var(--sd-fw-bold);
  line-height: 1;
}

.prep button svg {
  margin-left: var(--sd-s2);
}

.details {
  display: grid;
  grid-template-columns: minmax(0, 1.6fr) minmax(0, 1fr);
  gap: var(--sd-s4);
}

.panel-heading {
  display: flex;
  justify-content: space-between;
  align-items: center;
  flex-wrap: wrap;
  gap: var(--sd-s3);
  margin-bottom: var(--sd-s4);
}

.chart-key {
  display: inline-flex;
  align-items: center;
  gap: var(--sd-s2);
  color: var(--sd-shell-secondary);
  font-size: var(--sd-fs-caption);
  white-space: nowrap;
}

.chart-key span {
  background: var(--sd-accent);
}

.chart-body {
  position: relative;
}

.chart-body .chart-empty {
  position: absolute;
  inset: 0;
  display: grid;
  place-content: center;
  margin: 0;
  padding: var(--sd-s4);
  text-align: center;
  pointer-events: none;
}

.ranking :deep(.el-radio-group) {
  flex-wrap: nowrap;
  gap: var(--sd-s1);
}

.ranking :deep(.el-radio-button__inner) {
  display: grid;
  min-height: 40px;
  place-items: center;
  padding: var(--sd-s2) var(--sd-s3);
  border: 1px solid var(--sd-shell-line);
  border-radius: var(--sd-r-pill) !important;
  font-size: var(--sd-fs-caption);
  white-space: nowrap;
}

.ranking :deep(.el-radio-button__original-radio:checked + .el-radio-button__inner) {
  border-color: var(--sd-shell-active-ink);
  background: var(--sd-shell-active);
  box-shadow: none;
  color: var(--sd-shell-active-ink);
  font-weight: var(--sd-fw-semi);
}

.ranking :deep(.el-radio-button__original-radio:focus-visible + .el-radio-button__inner) {
  outline: 2px solid var(--el-color-primary);
  outline-offset: 2px;
}

.ranking ol {
  display: grid;
  gap: var(--sd-s3);
  padding: 0;
  margin: 0;
  list-style: none;
}

.ranking li {
  display: grid;
  grid-template-columns: auto minmax(0, 1fr);
  align-items: center;
  gap: var(--sd-s3);
}

.ranking-label {
  display: flex;
  justify-content: space-between;
  align-items: baseline;
  gap: var(--sd-s2);
  font-size: var(--sd-fs-small);
  font-weight: var(--sd-fw-semi);
}

.ranking-label strong {
  color: var(--sd-shell-secondary);
  font-size: var(--sd-fs-caption);
  white-space: nowrap;
}

.ranking-track {
  height: 6px;
  margin-top: var(--sd-s2);
  overflow: hidden;
  border-radius: var(--sd-r-pill);
  background: var(--sd-shell-active);
}

.ranking-track span {
  display: block;
  height: 100%;
  border-radius: inherit;
  background: var(--sd-brand);
}

.ranking-empty {
  min-height: 232px;
  display: grid;
  place-content: center;
  justify-items: center;
  gap: var(--sd-s4);
  text-align: center;
}

.ranking-empty :deep(svg) {
  opacity: 0.3;
}

.ranking-empty .el-button {
  min-height: 44px;
}

.overview .refresh-error {
  color: color-mix(in srgb, var(--sd-danger) 62%, var(--sd-shell-ink));
}

@media (max-width: 1150px) {
  .metrics {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}

@media (max-width: 1050px) {
  .details {
    grid-template-columns: minmax(0, 1fr);
  }
}

@media (max-width: 900px) {
  .overview-header {
    align-items: flex-start;
    flex-wrap: wrap;
  }

  .overview {
    gap: var(--sd-s4);
  }

  .surface {
    padding: var(--sd-s4);
  }
}

@media (min-width: 768px) and (max-width: 900px) {
  .overview-header {
    display: grid;
    grid-template-columns: 1fr minmax(0, 200px);
    align-items: end;
    gap: var(--sd-s3);
  }

  .overview-intro {
    display: contents;
  }

  .overview-date {
    align-self: end;
  }

  .overview h1 {
    grid-row: 2;
    grid-column: 1 / -1;
  }

  .branch-filter {
    grid-row: 1;
    grid-column: 2;
    min-width: 0;
  }
}

@media (max-width: 767px) {
  .ranking :deep(.el-radio-button__inner),
  .branch-filter :deep(.el-select__wrapper) {
    min-height: 44px;
  }
}

@media (max-width: 480px) {
  .surface {
    padding: var(--sd-s4);
  }

  .branch-filter {
    flex-basis: 100%;
  }
}
</style>
