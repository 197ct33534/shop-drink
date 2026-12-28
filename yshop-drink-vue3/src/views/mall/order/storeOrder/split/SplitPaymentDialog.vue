<template>
  <div>
    <el-dialog
      v-model="visible"
      :title="title"
      width="min(640px, 96vw)"
      :close-on-click-modal="false"
      :close-on-press-escape="!saving"
      :show-close="!saving"
    >
      <div v-loading="loading" class="split" :aria-busy="loading">
        <template v-if="detail">
          <dl class="split__totals">
            <div><dt>Cả đơn</dt><dd>{{ formatMoney(detail.total, 'VND') }}</dd></div>
            <div><dt>Đã thu</dt><dd>{{ formatMoney(detail.collected, 'VND') }}</dd></div>
            <div v-if="owes(detail)"><dt>Còn phải thu</dt><dd>{{ formatMoney(detail.remaining, 'VND') }}</dd></div>
          </dl>

          <section v-if="detail.splittable" aria-label="Món khách này trả">
            <div class="split__head">
              <h3>Khách này trả cho</h3>
              <el-button link type="primary" :disabled="saving" @click="pickAll">Chọn hết phần còn lại</el-button>
            </div>
            <ul class="split__lines">
              <li v-for="line in detail.lines" :key="line.id">
                <div class="split__name">
                  <strong>{{ line.name }}</strong>
                  <span v-if="line.options.length" class="desk-subtle">{{ line.options.join(' · ') }}</span>
                  <span v-if="line.note" class="desk-subtle">Ghi chú: {{ line.note }}</span>
                  <span class="desk-subtle">
                    {{ formatMoney(line.unitPrice, 'VND') }} ·
                    {{ unpaidCups(line) ? `còn ${unpaidCups(line)}/${line.quantity} ly chưa trả` : 'đã trả hết' }}
                  </span>
                </div>
                <div v-if="unpaidCups(line)" class="split__stepper">
                  <button
                    type="button"
                    :aria-label="`Bớt một ly ${line.name}`"
                    :disabled="saving || !picked[line.id]"
                    @click="change(line, -1)"
                  >−</button>
                  <output :aria-label="`Số ly ${line.name} khách này trả`">{{ picked[line.id] ?? 0 }}</output>
                  <button
                    type="button"
                    :aria-label="`Thêm một ly ${line.name}`"
                    :disabled="saving || (picked[line.id] ?? 0) >= unpaidCups(line)"
                    @click="change(line, 1)"
                  >+</button>
                </div>
              </li>
            </ul>
            <dl v-if="part" class="split__part" aria-live="polite">
              <template v-if="part.discount !== '0'">
                <div><dt>Tiền món</dt><dd>{{ formatMoney(part.subtotal, 'VND') }}</dd></div>
                <div><dt>Giảm giá của phần này</dt><dd>−{{ formatMoney(part.discount, 'VND') }}</dd></div>
              </template>
              <div class="split__due"><dt>Thu phần này</dt><dd>{{ formatMoney(part.amount, 'VND') }}</dd></div>
              <div><dt>Còn lại sau phần này</dt><dd>{{ formatMoney(part.remaining, 'VND') }}</dd></div>
            </dl>
          </section>
          <p v-else-if="owes(detail)" class="desk-subtle">Phần còn lại thu bằng nút Thu tiền mặt hoặc Đã nhận chuyển khoản.</p>

          <section v-if="detail.payments.length" aria-label="Các lần đã thu">
            <h3>Các lần đã thu</h3>
            <ol class="split__payments">
              <li v-for="payment in detail.payments" :key="payment.seq">
                <div>
                  <strong>{{ paymentMethodLabels[payment.paymentMethod] }}</strong>
                  <span class="desk-subtle">
                    {{ formatDate(new Date(payment.paidAt), 'HH:mm DD/MM') }}<template v-if="payment.cashier"> · {{ payment.cashier }}</template>
                  </span>
                  <span class="desk-subtle">{{ payment.items.length ? payment.items.map((item) => `${item.quantity} × ${item.name}`).join(', ') : 'Theo số tiền khách chuyển, không theo món' }}</span>
                  <span v-if="payment.tendered" class="desk-subtle">
                    Khách đưa {{ formatMoney(payment.tendered, 'VND') }}, thối {{ formatMoney(payment.change ?? '0', 'VND') }}
                  </span>
                </div>
                <strong>{{ formatMoney(payment.amount, 'VND') }}</strong>
              </li>
            </ol>
          </section>
        </template>
        <DeskEmpty v-else compact :message="loading ? 'Đang tải đơn…' : 'Chưa tải được đơn'" />
      </div>
      <template #footer>
        <div class="split__actions">
          <el-button :disabled="saving" @click="visible = false">Đóng</el-button>
          <template v-if="detail?.splittable">
            <el-button :loading="saving" :disabled="!payable" @click="collectTransfer">Đã nhận chuyển khoản</el-button>
            <el-button class="desk-cta" :disabled="saving || !payable" @click="openCash">Thu tiền mặt</el-button>
          </template>
        </div>
      </template>
    </el-dialog>
    <CollectCashDialog v-model="cashDialog" :group="cashGroup" :save="saveCash" />
  </div>
</template>

