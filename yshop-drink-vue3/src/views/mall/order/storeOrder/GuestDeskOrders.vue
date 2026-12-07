<template>
  <ContentWrap>
    <el-form inline @submit.prevent="refreshOrders">
      <el-form-item label="Chi nhánh">
        <el-select
          v-model="shopId"
          placeholder="Chọn chi nhánh"
          class="!w-240px"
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
          class="!w-200px"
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
      </el-form-item>
    </el-form>
    <el-table
      v-loading="loadingOrders"
      :data="orders"
      row-key="id"
      :empty-text="emptyText"
    >
      <el-table-column label="Mã đơn" prop="orderId" min-width="150" />
      <el-table-column label="Số nhận món" prop="numberId" min-width="120" />
      <el-table-column label="Chi nhánh" min-width="145">
        <template #default="{ row }">{{ shopName(row.shopId) }}</template>
      </el-table-column>
      <el-table-column label="Bàn" prop="tableLabel" min-width="110" />
      <el-table-column v-if="queue" label="Món cần pha chế" min-width="240">
        <template #default="{ row }">
          <ul class="m-0 list-none p-0">
            <li v-for="(item, index) in row.items" :key="index" class="mb-2 last:mb-0">
              <strong>{{ item.quantity }} × {{ item.title }}</strong>
              <div v-if="item.options.length">{{ item.options.join(' · ') }}</div>
              <div v-if="item.note" class="break-words">Ghi chú: {{ item.note }}</div>
            </li>
          </ul>
        </template>
      </el-table-column>
      <el-table-column v-if="queue || history" label="Pha chế" min-width="120">
        <template #default="{ row }">{{ preparation[row.preparationStatus]?.label ?? '—' }}</template>
      </el-table-column>
      <el-table-column v-if="queue || history" label="Thanh toán" min-width="135">
        <template #default="{ row }">{{ paymentLabels[row.paymentStatus] ?? '—' }}</template>
      </el-table-column>
      <el-table-column label="Số tiền phải trả" min-width="140">
        <template #default="{ row }">{{ formatMoney(row.total, row.currency ?? null) }}</template>
      </el-table-column>
      <el-table-column label="Giờ đặt đơn" min-width="155">
        <template #default="{ row }">{{ formatDate(row.createTime, 'DD/MM/YYYY HH:mm') }}</template>
      </el-table-column>
      <el-table-column v-if="canPrepare" label="Thao tác" min-width="145">
        <template #default="{ row }">
          <el-button
            v-if="preparation[row.preparationStatus]?.next"
            link
            type="primary"
            :loading="preparingId === row.id"
            :disabled="preparingId !== undefined"
            @click="advancePreparation(row)"
          >
            {{ preparation[row.preparationStatus].action }}
          </el-button>
        </template>
      </el-table-column>
      <el-table-column v-if="canCollectCash" label="Thu tiền tại quầy" min-width="145">
        <template #default="{ row }">
          <el-button
            v-if="cashAmount(row)"
            type="primary"
            link
            :loading="collectingId === row.id"
            :disabled="collectingId !== undefined"
            @click="collectCash(row)"
          >
            Thu tiền mặt
          </el-button>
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
            {{ row.paymentStatus === 'PAID' ? 'Hủy và hoàn tiền' : 'Hủy đơn' }}
          </el-button>
        </template>
      </el-table-column>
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
        <p v-if="selectedCancellation.paymentStatus === 'PAID'">
          Hoàn
          {{ formatMoney(selectedCancellation.total, selectedCancellation.currency) }}
          bằng tiền mặt cho khách. Hệ thống ghi nhận khoản hoàn, thu ngân trả tiền trực tiếp.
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
          {{ selectedCancellation?.paymentStatus === 'PAID' ? 'Xác nhận hủy và hoàn tiền' : 'Xác nhận hủy' }}
        </el-button>
      </template>
    </el-dialog>
  </ContentWrap>
</template>

