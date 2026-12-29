<template>
  <el-dialog
    v-model="visible"
    :title="`Hoàn món · Đơn #${order?.numberId ?? ''}`"
    width="min(640px, 96vw)"
    :close-on-click-modal="false"
    :close-on-press-escape="!saving"
    :show-close="!saving"
  >
    <div v-loading="loading" class="refund" :aria-busy="loading">
      <template v-if="detail">
        <dl class="refund__totals">
          <div><dt>Khách đã trả</dt><dd>{{ formatMoney(detail.total, 'VND') }}</dd></div>
          <div v-if="detail.refunded !== '0'"><dt>Đã hoàn</dt><dd>{{ formatMoney(detail.refunded, 'VND') }}</dd></div>
        </dl>

        <template v-if="detail.refundable && source">
          <fieldset v-if="detail.sources.length > 1" class="refund__who" :disabled="saving">
            <legend>Hoàn cho khách nào?</legend>
            <el-radio-group :model-value="sourceIndex" :disabled="saving" @change="pickSource">
              <el-radio v-for="(item, index) in detail.sources" :key="index" :value="index" :disabled="!item.lines.some(cupsLeft)">
                Lần thu {{ item.paymentSeq }} · {{ formatMoney(item.amount, 'VND') }}
                {{ paymentMethodLabels[item.paymentMethod].toLowerCase() }}{{ item.lines.some(cupsLeft) ? '' : ' · đã hoàn hết' }}
              </el-radio>
            </el-radio-group>
          </fieldset>

          <section aria-label="Món cần hoàn">
            <div class="refund__head">
              <h3>Món cần hoàn</h3>
              <el-button v-if="detail.sources.length > 1" link type="primary" :disabled="saving" @click="pickAll">Chọn hết phần của khách này</el-button>
            </div>
            <CupPicker
              v-model="picked"
              :lines="cupLines"
              purpose="cần hoàn"
              :disabled="saving"
            />
          </section>

          <p v-if="everything" class="desk-note" role="alert">
            <strong>Đây là toàn bộ món còn lại của đơn.</strong> Mở Lịch sử đơn, tìm đơn này rồi bấm "Hủy và hoàn tiền".
          </p>
          <template v-else-if="part">
            <dl class="refund__part" aria-live="polite">
              <template v-if="part.discount !== '0'">
                <div><dt>Tiền món</dt><dd>{{ formatMoney(part.subtotal, 'VND') }}</dd></div>
                <div><dt>Giảm giá đã trừ</dt><dd>−{{ formatMoney(part.discount, 'VND') }}</dd></div>
              </template>
              <div class="refund__due"><dt>Trả lại khách</dt><dd>{{ formatMoney(part.amount, 'VND') }}</dd></div>
            </dl>
            <p class="desk-subtle">
              {{ detail.preparationStatus === 'PENDING'
                ? 'Đơn chưa pha nên món được trả về tồn kho.'
                : 'Đơn đã bắt đầu pha nên món không được trả về tồn kho. Tem chưa in của ly hoàn sẽ được bỏ.' }}
            </p>
            <fieldset class="refund__who" :disabled="saving">
              <legend>Quán đã trả tiền bằng cách nào?</legend>
              <el-radio-group v-model="method" :disabled="saving">
                <el-radio value="cash">Đã đưa {{ formatMoney(part.amount, 'VND') }} tiền mặt cho khách</el-radio>
                <el-radio value="bank_transfer">Đã chuyển khoản {{ formatMoney(part.amount, 'VND') }} trả khách</el-radio>
              </el-radio-group>
              <p class="desk-subtle">Hệ thống chỉ ghi sổ, không tự chuyển tiền. Khoản hoàn tính vào ca đang mở.</p>
            </fieldset>
            <el-form label-position="top" @submit.prevent="submit">
              <el-form-item label="Lý do hoàn" required>
                <el-input v-model="reason" maxlength="255" placeholder="Ví dụ: hết trân châu, pha nhầm món" :disabled="saving" />
              </el-form-item>
            </el-form>
          </template>
        </template>
        <p v-else class="desk-note" role="alert">
          Đơn này không hoàn từng món được. Đơn phải thu đủ tiền tại quầy và chưa hủy. Nếu cần, hãy hủy và hoàn cả đơn.
        </p>

        <section v-if="detail.refunds.length" aria-label="Các lần đã hoàn">
          <h3>Các lần đã hoàn</h3>
          <ol class="refund__list">
            <li v-for="item in detail.refunds" :key="item.seq">
              <div>
                <strong>{{ item.items.map((line) => `${line.quantity} × ${line.name}`).join(', ') }}</strong>
                <span class="desk-subtle">
                  {{ paymentMethodLabels[item.paymentMethod] }} · {{ formatDate(new Date(item.refundedAt), 'HH:mm DD/MM') }}<template v-if="item.cashier"> · {{ item.cashier }}</template>
                </span>
                <span class="desk-subtle">Lý do: {{ item.reason }}</span>
              </div>
              <strong>{{ formatMoney(item.amount, 'VND') }}</strong>
            </li>
          </ol>
        </section>
      </template>
      <DeskEmpty v-else compact :message="loading ? 'Đang tải đơn…' : 'Chưa tải được đơn'" />
    </div>
    <template #footer>
      <el-button :disabled="saving" @click="visible = false">Đóng</el-button>
      <el-button v-if="detail?.refundable" type="primary" :loading="saving" :disabled="!ready" @click="submit">
        Ghi nhận đã hoàn{{ ready && part ? ` ${formatMoney(part.amount, 'VND')}` : '' }}
      </el-button>
    </template>
  </el-dialog>
