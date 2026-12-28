<template>
  <h3>Tiền mặt</h3>
  <dl class="desk-metrics">
    <div class="desk-metric" data-tone="done">
      <dt>Tiền mặt đã thu</dt>
      <dd>
        {{ formatMoney(totals.gross, totals.currency) }}
        <span class="desk-subtle">{{ totals.captureCount }} lượt thu</span>
      </dd>
    </div>
    <div class="desk-metric" data-tone="danger">
      <dt>Tiền mặt đã hoàn</dt>
      <dd>
        {{ formatMoney(totals.refund, totals.currency) }}
        <span class="desk-subtle">{{ totals.refundCount }} lượt hoàn</span>
      </dd>
    </div>
    <div class="desk-metric desk-metric--net">
      <dt>Tiền mặt thực thu</dt>
      <dd>
        {{ formatMoney(totals.net, totals.currency) }}
        <span class="desk-subtle">Không gồm chuyển khoản</span>
      </dd>
    </div>
  </dl>
  <h3>Chuyển khoản</h3>
  <dl class="desk-metrics">
    <div class="desk-metric" data-tone="done">
      <dt>Chuyển khoản đã nhận</dt>
      <dd>
        {{ formatMoney(totals.transfer.gross, totals.currency) }}
        <span class="desk-subtle">{{ totals.transfer.captureCount }} lượt nhận</span>
      </dd>
    </div>
    <div class="desk-metric" data-tone="danger">
      <dt>Chuyển khoản đã hoàn</dt>
      <dd>
        {{ formatMoney(totals.transfer.refund, totals.currency) }}
        <span class="desk-subtle">{{ totals.transfer.refundCount }} lượt hoàn</span>
      </dd>
    </div>
    <div v-if="vietQr?.simulated" class="desk-metric" data-tone="done">
      <dt>VietQR mô phỏng đã ghi nhận</dt>
      <dd>
        {{ formatMoney(vietQr.settled, totals.currency) }}
        <span class="desk-subtle">{{ vietQr.settledCount }} giao dịch</span>
      </dd>
    </div>
  </dl>
  <template v-if="totals.sources.length">
    <h3>Theo nguồn đơn</h3>
    <el-table :data="totals.sources" class="desk-table" row-key="source">
      <el-table-column label="Nguồn đơn" min-width="150">
        <template #default="{ row }">{{ sourceLabels[row.source as keyof typeof sourceLabels] }}</template>
      </el-table-column>
      <el-table-column v-for="method in methods" :key="method.key" :label="method.label">
        <el-table-column v-for="column in columns" :key="column.key" :label="column.label" min-width="120">
          <template #default="{ row }">{{ formatMoney(row[method.key][column.key], totals.currency) }}</template>
        </el-table-column>
      </el-table-column>
    </el-table>
    <p v-if="vietQr?.simulated" class="desk-subtle">Bảng này không gồm VietQR.</p>
  </template>
  <div v-if="vietQr" class="desk-review-summary">
    <DeskBadge tone="pending">Ngoại lệ VietQR</DeskBadge>
    <strong>{{ formatMoney(vietQr.review, totals.currency) }}</strong>
    <span>{{ vietQr.reviewCount }} lượt ngoại lệ</span>
    <span v-if="!vietQr.simulated">Đến trong khoảng giờ này. Khoản đã tính vào đơn thì đã nằm trong số chuyển khoản ở trên, xem từng khoản ở tab Ngoại lệ VietQR.</span>
  </div>
</template>

<script setup lang="ts">
import type { GuestCashShift } from '@/api/mall/order/storeOrder/guest'
import { formatMoney } from '@/utils/formatMoney'
import DeskBadge from '../guestDesk/DeskBadge.vue'
import { sourceLabels } from '../guestDesk/status'

/** Số thu, hoàn của một ca hoặc một khoảng giờ. */
const props = defineProps<{ totals: GuestCashShift }>()
const methods = [{ key: 'cash', label: 'Tiền mặt' }, { key: 'transfer', label: 'Chuyển khoản' }]
const columns = [{ key: 'gross', label: 'Đã thu' }, { key: 'refund', label: 'Đã hoàn' }, { key: 'net', label: 'Thực thu' }]
// VietQR mô phỏng chỉ có ở bản demo. Tiền payOS đã nằm trong chuyển khoản, ở đây chỉ còn khoản cần kiểm tra.
const vietQrEnabled = import.meta.env.VITE_GUEST_VIETQR_ENABLED === 'true'
const vietQr = computed(() => {
  const totals = props.totals.vietQr
  if (!totals) return undefined
  const used = [totals.settled, totals.settledCount, totals.review, totals.reviewCount]
    .some((value) => Number(value) !== 0)
  return vietQrEnabled || used ? totals : undefined
})
</script>
