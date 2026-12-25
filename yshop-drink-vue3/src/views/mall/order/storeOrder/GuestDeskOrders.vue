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
      <el-form-item>
        <el-button native-type="submit" :disabled="shopId === undefined">Làm mới</el-button>
        <ExportOrders v-if="history" :shop-id="shopId" :table-id="tableId || undefined" :total="total" />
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
    <div v-if="queue" v-loading="loadingOrders" :aria-busy="loadingOrders">
      <PreparationBoard
        v-if="visibleBoardOrders.length"
        :orders="visibleBoardOrders"
        :new-ids="newOrderIds"
        :preparation="preparation"
        :payment-labels="paymentLabels"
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
      <el-table-column label="Bàn" prop="tableLabel" min-width="110" />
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
            {{ paymentLabels[row.paymentStatus] ?? 'Chưa rõ' }}
          </DeskBadge>
          <p v-if="row.paymentStatus !== 'UNPAID'" class="desk-subtle">
            {{ paymentMethodLabels[row.paymentMethod as GuestPaymentMethod] ?? 'Chưa rõ phương thức' }}
          </p>
        </template>
      </el-table-column>
      <el-table-column label="Số tiền phải trả" min-width="140">
        <template #default="{ row }">{{ formatMoney(row.total, row.currency ?? null) }}</template>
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
              @click="collect(row, 'cash')"
            >
              Thu tiền mặt
            </el-button>
            <el-button
              :loading="collecting?.id === row.id && collecting.method === 'bank_transfer'"
              :disabled="collecting !== undefined"
              @click="collect(row, 'bank_transfer')"
            >
              Đã nhận chuyển khoản
            </el-button>
          </div>
        </template>
      </el-table-column>
      <el-table-column v-if="canCancel" label="Hủy đơn" min-width="145">
        <template #default="{ row }">
          <el-button
            v-if="isCancelable(row)"
            type="danger"
            link
            @click="openCancellation(row)"
          >
            {{ refundsAtDesk(row) ? 'Hủy và hoàn tiền' : 'Hủy đơn' }}
          </el-button>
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
        <p>Mã đơn {{ selectedCancellation.orderId }} · {{ selectedCancellation.tableLabel }}</p>
        <p v-if="refundsAtDesk(selectedCancellation) && selectedCancellation.paymentMethod === 'cash'">
          Hoàn
          {{ formatMoney(selectedCancellation.total, selectedCancellation.currency) }}
          bằng tiền mặt cho khách. Hệ thống ghi nhận khoản hoàn, thu ngân trả tiền trực tiếp.
        </p>
        <p v-else-if="refundsAtDesk(selectedCancellation)">
          Chuyển khoản trả khách
          {{ formatMoney(selectedCancellation.total, selectedCancellation.currency) }}.
          Hệ thống chỉ ghi nhận khoản hoàn, quán tự chuyển tiền. Không lấy tiền mặt trong két.
        </p>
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
          :disabled="!cancelReason.trim()"
          @click="submitCancellation"
        >
          {{ selectedCancellation && refundsAtDesk(selectedCancellation) ? 'Xác nhận hủy và hoàn tiền' : 'Xác nhận hủy' }}
        </el-button>
      </template>
    </el-dialog>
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
import { paymentMethodLabels, paymentTone, preparationTone, transferPrompt } from './guestDesk/status'
import { useAutoRefresh, useOrderChime } from './guestDesk/autoRefresh'

const props = defineProps<{ queue?: boolean; history?: boolean }>()
const route = useRoute()
const canPrepare = computed(() => props.queue && checkPermi(['order:store-order:guest-prepare']))
const canCollectCash = computed(() => !props.queue && !props.history && checkPermi(['order:store-order:guest-cash']))
const canCancel = computed(() => !props.queue && checkPermi(['order:store-order:guest-cancel']))
const message = useMessage()
const preparingId = ref<number>()
const collecting = ref<{ id: number; method: 'cash' | 'bank_transfer' }>()
const selectedCancellation = ref<GuestDeskOrder>()
const cancelDialog = ref(false)
const cancelReason = ref('')
const canceling = ref(false)
const cancellationPolicy = computed(() => {
  const order = selectedCancellation.value
  return order?.preparationStatus === 'PENDING' && order.paymentStatus === 'UNPAID'
    ? 'Hàng sẽ được trả về tồn kho vì đơn chưa thu tiền và chưa pha chế.'
    : 'Hủy đơn sẽ không trả hàng về tồn kho.'
})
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
const paymentLabels: Record<string, string> = {
  UNPAID: 'Chưa thanh toán',
  PAID: 'Đã thanh toán',
  REFUNDED: 'Đã hoàn tiền',
  REFUND_REVIEW: 'Chờ đối soát hoàn tiền'
}

