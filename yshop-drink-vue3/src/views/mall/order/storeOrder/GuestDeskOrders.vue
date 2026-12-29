<template>
  <section :class="{ 'desk-panel': !queue }" aria-label="Đơn tại bàn">
    <el-form class="desk-tools" :class="{ 'prep-tools': queue }" inline @submit.prevent="refreshOrders">
      <el-form-item label="Chi nhánh">
        <el-select
          v-model="shopId"
          placeholder="Chọn chi nhánh"
          class="desk-branch-select"
          :loading="loadingShops"
          @change="changeShop"
        >
          <el-option v-for="shop in shops" :key="shop.id" :label="shop.name" :value="shop.id" />
        </el-select>
      </el-form-item>
      <el-form-item label="Bàn">
        <el-select
          v-model="tableId"
          clearable
          placeholder="Tất cả bàn"
          class="desk-table-select"
          :disabled="shopId === undefined"
          :loading="loadingTables"
          @change="refreshOrders"
        >
          <el-option
            v-for="table in tables"
            :key="table.id"
            :label="table.enabled ? table.label : table.label + ' (đã tắt)'"
            :value="table.id"
          />
        </el-select>
      </el-form-item>
      <el-form-item v-if="history" label="Nguồn đơn">
        <el-select
          v-model="source"
          clearable
          placeholder="Tất cả nguồn"
          class="desk-table-select"
          :disabled="shopId === undefined"
          @change="refreshOrders"
        >
          <el-option :label="sourceLabels.QR" value="QR" />
          <el-option :label="sourceLabels.COUNTER" value="COUNTER" />
        </el-select>
      </el-form-item>
      <el-form-item>
        <el-button native-type="submit" :disabled="shopId === undefined">Làm mới</el-button>
        <ExportOrders
          v-if="history"
          :shop-id="shopId"
          :table-id="tableId || undefined"
          :source="source || undefined"
          :total="total"
        />
      </el-form-item>
      <el-form-item label="Chuông báo đơn mới">
        <el-switch
          :model-value="chimeOn"
          :active-text="chimeOn ? 'Bật' : 'Tắt'"
          @change="setChime"
        />
      </el-form-item>
      <span v-if="queue && shopId !== undefined" class="prep-total" aria-live="polite">
        {{ total }} đơn trong hàng chờ
      </span>
      <p v-if="shopId !== undefined" class="desk-live">
        <span :data-tone="lost ? 'danger' : undefined">{{ liveNote }}</span>
        <span v-if="chimeBlocked" data-tone="pending" role="status">
          · Trình duyệt đang chặn tiếng chuông. Bấm vào bất kỳ đâu trên màn hình để bật tiếng.
        </span>
      </p>
    </el-form>
    <OrderingPause v-if="canCollectCash" :shop-id="shopId" class="mt-12px" />
    <div v-if="queue" v-loading="loadingOrders" :aria-busy="loadingOrders">
      <PreparationBoard
        v-if="visibleBoardOrders.length"
        :orders="visibleBoardOrders"
        :new-ids="newOrderIds"
        :preparation="preparation"
        :can-prepare="canPrepare"
        :preparing-id="preparingId"
        :loading="loadingOrders"
        @advance="advancePreparation"
      />
      <DeskEmpty v-else class="desk-panel" :message="loadingOrders ? 'Đang tải đơn…' : emptyText" />
    </div>
    <el-table
      v-else
      class="desk-table"
      v-loading="loadingOrders"
      :data="orders"
      row-key="id"
      :row-class-name="rowClass"
      :empty-text="emptyText"
    >
      <el-table-column label="Mã đơn" prop="orderId" min-width="150" />
      <el-table-column label="Số nhận món" prop="numberId" min-width="120" />
      <el-table-column label="Chi nhánh" min-width="145">
        <template #default="{ row }">{{ shopName(row.shopId) }}</template>
      </el-table-column>
      <el-table-column label="Nơi nhận" min-width="125">
        <template #default="{ row }">
          {{ placeName(row) }}
          <p v-if="movedFrom(row)" class="desk-subtle">{{ movedFrom(row) }}</p>
          <p v-if="row.orderSource === 'COUNTER'" class="desk-subtle">{{ sourceLabels.COUNTER }}</p>
        </template>
      </el-table-column>
      <el-table-column v-if="history" label="Pha chế" min-width="140">
        <template #default="{ row }">
          <DeskBadge :tone="preparationTone[row.preparationStatus as GuestPreparationStatus]">
            {{ preparation[row.preparationStatus]?.label ?? 'Chưa rõ' }}
          </DeskBadge>
        </template>
      </el-table-column>
      <el-table-column v-if="history" label="Thanh toán" min-width="165">
        <template #default="{ row }">
          <DeskBadge :tone="paymentTone[row.paymentStatus as GuestDeskOrder['paymentStatus']]">
            {{ paymentLabel(row) }}
          </DeskBadge>
          <p v-if="!owes(row)" class="desk-subtle">
            {{ paymentMethodLabels[row.paymentMethod as GuestPaymentMethod] ?? 'Chưa rõ phương thức' }}
          </p>
          <p v-if="row.refunded" class="desk-subtle">Đã hoàn {{ formatMoney(row.refunded, 'VND') }}</p>
        </template>
      </el-table-column>
      <el-table-column label="Số tiền phải trả" min-width="140">
        <template #default="{ row }">
          {{ formatMoney(row.total, row.currency ?? null) }}
          <p v-if="row.paymentStatus === 'PARTIALLY_PAID'" class="desk-subtle">
            Đã thu {{ formatMoney(row.collected, 'VND') }} · <strong>còn {{ formatMoney(row.remaining, 'VND') }}</strong>
          </p>
          <el-button v-if="!canCollectCash && row.collected && splitOf(row)" link type="primary" @click="openSplit(row)">Các lần thu</el-button>
        </template>
      </el-table-column>
      <el-table-column label="Giờ đặt đơn" min-width="155">
        <template #default="{ row }">{{ formatDate(row.createTime, 'DD/MM/YYYY HH:mm') }}</template>
      </el-table-column>
      <el-table-column v-if="canCollectCash" label="Thu tiền tại quầy" min-width="205">
        <template #default="{ row }">
          <div v-if="dueAmount(row)" class="desk-pay-actions">
            <el-button
              class="desk-cta"
              :loading="collecting?.id === row.id && collecting.method === 'cash'"
              :disabled="collecting !== undefined"
              @click="openCash(row)"
            >
              Thu tiền mặt
            </el-button>
            <el-button
              :loading="collecting?.id === row.id && collecting.method === 'bank_transfer'"
              :disabled="collecting !== undefined"
              @click="collectTransfer(row)"
            >
              Đã nhận chuyển khoản
            </el-button>
            <el-button v-if="splitOf(row)" :disabled="collecting !== undefined" @click="openSplit(row)">
              {{ splitOf(row) === 'split' ? 'Tách tiền' : 'Các lần thu' }}
            </el-button>
          </div>
        </template>
      </el-table-column>
      <el-table-column v-if="canPrintSlip" label="Phiếu" min-width="100">
        <template #default="{ row }"><PrintSlipButton link :order-id="row.id" :shop-id="row.shopId" /></template>
      </el-table-column>
      <el-table-column v-if="canCancel" label="Hủy, hoàn tiền" min-width="160">
        <template #default="{ row }">
          <el-button
            v-if="isCancelable(row)"
            type="danger"
            link
            @click="openCancellation(row)"
          >
            {{ refundsAtDesk(row) ? 'Hủy và hoàn tiền' : 'Hủy đơn' }}
          </el-button>
          <el-button v-else-if="awaitsRefund(row)" type="primary" link @click="openRefund(row)">
            Đã trả tiền khách
          </el-button>
          <el-button v-if="canReturnItems(row)" class="desk-return" type="primary" link @click="openReturn(row)">Hoàn món</el-button>
        </template>
      </el-table-column>
      <template #empty><DeskEmpty :message="emptyText" /></template>
    </el-table>
    <Pagination v-model:page="pageNo" v-model:limit="pageSize" :total="total" @pagination="loadOrders" />
    <el-dialog
      v-model="cancelDialog"
      title="Xác nhận hủy đơn"
      width="min(520px, 94vw)"
      :close-on-click-modal="false"
      :close-on-press-escape="!canceling"
      :show-close="!canceling"
    >
      <template v-if="selectedCancellation">
        <p>Mã đơn {{ selectedCancellation.orderId }} · {{ placeName(selectedCancellation) }}</p>
        <RefundChoice
          v-if="refundsAtDesk(selectedCancellation)"
          v-model="refundChoice"
          allow-later
          :paid-by="selectedCancellation.paymentMethod"
          :methods="selectedCancellation.collectedBy"
          :refunded="selectedCancellation.refunded && formatMoney(selectedCancellation.refunded, selectedCancellation.currency)"
          :amount="formatMoney(amountToReturn(selectedCancellation), selectedCancellation.currency)"
          :disabled="canceling"
        />
        <p v-else-if="selectedCancellation.paymentStatus === 'PAID'">
          Khách đã chuyển khoản VietQR. Không trả tiền mặt tại quầy, giao dịch sẽ được đưa vào đối soát hoàn tiền.
        </p>
        <p v-else>Đơn chưa thu tiền.</p>
        <p>{{ cancellationPolicy }}</p>
        <el-form @submit.prevent="submitCancellation">
          <el-form-item label="Lý do hủy" required>
            <el-input
              v-model="cancelReason"
              type="textarea"
              maxlength="255"
              show-word-limit
              :disabled="canceling"
              :rows="3"
            />
          </el-form-item>
        </el-form>
      </template>
      <template #footer>
        <el-button :disabled="canceling" @click="cancelDialog = false">Quay lại</el-button>
        <el-button
          type="danger"
          :loading="canceling"
          :disabled="!cancelReason.trim() || needsRefundChoice"
          @click="submitCancellation"
        >
          {{ refundChoice && refundChoice !== 'later' ? 'Hủy và ghi nhận đã hoàn' : 'Xác nhận hủy' }}
        </el-button>
      </template>
    </el-dialog>
    <CollectCashDialog v-model="cashDialog" :order="cashOrder" :save="saveCash" />
    <SplitPaymentDialog v-model="splitDialog" :order="splitOrder" @changed="fetchOrders(true).catch(() => undefined)" />
    <PartialRefundDialog v-model="returnDialog" :order="returnOrder" @changed="fetchOrders(true).catch(() => undefined)" />
    <RefundDialog v-model="refundDialog" :order="refundOrder" :save="confirmGuestRefund" @done="loadOrders" />
  </section>
