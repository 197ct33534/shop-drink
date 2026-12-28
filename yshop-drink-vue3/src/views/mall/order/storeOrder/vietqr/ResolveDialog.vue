<template>
  <el-dialog
    v-model="visible"
    title="Xử lý khoản VietQR"
    width="min(600px, 96vw)"
    :close-on-click-modal="false"
    :close-on-press-escape="!saving"
    :show-close="!saving"
  >
    <div v-if="entry" class="resolve">
      <dl>
        <div><dt>Khách đã chuyển</dt><dd>{{ money(entry.amount) }}</dd></div>
        <div><dt>Mã giao dịch</dt><dd>{{ entry.reference }}</dd></div>
        <div><dt>Lý do chưa khớp</dt><dd>{{ REASONS[entry.reason as keyof typeof REASONS] ?? entry.reason }}</dd></div>
      </dl>
      <p v-if="entry.reviewReason" class="desk-subtle">Ghi chú trước: {{ entry.reviewReason }}</p>

      <el-radio-group v-model="action" class="resolve__choices" aria-label="Cách xử lý" :disabled="locked">
        <template v-if="entry.resolvable">
          <el-radio value="APPLY">Tính vào một đơn còn phải thu</el-radio>
          <el-radio v-if="entry.recordedByHand" value="RECORDED">
            Là khoản {{ money(entry.recordedByHand) }} thu ngân đã ghi tay ở đơn #{{ entry.orderNumber }}
          </el-radio>
          <el-radio value="RETURNED">Đã trả lại hết cho khách</el-radio>
        </template>
        <el-radio v-if="!entry.reviewed" value="NOTE">Chưa rõ, chỉ ghi chú</el-radio>
      </el-radio-group>

      <section v-if="action === 'APPLY'" class="resolve__part">
        <label class="resolve__field">
          <span>Đơn nhận tiền</span>
          <el-select v-model="orderId" filterable remote :remote-method="loadOrders" :loading="loadingOrders" :disabled="locked" placeholder="Chọn đơn, hoặc gõ số gọi món để tìm" no-data-text="Không có đơn nào còn phải thu">
            <el-option v-for="order in orders" :key="order.id" :value="order.id" :label="`#${order.orderNumber} · ${order.place} · ${formatDate(new Date(order.createdAt), 'HH:mm DD/MM')} · còn ${money(order.due)}`" />
          </el-select>
        </label>
        <dl v-if="target" aria-live="polite">
          <div><dt>Ghi vào đơn #{{ target.orderNumber }}</dt><dd>{{ money(split.applied) }}</dd></div>
          <div v-if="split.remaining !== '0'"><dt>Đơn còn phải thu</dt><dd>{{ money(split.remaining) }}</dd></div>
          <div v-if="split.excess !== '0'"><dt>Dư, phải trả lại khách</dt><dd>{{ money(split.excess) }}</dd></div>
        </dl>
        <p v-if="target && split.remaining !== '0'" class="desk-subtle">Phần còn lại thu như bình thường ở đơn đó.</p>
      </section>
      <p v-else-if="action === 'RECORDED'" class="desk-subtle">
        Không ghi thêm tiền vào đơn. Chỉ chọn khi tiền này chính là khoản thu ngân đã thấy lúc ghi tay. Khách chuyển hai lần thì phải trả lại một lần.
      </p>
      <p v-else-if="action === 'NOTE'" class="desk-subtle">Tiền vẫn chưa có chỗ trong sổ. Khoản đã ghi chú vẫn xử lý tiếp được sau.</p>

      <el-radio-group v-if="returning !== '0'" v-model="returnMethod" class="resolve__choices" aria-label="Đã trả lại bằng cách nào" :disabled="locked">
        <el-radio value="bank_transfer">Đã chuyển khoản {{ money(returning) }} trả khách</el-radio>
        <el-radio value="cash">Đã trả khách {{ money(returning) }} tiền mặt, trừ vào két của ca</el-radio>
      </el-radio-group>
      <p v-if="returning !== '0'" class="desk-subtle">Hệ thống chỉ ghi sổ, không tự chuyển tiền. Trả khách xong rồi mới lưu.</p>

      <label class="resolve__field">
        <span>{{ action === 'NOTE' ? 'Ghi chú' : 'Ghi chú (không bắt buộc)' }}</span>
        <el-input v-model="note" type="textarea" :rows="2" maxlength="200" show-word-limit :disabled="locked" />
      </label>
      <p v-if="unsure" class="desk-note" role="alert">
        <strong>Mất kết nối nên chưa biết đã lưu chưa.</strong> Đừng trả thêm tiền cho khách. Bấm Gửi lại khi có mạng, gửi lại không ghi hai lần.
      </p>
    </div>
    <template #footer>
      <el-button :disabled="saving" @click="visible = false">Quay lại</el-button>
      <el-button type="primary" :loading="saving" :disabled="!ready" @click="save">{{ unsure ? 'Gửi lại' : 'Lưu' }}</el-button>
    </template>
  </el-dialog>
</template>

<script setup lang="ts">
import {
  getPayableOrders,
  getVietQrReview,
  resolveVietQr,
  type PayableOrder,
  type VietQrAction,
  type VietQrDecision,
  type VietQrReturnMethod,
  type VietQrReview
} from '@/api/mall/order/storeOrder/vietQrReview'
import { formatMoney } from '@/utils/formatMoney'
import { formatDate } from '@/utils/formatTime'
import { allocate, describeHandled, REASONS, suggestedAction } from './resolution.mjs'