const loadingShops = ref(false)
const loadingTables = ref(false)
const loadingOrders = ref(false)
const shops = ref<GuestOrderShop[]>([])
const tables = ref<GuestOrderTable[]>([])
const orders = ref<GuestDeskOrder[]>([])
const shopId = ref<number>()
const tableId = ref<number | ''>()
const pageNo = ref(1)
const pageSize = ref(50) // Số đếm đầu cột tính theo trang, để 10 thì quán đông bị giấu đơn
const total = ref(0)
// Keep the lane scroll positions on refresh. A change of filter or page hides the old snapshot.
// The snapshot is also what the next refresh is compared with to spot newly arrived orders.
const boardKey = computed(() => [shopId.value, tableId.value, pageNo.value, pageSize.value].join('/'))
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
  return props.history ? 'Không có đơn tại bàn' : 'Không có đơn chưa thanh toán'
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
    cancelDialog.value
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
  if (order.currency !== 'VND' || order.paymentStatus !== 'UNPAID') return
  const amount = normalizeVndAmount(order.total)
  return amount === '0' ? undefined : amount
}

const collect = async (order: GuestDeskOrder, method: 'cash' | 'bank_transfer') => {
  const amount = dueAmount(order)
  if (!canCollectCash.value || !amount || collecting.value !== undefined) return
  const transfer = method === 'bank_transfer'
  const money = formatMoney(amount, 'VND')
  collecting.value = { id: order.id, method }
  try {
    await message.confirm(transfer
      ? transferPrompt(money, order.orderId)
      : `Xác nhận đã nhận ${money} tiền mặt cho đơn ${order.orderId}?`)
  } catch {
    collecting.value = undefined
    return
  }

  try {
    await (transfer ? confirmGuestTransfer : confirmGuestCash)(order.id, order.shopId, amount)
    message.success(transfer ? 'Đã ghi nhận chuyển khoản' : 'Đã xác nhận thu tiền mặt')
  } catch {
    // The API client reports the error. Refresh to reflect any concurrent payment.
  } finally {
    if (shopId.value === order.shopId) await loadOrders()
    collecting.value = undefined
  }
}

// VietQR mô phỏng được hoàn qua bước đối soát riêng.
const refundsAtDesk = (order: GuestDeskOrder) =>
  order.paymentStatus === 'PAID' && order.paymentMethod !== 'vietqr_simulated'

const isCancelable = (order: GuestDeskOrder): order is GuestDeskOrder & {
  preparationStatus: Exclude<GuestPreparationStatus, 'CANCELED'>
  paymentStatus: 'UNPAID' | 'PAID'
} =>
  order.preparationStatus !== 'CANCELED' &&
  order.currency === 'VND' &&
  (order.paymentStatus === 'UNPAID' || order.paymentStatus === 'PAID')

const openCancellation = (order: GuestDeskOrder) => {
  if (!canCancel.value || canceling.value || !isCancelable(order)) return
  selectedCancellation.value = order
  cancelReason.value = ''
  cancelDialog.value = true
}

const submitCancellation = async () => {
  const order = selectedCancellation.value
  const reason = cancelReason.value.trim()
  if (!canCancel.value || canceling.value || !order || !isCancelable(order) || !reason) return
  canceling.value = true
  try {
    const result = await cancelGuestOrder({
      id: order.id,
      shopId: order.shopId,
      reason,
      expectedPaymentStatus: order.paymentStatus,
      expectedPreparationStatus: order.preparationStatus
    })
    cancelDialog.value = false
    message.success(result.paymentStatus === 'REFUNDED'
      ? `Đã hủy đơn và ghi nhận hoàn ${formatMoney(result.refundedAmount, 'VND')}`
      : result.paymentStatus === 'REFUND_REVIEW'
        ? 'Đã hủy đơn. Khoản chuyển khoản đang chờ đối soát hoàn tiền.'
        : 'Đã hủy đơn')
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