</template>

<script setup lang="ts">
import type { GuestRefundMethod } from '@/api/mall/order/storeOrder/guest'
import { getRefundableOrder, refundItems, type RefundableOrder } from '@/api/mall/order/storeOrder/partialRefund'
import { formatMoney } from '@/utils/formatMoney'
import { formatDate } from '@/utils/formatTime'
import { newRequestId } from '../counter/cart.mjs'
import DeskEmpty from '../guestDesk/DeskEmpty.vue'
import { paymentMethodLabels } from '../guestDesk/status'
import CupPicker from '../split/CupPicker.vue'
import { requestIds } from '../tables/tableMap.mjs'
import { cupsLeft, pickedReturn, picksEverything, returnAmount } from './partialRefund.mjs'

/** Trả tiền một số ly của đơn đã thu. Đơn vẫn còn hiệu lực với các ly còn lại. */
const props = defineProps<{ order?: { id: number; shopId: number; numberId: number } }>()
const emit = defineEmits<{ changed: [] }>()
const visible = defineModel<boolean>({ required: true })
const message = useMessage()

const detail = ref<RefundableOrder>()
const sourceIndex = ref(0)
const picked = ref<Record<number, number>>({})
const method = ref<GuestRefundMethod>()
const reason = ref('')
const loading = ref(false)
const saving = ref(false)
const ids = requestIds(newRequestId)
let latestRequest = 0

const source = computed(() => detail.value?.sources[sourceIndex.value])
const anyPicked = computed(() => Object.values(picked.value).some((cups) => cups > 0))
const everything = computed(() => anyPicked.value && !!detail.value && picksEverything(detail.value.sources, picked.value))
const part = computed(() => (source.value && anyPicked.value ? returnAmount(source.value, picked.value) : undefined))
const ready = computed(() =>
  !loading.value && !everything.value && !!part.value && part.value.amount !== '0' && !!method.value && !!reason.value.trim())
const cupLines = computed(() => (source.value?.lines ?? []).map((line) => {
  const left = cupsLeft(line)
  return { ...line, left, hint: !left ? 'đã hoàn hết' : line.returned ? `còn ${left}/${line.quantity} ly` : `${line.quantity} ly` }
}))

