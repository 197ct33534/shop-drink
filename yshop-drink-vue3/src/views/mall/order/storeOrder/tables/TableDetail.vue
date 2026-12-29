<template>
  <div>
    <el-dialog v-model="visible" :title="title" width="min(860px, 96vw)" :close-on-click-modal="!isBusy()">
      <div v-loading="loading" class="table-detail" :aria-busy="loading">
        <template v-if="detail">
          <div class="table-detail__summary">
            <DeskBadge v-if="stateTone" :tone="stateTone">{{ tableStates[detail.table.state].label }}</DeskBadge>
            <span v-else>Bàn đang trống</span>
            <span v-if="detail.table.due !== '0'">
              Còn thu <strong>{{ formatMoney(detail.table.due, 'VND') }}</strong>
            </span>
            <span v-if="detail.table.unservedOrders">{{ detail.table.unservedOrders }} đơn chưa giao hết món</span>
          </div>

          <p v-if="detail.oldOrderIds.length" class="desk-note" role="alert">
            <strong>{{ detail.oldOrderIds.length }} đơn cũ chưa thu, {{ formatMoney(detail.table.oldDue, 'VND') }}.</strong>
            Số này không tính vào tiền cả bàn. Chọn từng đơn để thu, hoặc hủy trong danh sách đơn. Còn đơn cũ thì chưa dọn bàn được.
          </p>

          <ul v-if="detail.orders.length" class="table-detail__orders">
            <li v-for="order in detail.orders" :key="order.id" class="table-order">
              <el-checkbox
                v-if="canManage"
                :model-value="selected.has(order.id)"
                :disabled="saving"
                :aria-label="`Chọn đơn ${order.numberId}`"
                @change="toggle(order.id)"
              />
              <div class="table-order__body">
                <p class="table-order__title">
                  <strong>#{{ order.numberId }}</strong>
                  <span class="desk-subtle">
                    {{ formatDate(order.createTime, 'HH:mm DD/MM') }} · {{ sourceLabels[order.orderSource ?? 'QR'] }}
                    <template v-if="movedFrom(order)"> · {{ movedFrom(order) }}</template>
                  </span>
                </p>
                <ul class="table-order__items">
                  <li v-for="(item, index) in order.items" :key="index">
                    {{ item.quantity }} × {{ item.title }}
                    <span v-if="item.options.length" class="desk-subtle">{{ item.options.join(' · ') }}</span>
                    <span v-if="item.note" class="desk-subtle">Ghi chú: {{ item.note }}</span>
                    <span v-if="item.returned" class="desk-subtle">Đã hoàn {{ item.returned }} ly</span>
                  </li>
                </ul>
                <div class="table-order__badges">
                  <DeskBadge :tone="preparationTone[order.preparationStatus]">{{ preparationLabels[order.preparationStatus] }}</DeskBadge>
                  <DeskBadge :tone="paymentTone[order.paymentStatus]">{{ paymentLabel(order) }}</DeskBadge>
                  <DeskBadge v-if="detail.oldOrderIds.includes(order.id)" tone="pending">Đơn cũ</DeskBadge>
                </div>
              </div>
              <div class="table-order__side">
                <strong>{{ formatMoney(order.total, order.currency) }}</strong>
                <span v-if="order.paymentStatus === 'PARTIALLY_PAID'" class="desk-subtle">
                  Đã thu {{ formatMoney(order.collected, 'VND') }} · còn {{ formatMoney(order.remaining, 'VND') }}
                </span>
                <span v-if="order.refunded" class="desk-subtle">Đã hoàn {{ formatMoney(order.refunded, 'VND') }}</span>
                <el-button v-if="splitOf(order)" link type="primary" :disabled="saving" @click="openSplit(order)">
                  {{ splitOf(order) === 'split' ? 'Tách tiền' : 'Các lần thu' }}
                </el-button>
                <el-button v-if="canRefund && canReturnItems(order)" link type="primary" :disabled="saving" @click="openReturn(order)">Hoàn món</el-button>
                <PrintSlipButton v-if="canManage" link :order-id="order.id" :shop-id="order.shopId" />
              </div>
            </li>
          </ul>
          <DeskEmpty v-else compact message="Chưa có đơn nào ở bàn này" />

          <p v-if="canManage && detail.orders.length > 1" class="desk-subtle">
            Chọn một số đơn để thu, in hoặc chuyển riêng. Không chọn thì áp dụng cho cả bàn.
          </p>
          <details v-if="detail.moves.length" class="table-detail__moves">
            <summary>Lịch sử chuyển bàn</summary>
            <ul>
              <li v-for="(move, index) in detail.moves" :key="index">
                {{ formatDate(move.movedAt, 'HH:mm DD/MM') }} · Đơn #{{ numberOf(move.orderId) }}:
                {{ move.fromLabel }} → {{ move.toLabel }}{{ move.kind === 'MERGE' ? ' (gộp bàn)' : '' }}
                <template v-if="move.actor"> · {{ move.actor }}</template>
              </li>
            </ul>
          </details>
        </template>
        <DeskEmpty v-else compact :message="loading ? 'Đang tải bàn…' : 'Chưa tải được bàn'" />
      </div>
      <template #footer>
        <div v-if="detail" class="table-detail__actions">
          <template v-if="canManage">
            <template v-if="paying.total">
              <el-button class="desk-cta" :disabled="saving" @click="openCash">
                Thu tiền mặt {{ payingScope }} · {{ formatMoney(paying.total, 'VND') }}
              </el-button>
              <el-button :disabled="saving" @click="collectTransfer">Đã nhận chuyển khoản {{ payingScope }}</el-button>
            </template>
            <PrintSlipButton
              v-if="printing.length && shopId && tableId"
              :shop-id="shopId"
              :table="{ id: tableId, orderIds: printing }"
              :label="selected.size ? `In phiếu ${printing.length} đơn` : 'In phiếu cả bàn'"
            />
            <el-button v-if="detail.orders.length" :disabled="saving" @click="openMove">
              {{ selected.size ? `Chuyển ${selected.size} đơn` : 'Chuyển hoặc gộp bàn' }}
            </el-button>
            <el-button
              v-if="detail.table.state === 'AWAITING_CLEAR'"
              class="desk-primary"
              :loading="saving"
              @click="clearTable"
            >
              Dọn bàn xong
            </el-button>
          </template>
          <el-button v-if="canSell && detail.table.enabled" :disabled="saving" @click="sell">Tạo đơn cho bàn này</el-button>
        </div>
      </template>
    </el-dialog>

    <el-dialog
      v-model="moveDialog"
      :title="selected.size ? `Chuyển ${selected.size} đơn khỏi ${label}` : `Chuyển ${label}`"
      width="min(480px, 94vw)"
      :close-on-click-modal="false"
      :show-close="!saving"
      :close-on-press-escape="!saving"
    >
      <el-form label-position="top" @submit.prevent="move">
        <el-form-item label="Chuyển tới bàn">
          <el-select v-model="targetId" filterable placeholder="Chọn bàn" class="table-detail__target" :disabled="saving">
            <el-option
              v-for="table in targets"
              :key="table.id"
              :label="`${table.label} · ${tableStates[table.state].label}`"
              :value="table.id"
            />
          </el-select>
        </el-form-item>
      </el-form>
      <p v-if="merging" class="desk-note" role="alert">
        <strong>{{ target?.label }} đang có khách.</strong>
        Các đơn sẽ nằm chung một bàn và có thể thu chung. Từng đơn gốc vẫn được giữ riêng.
      </p>
      <p class="desk-subtle">Biên nhận trên điện thoại của khách và tem đã tạo vẫn ghi bàn cũ.</p>
      <template #footer>
        <el-button :disabled="saving" @click="moveDialog = false">Quay lại</el-button>
        <el-button type="primary" :loading="saving" :disabled="!target" @click="move">
          {{ merging ? `Gộp vào ${target?.label}` : 'Chuyển bàn' }}
        </el-button>
      </template>
    </el-dialog>

    <SplitPaymentDialog v-model="splitDialog" :order="splitOrder" @changed="afterSplit" />
    <PartialRefundDialog v-model="returnDialog" :order="returnOrder" @changed="afterSplit" />
    <CollectCashDialog v-model="cashDialog" :group="cashGroup" :save="saveCash">
      <template #print>
        <PrintSlipButton v-if="cashDue && shopId && tableId" :shop-id="shopId" :table="{ id: tableId, orderIds: cashDue.orderIds }" />
      </template>
    </CollectCashDialog>
  </div>
