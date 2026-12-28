<template>
  <section v-loading="loading" class="desk-panel" :aria-busy="loading">
    <h2>Đối soát ca</h2>
    <el-form class="desk-tools" inline @submit.prevent="loadShift">
      <el-form-item label="Chi nhánh">
        <el-select v-model="shopId" placeholder="Chọn chi nhánh" class="!w-240px">
          <el-option v-for="shop in shops" :key="shop.id" :label="shop.name" :value="shop.id" />
        </el-select>
      </el-form-item>
      <el-form-item label="Từ giờ">
        <el-date-picker
          v-model="from"
          type="datetime"
          format="DD/MM/YYYY HH:mm:ss"
          value-format="YYYY-MM-DD[T]HH:mm:ss"
        />
      </el-form-item>
      <el-form-item label="Đến trước giờ">
        <el-date-picker
          v-model="to"
          type="datetime"
          format="DD/MM/YYYY HH:mm:ss"
          value-format="YYYY-MM-DD[T]HH:mm:ss"
        />
      </el-form-item>
      <el-form-item>
        <el-button class="desk-primary" native-type="submit" :loading="loading" :disabled="!validRange">
          Xem đối soát
        </el-button>
      </el-form-item>
    </el-form>
    <p class="desk-subtle">Giờ Việt Nam (UTC+7). Khoảng đối soát tối đa 24 giờ.</p>
    <template v-if="result">
      <h3>Tiền mặt</h3>
      <dl class="desk-metrics">
        <div class="desk-metric" data-tone="done">
          <dt>Tiền mặt đã thu</dt>
          <dd>
            {{ formatMoney(result.gross, result.currency) }}
            <span class="desk-subtle">{{ result.captureCount }} lượt thu</span>
          </dd>
        </div>
        <div class="desk-metric" data-tone="danger">
          <dt>Tiền mặt đã hoàn</dt>
          <dd>
            {{ formatMoney(result.refund, result.currency) }}
            <span class="desk-subtle">{{ result.refundCount }} lượt hoàn</span>
          </dd>
        </div>
        <div class="desk-metric desk-metric--net">
          <dt>Tiền mặt thực thu</dt>
          <dd>
            {{ formatMoney(result.net, result.currency) }}
            <span class="desk-subtle">Không gồm chuyển khoản</span>
          </dd>
        </div>
      </dl>
      <h3>Chuyển khoản</h3>
      <dl class="desk-metrics">
        <div class="desk-metric" data-tone="done">
          <dt>Chuyển khoản đã nhận</dt>
          <dd>
            {{ formatMoney(result.transfer.gross, result.currency) }}
            <span class="desk-subtle">{{ result.transfer.captureCount }} lượt nhận</span>
          </dd>
        </div>
        <div class="desk-metric" data-tone="danger">
          <dt>Chuyển khoản đã hoàn</dt>
          <dd>
            {{ formatMoney(result.transfer.refund, result.currency) }}
            <span class="desk-subtle">{{ result.transfer.refundCount }} lượt hoàn</span>
          </dd>
        </div>
        <div v-if="vietQr" class="desk-metric" data-tone="done">
          <dt>VietQR mô phỏng đã ghi nhận</dt>
          <dd>
            {{ formatMoney(vietQr.settled, result.currency) }}
            <span class="desk-subtle">{{ vietQr.settledCount }} giao dịch</span>
          </dd>
        </div>
      </dl>
      <template v-if="result.sources.length">
        <h3>Theo nguồn đơn</h3>
        <el-table :data="result.sources" class="desk-table" row-key="source">
          <el-table-column label="Nguồn đơn" min-width="150">
            <template #default="{ row }">{{ sourceLabels[row.source as keyof typeof sourceLabels] }}</template>
          </el-table-column>
          <el-table-column v-for="method in methods" :key="method.key" :label="method.label">
            <el-table-column v-for="column in columns" :key="column.key" :label="column.label" min-width="120">
              <template #default="{ row }">{{ formatMoney(row[method.key][column.key], result.currency) }}</template>
            </el-table-column>
          </el-table-column>
        </el-table>
        <p v-if="vietQr" class="desk-subtle">Bảng này không gồm VietQR.</p>
      </template>
      <div v-if="vietQr" class="desk-review-summary">
        <DeskBadge tone="pending">Ngoại lệ VietQR</DeskBadge>
        <strong>{{ formatMoney(vietQr.review, result.currency) }}</strong>
        <span>{{ vietQr.reviewCount }} lượt ngoại lệ</span>
      </div>
    </template>
    <DeskEmpty v-else :message="loading ? 'Đang tải số liệu…' : 'Chọn chi nhánh và khoảng giờ để xem số liệu ca'" />
  </section>
</template>

<script setup lang="ts">
import { getGuestCashShift, getGuestOrderShops, type GuestCashShift, type GuestOrderShop } from '@/api/mall/order/storeOrder/guest'
import { formatMoney } from '@/utils/formatMoney'
import DeskBadge from './guestDesk/DeskBadge.vue'
import DeskEmpty from './guestDesk/DeskEmpty.vue'
import { sourceLabels } from './guestDesk/status'

const methods = [{ key: 'cash', label: 'Tiền mặt' }, { key: 'transfer', label: 'Chuyển khoản' }]
const columns = [{ key: 'gross', label: 'Đã thu' }, { key: 'refund', label: 'Đã hoàn' }, { key: 'net', label: 'Thực thu' }]

const shops = ref<GuestOrderShop[]>([])
const shopId = ref<number>()
const vietnamNow = new Date(Date.now() + 7 * 60 * 60 * 1000).toISOString().slice(0, 19)
const from = ref(vietnamNow.slice(0, 10) + 'T00:00:00')
const to = ref(vietnamNow)
const loading = ref(false)
const result = ref<GuestCashShift>()
// VietQR mô phỏng chỉ có ở bản demo. Ngoài bản demo chỉ hiện khi ca này thật sự có giao dịch VietQR.
const vietQrEnabled = import.meta.env.VITE_GUEST_VIETQR_ENABLED === 'true'
const vietQr = computed(() => {
  const totals = result.value?.vietQr
  if (!totals) return undefined
  const used = [totals.settled, totals.settledCount, totals.review, totals.reviewCount]
    .some((value) => Number(value) !== 0)
  return vietQrEnabled || used ? totals : undefined
})
const validRange = computed(() => {
  if (shopId.value === undefined || !from.value || !to.value) return false
  const duration = Date.parse(to.value + '+07:00') - Date.parse(from.value + '+07:00')
  return duration > 0 && duration <= 24 * 60 * 60 * 1000
})
let latestRequest = 0

watch([shopId, from, to], () => {
  latestRequest++
  result.value = undefined
  loading.value = false
}, { flush: 'sync' })

const loadShift = async () => {
  if (!validRange.value || shopId.value === undefined || loading.value) return
  const requestId = ++latestRequest
  loading.value = true
  result.value = undefined
  try {
    const report = await getGuestCashShift(shopId.value, from.value, to.value)
    if (requestId === latestRequest) result.value = report
  } catch {
    // The API client reports the error.
  } finally {
    if (requestId === latestRequest) loading.value = false
  }
}

onMounted(async () => {
  try {
    shops.value = await getGuestOrderShops()
    if (shops.value.length === 1) shopId.value = shops.value[0].id
  } catch {
    // The API client reports the error.
  }
})
</script>