/** Khoản đã xử lý không sửa lại được, nên màn hình nói rõ số tiền đi đâu trước khi lưu. */
const props = defineProps<{ entry?: VietQrReview; shopId?: number }>()
const emit = defineEmits<{ done: [] }>()
const visible = defineModel<boolean>({ required: true })
const message = useMessage()

const action = ref<VietQrAction>()
const orders = ref<PayableOrder[]>([])
const orderId = ref<number>()
const returnMethod = ref<VietQrReturnMethod>()
const note = ref('')
const loadingOrders = ref(false)
const saving = ref(false)
/** Đã gửi mà chưa biết kết quả: chỉ được gửi lại đúng quyết định đó. */
const unsure = ref<VietQrDecision>()
const locked = computed(() => saving.value || !!unsure.value)
let latestRequest = 0

const money = (amount: string) => formatMoney(amount, 'VND')
const target = computed(() => orders.value.find(({ id }) => id === orderId.value))
const split = computed(() => allocate(props.entry?.amount ?? '0', action.value === 'RECORDED' ? props.entry?.recordedByHand : target.value?.due))
const returning = computed(() => {
  if (action.value === 'RETURNED') return props.entry?.amount ?? '0'
  return (action.value === 'APPLY' && target.value) || action.value === 'RECORDED' ? split.value.excess : '0'
})
const ready = computed(() => !!props.entry && !!action.value && !saving.value
  && (action.value !== 'NOTE' || !!note.value.trim())
  && (action.value !== 'APPLY' || !!target.value)
  && (returning.value === '0' || !!returnMethod.value))

const loadOrders = async (number = '') => {
  if (props.shopId === undefined) return
  const request = ++latestRequest
  loadingOrders.value = true
  try {
    const list = await getPayableOrders(props.shopId, number.replace(/\D/g, ''))
    if (request !== latestRequest) return
    // Giữ đơn đang chọn trong danh sách khi gõ tìm đơn khác.
    const kept = target.value && !list.some(({ id }) => id === orderId.value) && number ? [target.value] : []
    orders.value = [...kept, ...list]
    if (!orders.value.some(({ id }) => id === orderId.value)) orderId.value = undefined
  } catch {
    // The API client reports the error.
  } finally {
    if (request === latestRequest) loadingOrders.value = false
  }
}
watch(visible, async (open) => {
  const entry = props.entry
  latestRequest++
  if (!open || !entry) return
  action.value = entry.resolvable ? suggestedAction(entry) : 'NOTE'
  orders.value = []
  orderId.value = undefined
  returnMethod.value = undefined
  unsure.value = undefined
  note.value = ''
  if (!entry.resolvable) return
  // Đơn của chính khoản này có thể cũ hơn các đơn trong danh sách mặc định, nên tìm theo số của nó trước.
  if (entry.due && entry.orderNumber) {
    await loadOrders(String(entry.orderNumber))
    if (props.entry === entry) orderId.value = orders.value.find(({ id }) => id === entry.orderId)?.id
  } else await loadOrders()
})
// Số phải trả khách đổi thì phải xác nhận lại, không giữ lựa chọn của số cũ.
watch([action, returning], () => { if (!unsure.value) returnMethod.value = undefined })

const save = async () => {
  const entry = props.entry
  const shop = props.shopId
  if (!entry || shop === undefined || !action.value || !ready.value) return
  const decision: VietQrDecision = unsure.value ?? {
    action: action.value,
    ...(action.value === 'APPLY' ? { orderId: orderId.value, appliedAmount: split.value.applied } : {}),
    ...(action.value === 'RECORDED' ? { orderId: entry.orderId!, appliedAmount: split.value.applied } : {}),
    ...(returning.value !== '0' ? { returnedAmount: returning.value, returnMethod: returnMethod.value } : {}),
    ...(note.value.trim() ? { reason: note.value.trim() } : {})
  }
  saving.value = true
  try {
    const result = await resolveVietQr(entry.id, shop, decision)
    visible.value = false
    if (result.outsideShift) message.warning('Đã lưu. Chưa mở ca nên khoản tiền mặt này không trừ vào két của ca nào.')
    else message.success('Đã xử lý khoản VietQR')
    emit('done')
  } catch {
    // The API client reports the error. Đọc lại khoản này trước, vì máy chủ có thể đã ghi mà phản hồi bị mất.
    const latest = await getVietQrReview(entry.id, shop).catch(() => undefined)
    if (!latest) {
      unsure.value = decision
      return
    }
    unsure.value = undefined
    if (latest.handled && latest.handled.action !== entry.handled?.action) {
      visible.value = false
      message.alertWarning(`${latest.handled.actor ?? 'Nhân viên'} đã xử lý khoản này: ${describeHandled(latest.handled, money)}. Đừng trả thêm tiền cho khách.`)
      emit('done')
      return
    }
    returnMethod.value = undefined
    if (action.value === 'APPLY') await loadOrders(target.value ? String(target.value.orderNumber) : '')
  } finally {
    saving.value = false
  }
}
</script>

<style scoped>
.resolve,
.resolve__part,
.resolve__field {
  display: grid;
  gap: var(--sd-s2);
}

.resolve {
  gap: var(--sd-s4);
}

.resolve p,
.resolve dl,
.resolve dd {
  margin: 0;
}

.resolve dl {
  display: grid;
  gap: var(--sd-s1);
}

.resolve dl > div {
  display: flex;
  justify-content: space-between;
  gap: var(--sd-s3);
}

.resolve dd {
  font-weight: var(--sd-fw-semi);
  text-align: right;
  overflow-wrap: anywhere;
}

.resolve__choices {
  display: grid;
  justify-items: start;
}

.resolve__choices :deep(.el-radio) {
  height: auto;
  min-height: 40px;
  margin: 0;
  white-space: normal;
}
</style>