</template>

<script setup lang="ts">
import {
  clearDeskTable,
  collectDeskTable,
  getDeskTable,
  moveDeskTable,
  type DeskTable,
  type DeskTableDetail
} from '@/api/mall/order/storeOrder/deskTables'
import { formatMoney } from '@/utils/formatMoney'
import { formatDate } from '@/utils/formatTime'
import { checkPermi } from '@/utils/permission'
import { newRequestId } from '../counter/cart.mjs'
import CollectCashDialog from '../guestDesk/CollectCashDialog.vue'
import DeskBadge from '../guestDesk/DeskBadge.vue'
import DeskEmpty from '../guestDesk/DeskEmpty.vue'
import { movedFrom, paymentLabel, paymentTone, preparationTone, sourceLabels } from '../guestDesk/status'
import PartialRefundDialog from '../refund/PartialRefundDialog.vue'
import { canReturnItems } from '../refund/partialRefund.mjs'
import PrintSlipButton from '../slip/PrintSlipButton.vue'
import SplitPaymentDialog from '../split/SplitPaymentDialog.vue'
import { useSplitShops } from '../split/useSplitShops'
import { collectable, requestIds, slipOrders, tableStates } from './tableMap.mjs'

/** Các đơn của một bàn và thao tác thu, chuyển, gộp, dọn. Lỗi nào cũng tải lại bàn, vì thường do người khác vừa thao tác. */
const props = defineProps<{ shopId?: number; tableId?: number; tables: DeskTable[]; canSell: boolean }>()
const emit = defineEmits<{ changed: []; sell: [table: { tableId: number; label: string }] }>()
const visible = defineModel<boolean>({ required: true })
const message = useMessage()
const canManage = checkPermi(['order:store-order:guest-cash'])
const canRefund = checkPermi(['order:store-order:guest-cancel'])
const preparationLabels = {
  PENDING: 'Chờ pha chế',
  PREPARING: 'Đang pha chế',
  READY: 'Sẵn sàng',
  COMPLETED: 'Đã giao món',
  CANCELED: 'Đã hủy'
} as const