<script setup lang="ts">
import { collectSplitPayment, getSplitOrder, type SplitOrderDetail } from '@/api/mall/order/storeOrder/splitPayment'
import { formatMoney } from '@/utils/formatMoney'
import { formatDate } from '@/utils/formatTime'
import { newRequestId } from '../counter/cart.mjs'
import CollectCashDialog from '../guestDesk/CollectCashDialog.vue'
import DeskEmpty from '../guestDesk/DeskEmpty.vue'
import { owes, paymentMethodLabels, transferPrompt } from '../guestDesk/status'
import { requestIds } from '../tables/tableMap.mjs'
import { partOf, pickedLines, unpaidCups } from './split.mjs'

/** Khách trả cho một số ly của đơn. Mỗi lần thu xong thì tải lại đơn để thu tiếp cho khách sau. */
const props = defineProps<{ order?: { id: number; shopId: number; numberId: number } }>()
const emit = defineEmits<{ changed: [] }>()
const visible = defineModel<boolean>({ required: true })
const message = useMessage()

const detail = ref<SplitOrderDetail>()
const picked = ref<Record<number, number>>({})
const loading = ref(false)
const saving = ref(false)
const cashDialog = ref(false)
const cashGroup = shallowRef<{ label: string; total: string }>()
const ids = requestIds(newRequestId)
let latestRequest = 0

const title = computed(() =>
  `${detail.value && !detail.value.splittable ? 'Các lần thu' : 'Tách tiền'} · Đơn #${props.order?.numberId ?? ''}`)
const part = computed(() => {
  const current = detail.value
  return current && pickedLines(current, picked.value).length ? partOf(current, picked.value) : undefined
})
const payable = computed(() => !!part.value && part.value.amount !== '0')

const load = async () => {
  if (!props.order) return
  const request = ++latestRequest
  loading.value = true
  try {
    const latest = await getSplitOrder(props.order.id, props.order.shopId)
    if (request !== latestRequest) return
    detail.value = latest
    picked.value = {}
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

const change = (line: { id: number }, by: number) => {
  picked.value = { ...picked.value, [line.id]: (picked.value[line.id] ?? 0) + by }
}
const pickAll = () => {
  picked.value = Object.fromEntries((detail.value?.lines ?? []).map((line) => [line.id, unpaidCups(line)]))
}

/** Ghi lần thu rồi tải lại, kể cả khi lỗi, vì người khác có thể vừa thu đơn này. */
const collect = async (method: 'cash' | 'bank_transfer', tendered?: string) => {
  const body = {
    id: props.order!.id,
    shopId: props.order!.shopId,
    lines: pickedLines(detail.value!, picked.value),
    amount: part.value!.amount,
    // Đơn đã tải lại và thấy lần thu trước thì đây là khách khác, phải dùng mã yêu cầu mới dù chọn cùng món.
    collected: detail.value!.collected,
    method,
    ...(tendered ? { tendered } : {})
  }
  try {
    const result = await collectSplitPayment({ ...body, requestId: ids.for(body) })
    ids.done()
    return result.payment
  } finally {
    emit('changed')
    await load().catch(() => undefined)
  }
}

const openCash = () => {
  if (!part.value) return
  // Giữ số tiền đứng yên khi đơn tải lại sau lúc thu.
  cashGroup.value = { label: `Đơn #${props.order?.numberId} · phần khách này trả`, total: part.value.amount }
  cashDialog.value = true
}
const saveCash = async (tendered: string) => {
  if (saving.value || !payable.value) return undefined
  saving.value = true
  try {
    return await collect('cash', tendered)
  } finally {
    saving.value = false
  }
}
const collectTransfer = async () => {
  if (saving.value || !payable.value || !detail.value) return
  saving.value = true
  try {
    await message.confirm(transferPrompt(formatMoney(part.value!.amount, 'VND'), detail.value.orderId))
    await collect('bank_transfer')
    message.success('Đã ghi nhận chuyển khoản')
  } catch {
    // Thu ngân bấm hủy, hoặc API client đã báo lỗi.
  } finally {
    saving.value = false
  }
}
</script>

<style scoped>
.split {
  display: grid;
  gap: var(--sd-s4);
  min-height: 120px;
}

.split h3 {
  margin: 0;
  font-size: var(--sd-fs-body);
}

.split dl,
.split dd,
.split ul,
.split ol {
  padding: 0;
  margin: 0;
  list-style: none;
}

.split dl > div,
.split__head,
.split__lines li,
.split__payments li {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: var(--sd-s3);
}

.split dd {
  font-weight: var(--sd-fw-semi);
}

.split__lines li,
.split__payments li {
  padding: var(--sd-s2) 0;
  border-top: 1px solid var(--sd-line);
}

.split__name,
.split__payments li > div {
  display: grid;
  min-width: 0;
  overflow-wrap: anywhere;
}

.split .desk-subtle {
  margin: 0;
}

.split__stepper {
  display: grid;
  flex: none;
  grid-template-columns: 44px 36px 44px;
  align-items: center;
  text-align: center;
}

.split__stepper button {
  height: 44px;
  border: 1px solid var(--sd-line);
  border-radius: var(--sd-r-sm);
  background: var(--sd-surface);
  color: var(--sd-ink);
  font-size: var(--sd-fs-h2);
  cursor: pointer;
}

.split__stepper button:disabled {
  opacity: .4;
  cursor: not-allowed;
}

.split__stepper output {
  font-weight: var(--sd-fw-bold);
}

.split__part {
  padding: var(--sd-s3);
  border-radius: var(--sd-r-sm);
  background: var(--sd-bg);
}

.split__due {
  font-size: 1.25em;
}

.split__actions {
  display: flex;
  flex-wrap: wrap;
  justify-content: flex-end;
  gap: var(--sd-s2);
}

.split__actions .el-button {
  margin: 0;
}
</style>