</template>

<script setup lang="ts">
import { useRoute } from 'vue-router'
import {
  getGuestOrderShops,
  getGuestOrderTables,
  getGuestUnpaidOrders,
  getGuestOrderHistory,
  cancelGuestOrder,
  getGuestPreparationQueue,
  setGuestPreparationStatus,
  confirmGuestCash,
  confirmGuestRefund,
  confirmGuestTransfer,
  type GuestPaymentMethod,
  type GuestPreparationStatus,
  type GuestOrderShop,
  type GuestOrderTable,
  type GuestDeskOrder
} from '@/api/mall/order/storeOrder/guest'
import { formatMoney, normalizeVndAmount } from '@/utils/formatMoney'
import { formatDate } from '@/utils/formatTime'
import { checkPermi } from '@/utils/permission'
import PreparationBoard from './guestDesk/PreparationBoard.vue'
import DeskBadge from './guestDesk/DeskBadge.vue'
import ExportOrders from './guestDesk/ExportOrders.vue'
import DeskEmpty from './guestDesk/DeskEmpty.vue'
import CollectCashDialog from './guestDesk/CollectCashDialog.vue'
import OrderingPause from './guestDesk/OrderingPause.vue'
import RefundChoice, { type RefundDecision } from './guestDesk/RefundChoice.vue'
import RefundDialog from './guestDesk/RefundDialog.vue'
import PartialRefundDialog from './refund/PartialRefundDialog.vue'
import { canReturnItems } from './refund/partialRefund.mjs'
import PrintSlipButton from './slip/PrintSlipButton.vue'
import SplitPaymentDialog from './split/SplitPaymentDialog.vue'
import { useSplitShops } from './split/useSplitShops'
import {
  amountDue,
  amountToReturn,
  awaitsRefund,
  movedFrom,
  owes,
  paymentLabel,
  paymentMethodLabels,
  paymentTone,
  placeName,
  preparationTone,
  sourceLabels,
  transferPrompt
} from './guestDesk/status'
import { useAutoRefresh, useOrderChime } from './guestDesk/autoRefresh'

