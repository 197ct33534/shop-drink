<template>
  <el-dialog
    v-model="visible"
    :title="result ? 'Đã thu tiền mặt' : 'Thu tiền mặt'"
    width="min(480px, 94vw)"
    :close-on-click-modal="false"
    :close-on-press-escape="!saving"
    :show-close="!saving"
    @open="reset"
  >
    <template v-if="order || group">
      <p v-if="group">{{ group.label }}</p>
      <p v-else-if="order">{{ placeName(order) }} · Mã đơn {{ order.orderId }}</p>
      <dl class="cash-lines">
        <div><dt>Phải thu</dt><dd>{{ formatMoney(due, 'VND') }}</dd></div>
        <div v-if="result?.tendered"><dt>Khách đưa</dt><dd>{{ formatMoney(result.tendered, 'VND') }}</dd></div>
        <div class="cash-lines__change" aria-live="polite">
          <dt>Tiền thối</dt>
          <dd>{{ change === undefined ? '—' : formatMoney(change, 'VND') }}</dd>
        </div>
      </dl>
      <template v-if="!result">
        <el-form @submit.prevent="submit">
          <el-form-item label="Khách đưa (₫)" label-position="top">
            <el-input
              ref="input"
              :model-value="typed"
              inputmode="numeric"
              autocomplete="off"
              :disabled="saving"
              @update:model-value="type"
            />
          </el-form-item>
        </el-form>
        <div class="cash-notes">
          <el-button v-for="value in suggestions" :key="value" :disabled="saving" @click="tendered = value">
            {{ value === Number(due) ? 'Đưa đủ' : formatMoney(value, 'VND') }}
          </el-button>
        </div>
        <p v-if="tendered !== undefined && change === undefined" class="desk-subtle" role="alert">
          Số tiền khách đưa chưa đủ.
        </p>
      </template>
    </template>
    <template #footer>
      <div v-if="result" class="cash-done">
        <slot name="print">
          <PrintSlipButton v-if="order && !group" :order-id="order.id" :shop-id="order.shopId" />
        </slot>
        <el-button type="primary" @click="visible = false">Xong</el-button>
      </div>
      <template v-else>
        <el-button :disabled="saving" @click="visible = false">Quay lại</el-button>
        <el-button type="primary" :loading="saving" :disabled="change === undefined" @click="submit">
          Xác nhận đã thu
        </el-button>
      </template>
    </template>
  </el-dialog>
</template>

<script lang="ts">
import type { GuestDeskOrder } from '@/api/mall/order/storeOrder/guest'

/** Phần của đơn mà hộp thoại thu tiền cần, có cả ở đơn vừa tạo tại quầy. */
export type PayableOrder = Pick<
  GuestDeskOrder,
  'id' | 'shopId' | 'orderId' | 'numberId' | 'tableLabel' | 'serviceMode' | 'total' | 'remaining' | 'currency'
>
</script>

<script setup lang="ts">
import { formatMoney, normalizeVndAmount } from '@/utils/formatMoney'
import PrintSlipButton from '../slip/PrintSlipButton.vue'
import { amountDue, placeName } from './status'

const NOTES = [10_000, 20_000, 50_000, 100_000, 200_000, 500_000]
const MAX = 999_999_999

/** Nhập tiền khách đưa để tính tiền thối. Doanh thu vẫn ghi đúng số tiền của đơn. */
const props = defineProps<{
  order?: PayableOrder
  /** Thu một lần cho nhiều đơn. Khi có thì thay cho `order`. */
  group?: { label: string; total: string }
  save: (tendered: string) => Promise<{ tendered: string | null; change: string | null } | undefined>
}>()
const visible = defineModel<boolean>({ required: true })
const tendered = ref<number>()
const saving = ref(false)
const result = ref<{ tendered: string | null; change: string | null }>()
const input = ref<{ focus: () => void }>()

const due = computed(() => normalizeVndAmount(props.group?.total ?? (props.order && amountDue(props.order))) ?? '0')
const typed = computed(() => (tendered.value === undefined ? '' : tendered.value.toLocaleString('vi-VN')))
const change = computed(() => {
  if (result.value) return result.value.change ?? undefined
  return tendered.value === undefined || tendered.value < Number(due.value) ? undefined : tendered.value - Number(due.value)
})
/** Đưa đủ, rồi các mức làm tròn lên theo từng mệnh giá. */
const suggestions = computed(() => {
  const amount = Number(due.value)
  return [...new Set([amount, ...NOTES.map((note) => Math.ceil(amount / note) * note)])]
    .filter((value) => value <= MAX).sort((a, b) => a - b).slice(0, 6)
})

const type = (value: string) => {
  const digits = value.replace(/\D/g, '').slice(0, 9)
  tendered.value = digits ? Number(digits) : undefined
}

const reset = () => {
  tendered.value = undefined
  result.value = undefined
  nextTick(() => input.value?.focus())
}

const submit = async () => {
  if (saving.value || change.value === undefined || tendered.value === undefined) return
  saving.value = true
  try {
    result.value = await props.save(String(tendered.value))
    if (!result.value) visible.value = false
  } catch {
    // The API client reports the error.
    visible.value = false
  } finally {
    saving.value = false
  }
}
</script>

<style scoped>
.cash-lines {
  margin: 0 0 var(--sd-s3);
}

.cash-lines > div {
  display: flex;
  justify-content: space-between;
  gap: var(--sd-s3);
  padding: var(--sd-s1) 0;
}

.cash-lines dd {
  margin: 0;
  font-weight: var(--sd-fw-semi);
}

.cash-lines__change {
  font-size: 1.35em;
}

.cash-done {
  display: flex;
  justify-content: flex-end;
  gap: var(--sd-s2);
}

.cash-notes {
  display: flex;
  flex-wrap: wrap;
  gap: var(--sd-s2);
}

.cash-notes .el-button {
  margin: 0;
}
</style>
