<template>
  <section v-loading="loading" class="desk-panel payos-day" :aria-busy="loading">
    <h2>Đối soát payOS theo ngày</h2>
    <el-form class="desk-tools" inline @submit.prevent="refresh">
      <el-form-item label="Ngày">
        <el-date-picker v-model="day" type="date" format="DD/MM/YYYY" value-format="YYYY-MM-DD" :clearable="false" aria-label="Ngày đối soát" @change="refresh" />
      </el-form-item>
      <el-form-item><el-button native-type="submit">Làm mới</el-button></el-form-item>
    </el-form>
    <template v-if="summary">
      <dl class="desk-metrics">
        <div class="desk-metric desk-metric--net">
          <dt>payOS báo đã nhận</dt>
          <dd>{{ money(summary.received) }}<span class="desk-subtle">{{ summary.entries }} giao dịch</span></dd>
        </div>
        <div class="desk-metric" data-tone="done">
          <dt>Đã tính vào đơn</dt>
          <dd>{{ money(inOrders) }}<span class="desk-subtle">{{ money(summary.matched) }} tự khớp</span></dd>
        </div>
        <div class="desk-metric">
          <dt>Đã trả lại khách</dt>
          <dd>{{ money(summary.returned) }}</dd>
        </div>
        <div class="desk-metric" :data-tone="unplaced === '0' ? 'done' : 'danger'">
          <dt>Chưa có chỗ trong sổ</dt>
          <dd>{{ money(unplaced) }}<span v-if="summary.noted !== '0'" class="desk-subtle">{{ money(summary.noted) }} mới chỉ ghi chú</span></dd>
        </div>
      </dl>
      <p>
        So <strong>{{ money(summary.received) }}</strong> với tổng tiền vào qua payOS trong ứng dụng ngân hàng hoặc trang payOS.
        Tiền ra đã ghi trong ngày: <strong>{{ money(summary.sentOut) }}</strong> chuyển khoản trả khách, gồm cả hoàn đơn.
      </p>
      <p class="desk-subtle">Ngày tính theo lúc hệ thống nhận được. Giao dịch sát nửa đêm có thể nằm ở ngày kế bên trên sao kê. Chuyển khoản ghi tay không nằm ở đây.</p>
      <el-table class="desk-table" :data="rows" row-key="id">
        <el-table-column label="Giao dịch" min-width="160">
          <template #default="{ row }"><strong>{{ row.reference }}</strong><div class="desk-subtle">{{ formatDate(new Date(row.receivedAt), 'HH:mm:ss') }}</div></template>
        </el-table-column>
        <el-table-column label="Số tiền" min-width="110"><template #default="{ row }">{{ money(row.amount) }}</template></el-table-column>
        <el-table-column label="Đơn" min-width="80"><template #default="{ row }">{{ row.orderNumber ? '#' + row.orderNumber : '—' }}</template></el-table-column>
        <el-table-column label="Đã đi đâu" min-width="240">
          <template #default="{ row }">
            <template v-if="row.outcome === 'SETTLED'">Tự ghi vào đơn</template>
            <template v-else-if="row.handled">{{ describeHandled(row.handled, money) }}</template>
            <DeskBadge v-else tone="pending">Chưa xử lý · {{ REASONS[row.reason as keyof typeof REASONS] ?? row.reason }}</DeskBadge>
          </template>
        </el-table-column>
        <template #empty><DeskEmpty message="Không có giao dịch payOS trong ngày" /></template>
      </el-table>
      <Pagination v-model:page="pageNo" v-model:limit="pageSize" :total="total" @pagination="load" />
    </template>
  </section>
</template>

<script setup lang="ts">
import { getVietQrDay, type VietQrDay, type VietQrReview } from '@/api/mall/order/storeOrder/vietQrReview'
import { formatMoney } from '@/utils/formatMoney'
import { formatDate } from '@/utils/formatTime'
import DeskBadge from '../guestDesk/DeskBadge.vue'
import DeskEmpty from '../guestDesk/DeskEmpty.vue'
import { describeHandled, REASONS } from './resolution.mjs'

const props = defineProps<{ shopId: number }>()
// Ngày hôm nay ở Việt Nam, dù máy đang đặt múi giờ khác.
const day = ref(new Date(Date.now() + 7 * 3_600_000).toISOString().slice(0, 10))
const summary = ref<VietQrDay['summary']>()
const rows = ref<VietQrReview[]>([])
const total = ref(0)
const pageNo = ref(1)
const pageSize = ref(20)
const loading = ref(false)
let latestRequest = 0

const money = (amount: string) => formatMoney(amount, 'VND')
const inOrders = computed(() => String(Number(summary.value?.matched ?? 0) + Number(summary.value?.applied ?? 0)))
const unplaced = computed(() => String(Number(summary.value?.pending ?? 0) + Number(summary.value?.noted ?? 0)))

const load = async () => {
  const request = ++latestRequest
  loading.value = true
  try {
    const result = await getVietQrDay(props.shopId, day.value, pageNo.value, pageSize.value)
    if (request !== latestRequest) return
    summary.value = result.summary
    rows.value = result.transactions.list
    total.value = result.transactions.total
  } catch {
    if (request === latestRequest) summary.value = undefined // The API client reports the error.
  } finally {
    if (request === latestRequest) loading.value = false
  }
}
const refresh = () => {
  pageNo.value = 1
  return load()
}
defineExpose({ refresh })
watch(() => props.shopId, refresh, { immediate: true })
</script>

<style scoped>
.payos-day {
  margin-top: var(--sd-s4);
}
</style>