const detail = ref<DeskTableDetail>()
const selected = ref<ReadonlySet<number>>(new Set())
const loading = ref(false)
const saving = ref(false)
const cashDialog = ref(false)
const moveDialog = ref(false)
const { splitOf } = useSplitShops()
const splitDialog = ref(false)
const splitOrder = ref<DeskTableDetail['orders'][number]>()
const returnDialog = ref(false)
const returnOrder = ref<DeskTableDetail['orders'][number]>()
const targetId = ref<number>()
const ids = requestIds(newRequestId)
let latestRequest = 0

const label = computed(() => detail.value?.table.label ?? props.tables.find(({ id }) => id === props.tableId)?.label ?? '')
const title = computed(() => label.value || 'Bàn')
const stateTone = computed(() => detail.value && tableStates[detail.value.table.state].tone)
const paying = computed(() => collectable(detail.value?.orders ?? [], selected.value, detail.value?.oldOrderIds))
const printing = computed(() => slipOrders(detail.value?.orders ?? [], selected.value, detail.value?.oldOrderIds))
const payingScope = computed(() => (selected.value.size ? `${paying.value.orders.length} đơn` : 'cả bàn'))
// Số đơn và số tiền thu ngân đang xác nhận. Giữ nguyên tới khi ghi xong, dù bàn vừa tải lại và có thêm đơn.
type Due = { orderIds: number[]; total: string }
const cashDue = shallowRef<Due>()
const cashGroup = shallowRef<{ label: string; total: string }>()
const targets = computed(() => props.tables.filter(({ id, enabled }) => enabled && id !== props.tableId))
const target = computed(() => targets.value.find(({ id }) => id === targetId.value))
const merging = computed(() => !!target.value && target.value.state !== 'EMPTY')
const numberOf = (orderId: number) => detail.value?.orders.find(({ id }) => id === orderId)?.numberId ?? orderId

const isBusy = () => saving.value || loading.value || cashDialog.value || splitDialog.value || returnDialog.value || moveDialog.value

const refresh = async (quiet = false) => {
  const { shopId, tableId } = props
  if (!visible.value || shopId === undefined || tableId === undefined) return
  const request = ++latestRequest
  if (!quiet) loading.value = true
  try {
    const latest = await getDeskTable(shopId, tableId, quiet)
    if (request !== latestRequest) return
    detail.value = latest
    selected.value = new Set(latest.orders.map(({ id }) => id).filter((id) => selected.value.has(id)))
  } finally {
    if (request === latestRequest) loading.value = false
  }
}
defineExpose({ refresh, isBusy })

watch(visible, (open) => {
  latestRequest++
  loading.value = false
  if (!open) return // giữ nội dung cũ trong lúc hộp thoại mờ dần
  detail.value = undefined
  selected.value = new Set()
  refresh().catch(() => undefined)
})

const toggle = (id: number) => {
  const next = new Set(selected.value)
  if (!next.delete(id)) next.add(id)
  selected.value = next
}

/** Chạy một thao tác rồi tải lại bàn và sơ đồ, dù thành công hay lỗi. */
const act = async <T,>(action: () => Promise<T>) => {
  saving.value = true
  try {
    const result = await action()
    ids.done()
    return result
  } finally {
    emit('changed')
    await refresh(true).catch(() => undefined)
    saving.value = false
  }
}

const dueNow = (): Due | undefined => {
  const { orders, total } = paying.value
  return total ? { orderIds: orders.map(({ id }) => id), total } : undefined
}
const collect = (due: Due, method: 'cash' | 'bank_transfer', tendered?: string) => {
  const body = {
    shopId: props.shopId!,
    tableId: props.tableId!,
    orderIds: due.orderIds,
    amount: due.total,
    method,
    ...(tendered ? { tendered } : {})
  }
  return act(() => collectDeskTable({ ...body, requestId: ids.for(body) }))
}