const props = defineProps<{ queue?: boolean; history?: boolean }>()
const route = useRoute()
const canPrepare = computed(() => props.queue && checkPermi(['order:store-order:guest-prepare']))
const canCollectCash = computed(() => !props.queue && !props.history && checkPermi(['order:store-order:guest-cash']))
const canPrintSlip = computed(() => !props.queue && checkPermi(['order:store-order:guest-cash']))
const canCancel = computed(() => !props.queue && checkPermi(['order:store-order:guest-cancel']))
const message = useMessage()
const preparingId = ref<number>()
const collecting = ref<{ id: number; method: 'cash' | 'bank_transfer' }>()
const selectedCancellation = ref<GuestDeskOrder>()
const cancelDialog = ref(false)
const cancelReason = ref('')
const canceling = ref(false)
const refundChoice = ref<RefundDecision>()
const cashDialog = ref(false)
const cashOrder = ref<GuestDeskOrder>()
const { splitOf } = useSplitShops()
const splitDialog = ref(false)
const splitOrder = ref<GuestDeskOrder>()
const returnDialog = ref(false)
const returnOrder = ref<GuestDeskOrder>()
const refundDialog = ref(false)
const refundOrder = ref<GuestDeskOrder>()
const cancellationPolicy = computed(() => {
  return selectedCancellation.value?.preparationStatus === 'PENDING'
    ? 'Món được trả về tồn kho vì đơn chưa pha chế.'
    : 'Đơn đã pha chế nên món không được trả về tồn kho.'
})
const needsRefundChoice = computed(() =>
  selectedCancellation.value !== undefined && refundsAtDesk(selectedCancellation.value) && !refundChoice.value)