<script setup lang="ts">
import {
  getGuestOrderShops,
  getGuestOrderTables,
  getGuestUnpaidOrders,
  getGuestOrderHistory,
  cancelGuestOrder,
  getGuestPreparationQueue,
  setGuestPreparationStatus,
  confirmGuestCash,
  type GuestPreparationStatus,
  type GuestOrderShop,
  type GuestOrderTable,
  type GuestDeskOrder
} from '@/api/mall/order/storeOrder/guest'
import { formatMoney, normalizeVndAmount } from '@/utils/formatMoney'
import { formatDate } from '@/utils/formatTime'
import { checkPermi } from '@/utils/permission'

const props = defineProps<{ queue?: boolean; history?: boolean }>()
const canPrepare = computed(() => props.queue && checkPermi(['order:store-order:guest-prepare']))
const canCollectCash = computed(() => !props.queue && !props.history && checkPermi(['order:store-order:guest-cash']))
const canCancel = computed(() => !props.queue && checkPermi(['order:store-order:guest-cancel']))
const message = useMessage()
const preparingId = ref<number>()
const collectingId = ref<number>()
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
  REFUNDED: 'Đã hoàn tiền'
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
const pageSize = ref(10)
const total = ref(0)
const emptyText = computed(() => {
  if (shopId.value === undefined) return 'Chọn chi nhánh để xem đơn'
  if (props.queue) return 'Không có đơn chờ xử lý'
  return props.history ? 'Không có đơn tại bàn' : 'Không có đơn chưa thanh toán'
})
let latestOrderRequest = 0
let latestTableRequest = 0

const shopName = (id: number) => shops.value.find((shop) => shop.id === id)?.name ?? id

const loadOrders = async () => {
  const branch = shopId.value
  if (branch === undefined) return
  const requestId = ++latestOrderRequest
  loadingOrders.value = true
  orders.value = []
  try {
    const readOrders = props.queue
      ? getGuestPreparationQueue
      : props.history ? getGuestOrderHistory : getGuestUnpaidOrders
    const data = await readOrders({
      shopId: branch,
      tableId: tableId.value || undefined,
      pageNo: pageNo.value,
      pageSize: pageSize.value
    })
    if (requestId !== latestOrderRequest) return
    orders.value = data.list
    total.value = data.total
    if (pageNo.value > 1 && !data.list.length && (pageNo.value - 1) * pageSize.value >= data.total) {
      pageNo.value = Math.max(1, Math.ceil(data.total / pageSize.value))
      await loadOrders()
    }
  } catch {
    if (requestId === latestOrderRequest) total.value = 0
  } finally {
    if (requestId === latestOrderRequest) loadingOrders.value = false
  }
}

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

const cashAmount = (order: GuestDeskOrder) => {
  if (order.currency !== 'VND' || order.paymentStatus !== 'UNPAID') return
  const amount = normalizeVndAmount(order.total)
  return amount === '0' ? undefined : amount
}

const collectCash = async (order: GuestDeskOrder) => {
  const amount = cashAmount(order)
  if (!canCollectCash.value || !amount || collectingId.value !== undefined) return
  collectingId.value = order.id
  try {
    await message.confirm(
      `Xác nhận đã nhận ${formatMoney(amount, 'VND')} tiền mặt cho đơn ${order.orderId}?`
    )
  } catch {
    collectingId.value = undefined
    return
  }

  try {
    await confirmGuestCash(order.id, order.shopId, amount)
    message.success('Đã xác nhận thu tiền mặt')
  } catch {
    // The API client reports the error. Refresh to reflect any concurrent payment.
  } finally {
    if (shopId.value === order.shopId) await loadOrders()
    collectingId.value = undefined
  }
}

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
    if (shops.value.length === 1) {
      shopId.value = shops.value[0].id
      await changeShop()
    }
  } catch {
    // The request client reports the error.
  } finally {
    loadingShops.value = false
  }
})
</script>