const reset = () => {
  picked.value = {}
  // Không chọn sẵn cách trả tiền để tránh bấm nhầm.
  method.value = undefined
  reason.value = ''
}

const load = async () => {
  if (!props.order) return
  const request = ++latestRequest
  loading.value = true
  try {
    const latest = await getRefundableOrder(props.order.id, props.order.shopId)
    if (request !== latestRequest) return
    detail.value = latest
    sourceIndex.value = Math.max(0, latest.sources.findIndex((item) => item.lines.some(cupsLeft)))
    reset()
  } finally {
    if (request === latestRequest) loading.value = false
  }
}
watch(visible, (open) => {
  latestRequest++
  if (!open) return // giữ nội dung cũ trong lúc hộp thoại mờ dần
  detail.value = undefined
  load().catch(() => undefined)
})
// Số tiền đổi thì phải xác nhận lại đã trả đúng số mới.
watch(() => part.value?.amount, () => (method.value = undefined))

const pickSource = (index: string | number | boolean | undefined) => {
  sourceIndex.value = Number(index)
  picked.value = {}
}
const pickAll = () => {
  picked.value = Object.fromEntries((source.value?.lines ?? []).map((line) => [line.id, cupsLeft(line)]))
}

const submit = async () => {
  if (saving.value || !ready.value || !props.order || !source.value) return
  saving.value = true
  const waiting = detail.value!.preparationStatus === 'PENDING'
  const body = {
    id: props.order.id,
    shopId: props.order.shopId,
    ...(source.value.paymentSeq === null ? {} : { paymentSeq: source.value.paymentSeq }),
    lines: pickedReturn(source.value, picked.value),
    amount: part.value!.amount,
    refunded: detail.value!.refunded,
    method: method.value!,
    reason: reason.value.trim()
  }
  try {
    const result = await refundItems({ ...body, requestId: ids.for(body) })
    ids.done()
    message.success(`Đã ghi nhận hoàn ${formatMoney(result.refund.amount, 'VND')}`)
    if (waiting && !result.restocked) {
      message.warning('Tồn kho không tự trả lại vì đơn vừa được pha hoặc món đã đổi. Kiểm tra tồn của món.')
    }
    visible.value = false
  } catch {
    // API client đã báo lỗi. Tải lại vì người khác có thể vừa hoàn đơn này.
    await load().catch(() => undefined)
  } finally {
    saving.value = false
    emit('changed')
  }
}
</script>

<style scoped>
.refund {
  display: grid;
  gap: var(--sd-s4);
  min-height: 120px;
}

.refund h3 {
  margin: 0;
  font-size: var(--sd-fs-body);
}

.refund dl,
.refund dd,
.refund ol {
  padding: 0;
  margin: 0;
  list-style: none;
}

.refund dl > div,
.refund__head,
.refund__list li {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: var(--sd-s3);
}

.refund dd {
  font-weight: var(--sd-fw-semi);
}

.refund__who {
  min-width: 0;
  padding: 0;
  margin: 0;
  border: 0;
}

.refund__who legend {
  margin-bottom: var(--sd-s2);
  padding: 0;
  font-weight: var(--sd-fw-semi);
}

.refund__who :deep(.el-radio-group) {
  display: grid;
  justify-items: start;
}

.refund__who :deep(.el-radio) {
  height: auto;
  min-height: 40px;
  white-space: normal;
}

.refund__part {
  padding: var(--sd-s3) !important;
  border-radius: var(--sd-r-sm);
  background: var(--sd-bg);
}

.refund__due {
  font-size: 1.25em;
}

.refund__list li {
  padding: var(--sd-s2) 0;
  border-top: 1px solid var(--sd-line);
}

.refund__list li > div {
  display: grid;
  min-width: 0;
  overflow-wrap: anywhere;
}

.refund .desk-subtle,
.refund .desk-note,
.refund .el-form-item {
  margin: 0;
}
</style>