const preparation: Record<GuestPreparationStatus, {
  label: string
  next?: GuestPreparationStatus
  action?: string
}> = {
  PENDING: { label: 'Chờ pha chế', next: 'PREPARING', action: 'Bắt đầu pha chế' },
  PREPARING: { label: 'Đang pha chế', next: 'READY', action: 'Món đã sẵn sàng' },
  READY: { label: 'Sẵn sàng', next: 'COMPLETED', action: 'Đã giao món' },
  COMPLETED: { label: 'Đã giao món' },
  CANCELED: { label: 'Đã hủy' }
}

const loadingShops = ref(false)
const loadingTables = ref(false)
const loadingOrders = ref(false)
const shops = ref<GuestOrderShop[]>([])
const tables = ref<GuestOrderTable[]>([])
const orders = ref<GuestDeskOrder[]>([])
const shopId = ref<number>()
const tableId = ref<number | ''>()
const source = ref<'QR' | 'COUNTER' | ''>()
const pageNo = ref(1)
const pageSize = ref(50) // Số đếm đầu cột tính theo trang, để 10 thì quán đông bị giấu đơn
const total = ref(0)
// Keep the lane scroll positions on refresh. A change of filter or page hides the old snapshot.
// The snapshot is also what the next refresh is compared with to spot newly arrived orders.
const boardKey = computed(() => [shopId.value, tableId.value, source.value, pageNo.value, pageSize.value].join('/'))
const boardSnapshot = shallowRef<{ key: string; rows: GuestDeskOrder[] }>()
const newOrderIds = shallowRef<ReadonlySet<number>>(new Set())
const rowClass = ({ row }: { row: GuestDeskOrder }) => (newOrderIds.value.has(row.id) ? 'desk-row--new' : '')
const visibleBoardOrders = computed(() => {
  const snapshot = boardSnapshot.value
  return snapshot && snapshot.key === boardKey.value ? snapshot.rows : []
})
const emptyText = computed(() => {
  if (shopId.value === undefined) return 'Chọn chi nhánh để xem đơn'
  if (props.queue) return 'Không có đơn chờ xử lý'
  return props.history ? 'Không có đơn' : 'Không có đơn chưa thanh toán'
})
let latestOrderRequest = 0
let latestTableRequest = 0
let newestOrderId = 0

const shopName = (id: number) => shops.value.find((shop) => shop.id === id)?.name ?? id

