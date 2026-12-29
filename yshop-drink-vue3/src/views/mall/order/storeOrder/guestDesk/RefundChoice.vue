<template>
  <fieldset class="desk-refund" :disabled="disabled">
    <legend v-if="refunded">Đơn này đã hoàn {{ refunded }}. Còn {{ amount }} của khách, quán trả lại thế nào?</legend>
    <legend v-else-if="severalWays">Khách đã trả {{ amount }}, gồm {{ breakdown }}. Quán trả lại thế nào?</legend>
    <legend v-else>Khách đã trả {{ amount }} bằng {{ way(methods?.[0]?.method ?? paidBy) }}. Quán trả lại thế nào?</legend>
    <el-radio-group v-model="choice" :disabled="disabled">
      <el-radio v-if="severalWays" value="as_paid">Đã trả đúng cách từng người đã trả: {{ breakdown }}</el-radio>
      <el-radio value="cash">Đã trả {{ amount }} tiền mặt cho khách</el-radio>
      <el-radio value="bank_transfer">Đã chuyển khoản {{ amount }} trả khách</el-radio>
      <el-radio v-if="allowLater" value="later">Chưa trả, sẽ hoàn sau</el-radio>
    </el-radio-group>
    <p class="desk-subtle">Hệ thống chỉ ghi sổ, không tự chuyển tiền. Khoản hoàn tính vào ca lúc trả tiền.</p>
  </fieldset>
</template>

<script lang="ts">
import type { GuestDeskOrder, GuestRefundChoice } from '@/api/mall/order/storeOrder/guest'

export type RefundDecision = GuestRefundChoice | 'later'
</script>

<script setup lang="ts">
import { formatMoney } from '@/utils/formatMoney'

/** Nhân viên xác nhận đã trả tiền cho khách bằng cách nào. Không chọn sẵn để tránh bấm nhầm. */
const props = defineProps<{
  amount: string
  paidBy: string
  /** Số đã thu theo từng phương thức, chỉ có ở đơn được tách tiền. */
  methods?: GuestDeskOrder['collectedBy']
  /** Số đã hoàn từng món trước đó. Khi có thì không tự chia phần còn lại theo từng người. */
  refunded?: string
  allowLater?: boolean
  disabled?: boolean
}>()
const way = (method: string) => (method === 'cash' ? 'tiền mặt' : 'chuyển khoản')
const severalWays = computed(() => !props.refunded && (props.methods?.length ?? 0) > 1)
const breakdown = computed(() =>
  props.methods?.map(({ method, amount }) => `${formatMoney(amount, 'VND')} ${way(method)}`).join(' và ') ?? '')
const choice = defineModel<RefundDecision>()
</script>

<style scoped>
.desk-refund {
  margin: 0 0 var(--sd-s3);
  padding: 0;
  border: 0;
}

.desk-refund legend {
  margin-bottom: var(--sd-s2);
  padding: 0;
  font-weight: var(--sd-fw-semi);
}

.desk-refund :deep(.el-radio-group) {
  display: grid;
  justify-items: start;
}

.desk-refund :deep(.el-radio) {
  height: auto;
  min-height: 40px;
  white-space: normal;
}
</style>