const openCash = () => {
  const due = dueNow()
  if (!due) return
  cashDue.value = due
  cashGroup.value = { label: `${label.value} · ${due.orderIds.length} đơn`, total: due.total }
  cashDialog.value = true
}
const saveCash = async (tendered: string) => {
  if (saving.value || !cashDue.value) return undefined
  return collect(cashDue.value, 'cash', tendered)
}

const collectTransfer = async () => {
  const due = dueNow()
  if (saving.value || !due) return
  saving.value = true
  try {
    await message.confirm(
      `Tài khoản ngân hàng của quán đã nhận đúng ${formatMoney(due.total, 'VND')} cho ${due.orderIds.length} đơn của ${label.value}? Kiểm tra trong ứng dụng ngân hàng trước khi xác nhận.`)
    await collect(due, 'bank_transfer')
    message.success('Đã ghi nhận chuyển khoản')
  } catch {
    // Thu ngân bấm hủy, hoặc API client đã báo lỗi.
  } finally {
    saving.value = false
  }
}

const openSplit = (order: DeskTableDetail['orders'][number]) => {
  splitOrder.value = order
  splitDialog.value = true
}
const openReturn = (order: DeskTableDetail['orders'][number]) => {
  returnOrder.value = order
  returnDialog.value = true
}
const afterSplit = () => {
  emit('changed')
  refresh(true).catch(() => undefined)
}

const openMove = () => {
  ids.done() // Bàn có thể đã chuyển đi rồi quay lại, nên mỗi lần mở hộp thoại là một lần chuyển mới.
  targetId.value = undefined
  moveDialog.value = true
}
const move = async () => {
  const to = target.value
  if (saving.value || !to || !detail.value) return
  const seenOrderIds = detail.value.orders.map(({ id }) => id)
  const body = {
    shopId: props.shopId!,
    fromTableId: props.tableId!,
    toTableId: to.id,
    seenOrderIds,
    orderIds: seenOrderIds.filter((id) => !selected.value.size || selected.value.has(id)),
    merge: merging.value
  }
  try {
    const result = await act(() => moveDeskTable({ ...body, requestId: ids.for(body) }))
    message.success(`Đã ${result.kind === 'MERGE' ? 'gộp vào' : 'chuyển sang'} ${result.toLabel}`)
    if (!detail.value?.orders.length) visible.value = false
  } catch {
    // The API client reports the error.
  } finally {
    moveDialog.value = false
  }
}

const clearTable = async () => {
  if (saving.value || !detail.value) return
  const seen = detail.value.orders.map(({ id }) => id)
  try {
    await act(() => clearDeskTable(props.shopId!, props.tableId!, seen))
    message.success(`${label.value} đã trống`)
    visible.value = false
  } catch {
    // The API client reports the error.
  }
}

const sell = () => {
  if (!detail.value) return
  emit('sell', { tableId: detail.value.table.id, label: detail.value.table.label })
}
</script>

<style scoped>
.table-detail ul {
  padding: 0;
  margin: 0;
  list-style: none;
}

.table-detail__summary,
.table-detail__actions,
.table-order__badges {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: var(--sd-s2);
}

.table-detail__summary {
  column-gap: var(--sd-s4);
  margin-bottom: var(--sd-s3);
}

.table-detail__actions {
  justify-content: flex-end;
}

.table-detail__actions .el-button {
  margin: 0;
}

.table-order {
  display: flex;
  align-items: flex-start;
  gap: var(--sd-s3);
  padding: var(--sd-s3) 0;
  border-top: 1px solid var(--sd-line);
}

.table-order .el-checkbox {
  --el-checkbox-input-border: 1px solid var(--sd-ink-2);
  width: 44px;
  height: 44px;
  justify-content: center;
}

.table-order__body {
  display: grid;
  flex: 1;
  gap: var(--sd-s2);
  min-width: 0;
}

.table-order__title {
  display: flex;
  flex-wrap: wrap;
  align-items: baseline;
  gap: var(--sd-s2);
  margin: 0;
}

.table-order__items li {
  display: flex;
  flex-wrap: wrap;
  align-items: baseline;
  column-gap: var(--sd-s2);
}

.table-order__items .desk-subtle,
.table-order__title .desk-subtle {
  margin: 0;
}

.table-order__side .desk-subtle {
  margin: 0;
  text-align: right;
}

.table-order__side {
  display: grid;
  justify-items: end;
  gap: var(--sd-s1);
}

.table-detail__moves {
  margin-top: var(--sd-s3);
}

.table-detail__moves summary {
  min-height: 44px;
  line-height: 44px;
  cursor: pointer;
}

.table-detail__target {
  width: 100%;
}
</style>
