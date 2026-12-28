<template>
  <el-dialog
    v-model="visible"
    title="Ghi nhận đã trả tiền khách"
    width="min(520px, 94vw)"
    :close-on-click-modal="false"
    :close-on-press-escape="!saving"
    :show-close="!saving"
    @open="choice = undefined"
  >
    <template v-if="order">
      <p>Mã đơn {{ order.orderId }}</p>
      <RefundChoice
        v-model="choice"
        :paid-by="order.paymentMethod"
        :amount="formatMoney(order.total, order.currency)"
        :disabled="saving"
      />
    </template>
    <template #footer>
      <el-button :disabled="saving" @click="visible = false">Quay lại</el-button>
      <el-button type="primary" :loading="saving" :disabled="!choice" @click="submit">Ghi nhận đã hoàn</el-button>
    </template>
  </el-dialog>
</template>

<script setup lang="ts">
import type { GuestCancelResult, GuestRefundRequest } from '@/api/mall/order/storeOrder/guest'
import { formatMoney, normalizeVndAmount } from '@/utils/formatMoney'
import RefundChoice, { type RefundDecision } from './RefundChoice.vue'

/** Đơn đã hủy mà lúc đó chưa trả tiền. */
const props = defineProps<{
  order?: { id: number; orderId: string; shopId: number; total: string; currency: string; paymentMethod: string }
  save: (request: GuestRefundRequest) => Promise<GuestCancelResult>
}>()
const emit = defineEmits<{ done: [] }>()
const visible = defineModel<boolean>({ required: true })
const message = useMessage()
const choice = ref<RefundDecision>()
const saving = ref(false)

const submit = async () => {
  const { order } = props
  const amount = order && normalizeVndAmount(order.total)
  if (!order || !amount || !choice.value || choice.value === 'later' || saving.value) return
  saving.value = true
  try {
    const result = await props.save({ id: order.id, shopId: order.shopId, amount, refundMethod: choice.value })
    message.success(`Đã ghi nhận hoàn ${formatMoney(result.refundedAmount, 'VND')}`)
  } catch {
    // The API client reports the error. Reload to reflect any concurrent refund.
  } finally {
    saving.value = false
    visible.value = false
    emit('done')
  }
}
</script>