// `quiet` là lượt tự cập nhật: không che màn hình, không xóa danh sách đang xem, lỗi thì giữ nguyên đơn cũ.
const fetchOrders = async (quiet: boolean) => {
  const branch = shopId.value
  if (branch === undefined) return
  const requestId = ++latestOrderRequest
  const key = boardKey.value
  if (!quiet) {
    loadingOrders.value = true
    orders.value = []
  }
  try {
    const readOrders = props.queue
      ? getGuestPreparationQueue
      : props.history ? getGuestOrderHistory : getGuestUnpaidOrders
    const data = await readOrders({
      shopId: branch,
      tableId: tableId.value || undefined,
      source: source.value || undefined,
      pageNo: pageNo.value,
      pageSize: pageSize.value
    }, quiet)
    if (requestId !== latestOrderRequest) return
    orders.value = data.list
    total.value = data.total
    synced()
    const previous = boardSnapshot.value
    const previousIds = new Set(previous?.rows.map(({ id }) => id))
    // Đơn mới luôn có id lớn hơn mọi đơn đã thấy, nên đơn dồn từ trang khác sang không bị tính là mới.
    const arrived = previous?.key === key
      ? data.list.filter(({ id }) => !previousIds.has(id) && id > newestOrderId)
      : []
    newestOrderId = Math.max(newestOrderId, ...data.list.map(({ id }) => id))
    newOrderIds.value = new Set(arrived.map(({ id }) => id))
    boardSnapshot.value = { key, rows: data.list }
    if (arrived.some(({ preparationStatus }) => preparationStatus === 'PENDING')) chime()
    if (pageNo.value > 1 && !data.list.length && (pageNo.value - 1) * pageSize.value >= data.total) {
      pageNo.value = Math.max(1, Math.ceil(data.total / pageSize.value))
      await fetchOrders(quiet)
    }
  } catch (error) {
    if (requestId !== latestOrderRequest) return
    if (quiet) throw error
    total.value = 0
    boardSnapshot.value = undefined
  } finally {
    if (!quiet && requestId === latestOrderRequest) loadingOrders.value = false
  }
}

const loadOrders = () => fetchOrders(false)

const { chimeOn, chimeBlocked, setChime, chime } = useOrderChime()
const { lost, liveNote, synced } = useAutoRefresh(
  () => fetchOrders(true),
  () =>
    shopId.value === undefined ||
    loadingOrders.value ||
    preparingId.value !== undefined ||
    collecting.value !== undefined ||
    canceling.value ||
    cancelDialog.value ||
    cashDialog.value ||
    splitDialog.value ||
    returnDialog.value ||
    refundDialog.value
)

const refreshOrders = () => {
  pageNo.value = 1
  return loadOrders()
}

const advancePreparation = async (order: GuestDeskOrder) => {
  const next = preparation[order.preparationStatus]?.next
  if (!canPrepare.value || preparingId.value !== undefined || !next) return
  preparingId.value = order.id
  try {
    await setGuestPreparationStatus(order.id, order.shopId, next)
    message.success('Đã cập nhật trạng thái pha chế')
  } catch {
    // The API client reports the error. Reload to reflect any concurrent update.
  } finally {
    if (shopId.value === order.shopId) await loadOrders()
    preparingId.value = undefined
  }
}

const dueAmount = (order: GuestDeskOrder) => {
  if (order.currency !== 'VND' || !owes(order)) return
  const amount = normalizeVndAmount(amountDue(order))
  return amount === '0' ? undefined : amount
}

const openSplit = (order: GuestDeskOrder) => {
  splitOrder.value = order
  splitDialog.value = true
}

const openCash = (order: GuestDeskOrder) => {
  if (!canCollectCash.value || !dueAmount(order) || collecting.value !== undefined) return
  cashOrder.value = order
  cashDialog.value = true
}

// Trả về true khi máy chủ đã ghi nhận, để hộp thoại hiện tiền thối.
const saveCash = async (tendered: string) => {
  const order = cashOrder.value
  const amount = order && dueAmount(order)
  if (!order || !amount || collecting.value !== undefined) return undefined
  collecting.value = { id: order.id, method: 'cash' }
  try {
    return await confirmGuestCash(order.id, order.shopId, amount, tendered)
  } finally {
    // Tải lại cả khi lỗi, vì người khác có thể vừa thu đơn này.
    if (shopId.value === order.shopId) await loadOrders()
    collecting.value = undefined
  }
}

const collectTransfer = async (order: GuestDeskOrder) => {
  const amount = dueAmount(order)
  if (!canCollectCash.value || !amount || collecting.value !== undefined) return
  collecting.value = { id: order.id, method: 'bank_transfer' }
  try {
    await message.confirm(transferPrompt(formatMoney(amount, 'VND'), order.orderId))
  } catch {
    collecting.value = undefined
    return
  }

  try {
    await confirmGuestTransfer(order.id, order.shopId, amount)
    message.success('Đã ghi nhận chuyển khoản')
  } catch {
    // The API client reports the error. Refresh to reflect any concurrent payment.
  } finally {
    if (shopId.value === order.shopId) await loadOrders()
    collecting.value = undefined
  }
}

