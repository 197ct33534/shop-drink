<template>
  <dl class="drawer">
    <div><dt>Tiền đầu ca</dt><dd>{{ formatMoney(shift.openingCash, 'VND') }}</dd></div>
    <div><dt>Tiền mặt bán hàng đã thu</dt><dd>+ {{ formatMoney(shift.totals.gross, 'VND') }}</dd></div>
    <div><dt>Tiền mặt đã hoàn khách</dt><dd>− {{ formatMoney(shift.totals.refund, 'VND') }}</dd></div>
    <div><dt>Thu khác</dt><dd>+ {{ formatMoney(shift.otherIn, 'VND') }}</dd></div>
    <div><dt>Chi khác</dt><dd>− {{ formatMoney(shift.otherOut, 'VND') }}</dd></div>
    <div class="drawer__expected"><dt>Tiền phải có trong két</dt><dd>{{ formatMoney(shift.expectedCash, 'VND') }}</dd></div>
  </dl>
  <ul v-if="shift.movements.length" class="drawer__movements">
    <li v-for="(movement, index) in shift.movements" :key="index">
      <span>{{ formatDate(new Date(movement.occurredAt), 'HH:mm') }} · {{ movement.reason }} · {{ movement.actor ?? 'nhân viên' }}</span>
      <span>{{ movement.direction === 'IN' ? '+' : '−' }} {{ formatMoney(movement.amount, 'VND') }}</span>
    </li>
  </ul>
</template>

<script setup lang="ts">
import type { ShiftReport } from '@/api/mall/order/storeOrder/cashShift'
import { formatMoney } from '@/utils/formatMoney'
import { formatDate } from '@/utils/formatTime'

/** Cách ra số tiền trong két. Chuyển khoản không nằm trong két nên không có ở đây. */
defineProps<{ shift: ShiftReport }>()
</script>

<style scoped>
.drawer {
  max-width: 520px;
  margin: 0;
}

.drawer > div,
.drawer__movements li {
  display: flex;
  justify-content: space-between;
  gap: var(--sd-s3);
  padding: var(--sd-s1) 0;
}

.drawer dd {
  margin: 0;
  font-weight: var(--sd-fw-semi);
  white-space: nowrap;
}

.drawer__expected {
  border-top: 1px solid var(--sd-line);
  font-size: var(--sd-fs-h2);
}

.drawer__movements {
  max-width: 520px;
  margin: var(--sd-s2) 0 0;
  padding: 0;
  list-style: none;
  color: var(--sd-ink-2);
}

.drawer__movements span:last-child {
  white-space: nowrap;
}
</style>