const openReturn = (order: GuestDeskOrder) => {
  if (!canCancel.value) return
  returnOrder.value = order
  returnDialog.value = true
}

const openRefund = (order: GuestDeskOrder) => {
  if (!canCancel.value) return
  refundOrder.value = order
  refundDialog.value = true
}

// VietQR mô phỏng được hoàn qua bước đối soát riêng.
const refundsAtDesk = (order: GuestDeskOrder) =>
  (order.paymentStatus === 'PAID' || order.paymentStatus === 'PARTIALLY_PAID') && order.paymentMethod !== 'vietqr_simulated'

const isCancelable = (order: GuestDeskOrder): order is GuestDeskOrder & {
  preparationStatus: Exclude<GuestPreparationStatus, 'CANCELED'>
  paymentStatus: 'UNPAID' | 'PARTIALLY_PAID' | 'PAID'
} =>
  order.preparationStatus !== 'CANCELED' &&
  order.currency === 'VND' &&
  (owes(order) || order.paymentStatus === 'PAID')

const openCancellation = (order: GuestDeskOrder) => {
  if (!canCancel.value || canceling.value || !isCancelable(order)) return
  selectedCancellation.value = order
  cancelReason.value = ''
  refundChoice.value = undefined
  cancelDialog.value = true
}

const submitCancellation = async () => {
  const order = selectedCancellation.value
  const reason = cancelReason.value.trim()
  if (!canCancel.value || canceling.value || !order || !isCancelable(order) || !reason || needsRefundChoice.value) return
  canceling.value = true
  try {
    const result = await cancelGuestOrder({
      id: order.id,
      shopId: order.shopId,
      reason,
      expectedPaymentStatus: order.paymentStatus,
      expectedCollected: order.collected,
      expectedRefunded: order.refunded,
      expectedPreparationStatus: order.preparationStatus,
      refundMethod: refundsAtDesk(order) && refundChoice.value !== 'later' ? refundChoice.value : undefined
    })
    cancelDialog.value = false
    message.success(result.paymentStatus === 'REFUNDED'
      ? `Đã hủy đơn và ghi nhận hoàn ${formatMoney(amountToReturn(order), 'VND')}`
      : result.paymentStatus === 'REFUND_REVIEW'
        ? refundsAtDesk(order)
          ? 'Đã hủy đơn. Khi trả tiền xong, bấm "Đã trả tiền khách" trong Lịch sử đơn.'
          : 'Đã hủy đơn. Khoản chuyển khoản đang chờ đối soát hoàn tiền.'
        : 'Đã hủy đơn')
    if (order.preparationStatus === 'PENDING' && !result.restocked) {
      message.warning('Món đã đổi hoặc bị xóa khỏi thực đơn nên tồn kho không tự trả lại. Kiểm tra tồn của món.')
    }
  } catch {
    // Require a fresh confirmation against the current order state.
    cancelDialog.value = false
  } finally {
    if (shopId.value === order.shopId) await loadOrders()
    canceling.value = false
  }
}

const loadTables = async (branch: number) => {
  const requestId = ++latestTableRequest
  loadingTables.value = true
  try {
    const data = await getGuestOrderTables(branch)
    if (requestId === latestTableRequest) tables.value = data
  } catch {
    // The request client reports the error.
  } finally {
    if (requestId === latestTableRequest) loadingTables.value = false
  }
}

const changeShop = async () => {
  tableId.value = undefined
  tables.value = []
  total.value = 0
  if (shopId.value === undefined) return
  await Promise.all([loadTables(shopId.value), refreshOrders()])
}

onMounted(async () => {
  loadingShops.value = true
  try {
    shops.value = await getGuestOrderShops()
    const queryShopId = route.query.shopId
    const requestedShop = props.queue && typeof queryShopId === 'string'
      ? shops.value.find(({ id }) => String(id) === queryShopId)
      : undefined
    const initialShop = requestedShop ?? (shops.value.length === 1 ? shops.value[0] : undefined)
    if (initialShop) {
      shopId.value = initialShop.id
      await changeShop()
    }
  } catch {
    // The request client reports the error.
  } finally {
    loadingShops.value = false
  }
})
</script>

<style scoped>
/* Hai nút xếp dọc trong cùng một cột. */
.desk-return.el-button {
  display: block;
  margin: var(--sd-s1) 0 0;
}
</style>
